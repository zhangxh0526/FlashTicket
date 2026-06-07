package com.flashticket.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.flashticket.auth.AuthenticationFailedException;
import com.flashticket.auth.Role;
import com.flashticket.auth.User;
import com.flashticket.auth.UserRepository;
import com.flashticket.order.dto.OrderResponse;
import com.flashticket.reservation.Reservation;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionOperations;

class OrderServiceTest {

    private static final Instant BASE = Instant.parse("2026-06-07T10:00:00Z");

    private final UserRepository userRepository = mock(UserRepository.class);
    private final TicketOrderRepository orderRepository = mock(TicketOrderRepository.class);
    private final OrderService orderService = new OrderService(
            userRepository,
            orderRepository,
            inlineTransaction());

    @Test
    void createPendingOrderForReservationSavesOneMvpOrderUsingReservationExpiry() {
        Reservation reservation = reservation(30L, 10L, 20L);
        when(orderRepository.findByReservationId(30L)).thenReturn(Optional.empty());
        when(orderRepository.saveAndFlush(any(TicketOrder.class))).thenAnswer(invocation -> {
            TicketOrder saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 40L);
            return saved;
        });

        TicketOrder order = orderService.createPendingOrderIfAbsent(reservation);

        assertThat(order.getId()).isEqualTo(40L);
        assertThat(order.getOrderNo()).isNotBlank();
        assertThat(order.getUserId()).isEqualTo(10L);
        assertThat(order.getTripId()).isEqualTo(20L);
        assertThat(order.getReservationId()).isEqualTo(30L);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(order.getAmountCents()).isEqualTo(5000);
        assertThat(order.getExpiresAt()).isEqualTo(BASE.plus(Duration.ofMinutes(15)));
        assertThat(order.getCreatedAt()).isEqualTo(BASE);

        ArgumentCaptor<TicketOrder> orderCaptor = ArgumentCaptor.forClass(TicketOrder.class);
        verify(orderRepository).saveAndFlush(orderCaptor.capture());
        assertThat(orderCaptor.getValue().getReservationId()).isEqualTo(30L);
    }

    @Test
    void createPendingOrderReturnsExistingOrderForReservation() {
        Reservation reservation = reservation(30L, 10L, 20L);
        TicketOrder existing = order("O-30", 10L, 20L, 30L, BASE.plus(Duration.ofMinutes(15)), BASE);
        when(orderRepository.findByReservationId(30L)).thenReturn(Optional.of(existing));

        TicketOrder order = orderService.createPendingOrderIfAbsent(reservation);

        assertThat(order).isSameAs(existing);
        verify(orderRepository, never()).saveAndFlush(any(TicketOrder.class));
    }

    @Test
    void createPendingOrderHandlesConcurrentDuplicateInsertByReturningExistingOrder() {
        Reservation reservation = reservation(30L, 10L, 20L);
        TicketOrder existing = order("O-30", 10L, 20L, 30L, BASE.plus(Duration.ofMinutes(15)), BASE);
        when(orderRepository.findByReservationId(30L))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(existing));
        when(orderRepository.saveAndFlush(any(TicketOrder.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate reservation order"));

        TicketOrder order = orderService.createPendingOrderIfAbsent(reservation);

        assertThat(order).isSameAs(existing);
        verify(orderRepository).saveAndFlush(any(TicketOrder.class));
    }

    @Test
    void listOrdersReturnsAuthenticatedUsersOrdersInRepositoryOrder() {
        User user = user(10L, true);
        TicketOrder newest = order("O-2", 10L, 22L, 32L, BASE.plusSeconds(200), BASE.plusSeconds(20));
        TicketOrder oldest = order("O-1", 10L, 21L, 31L, BASE.plusSeconds(100), BASE);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(orderRepository.findByUserIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(newest, oldest));

        List<OrderResponse> responses = orderService.listOrders("alice");

        assertThat(responses).extracting(OrderResponse::orderNo).containsExactly("O-2", "O-1");
        assertThat(responses.getFirst().status()).isEqualTo("PENDING_PAYMENT");
        assertThat(responses.getFirst().amountCents()).isEqualTo(5000);
    }

    @Test
    void getOrderOnlyReturnsOrderOwnedByAuthenticatedUser() {
        User user = user(10L, true);
        TicketOrder order = order("O-1", 10L, 20L, 30L, BASE.plusSeconds(60), BASE);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(orderRepository.findByOrderNoAndUserId("O-1", 10L)).thenReturn(Optional.of(order));

        OrderResponse response = orderService.getOrder("alice", "O-1");

        assertThat(response.orderNo()).isEqualTo("O-1");
        assertThat(response.tripId()).isEqualTo(20L);
    }

    @Test
    void missingOrDisabledUserFailsLikeInvalidAuthentication() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.listOrders("alice"))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("invalid authentication");
    }

    @Test
    void getOrderRejectsMissingOrUnownedOrder() {
        User user = user(10L, true);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(orderRepository.findByOrderNoAndUserId("O-1", 10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.getOrder("alice", "O-1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("order not found");
    }

    @Test
    void cancelExpiredOrderReturnsTripIdOnlyWhenConditionalUpdateSucceeds() {
        TicketOrder order = order("O-1", 10L, 20L, 30L, BASE.minusSeconds(1), BASE.minusSeconds(60));
        when(orderRepository.findById(130L)).thenReturn(Optional.of(order));
        when(orderRepository.cancelExpiredPendingOrder(130L, BASE)).thenReturn(1);

        Optional<Long> tripId = orderService.cancelExpiredOrder(130L, BASE);

        assertThat(tripId).contains(20L);
    }

    @Test
    void cancelExpiredOrderReturnsEmptyWhenConditionalUpdateLosesRace() {
        TicketOrder order = order("O-1", 10L, 20L, 30L, BASE.minusSeconds(1), BASE.minusSeconds(60));
        when(orderRepository.findById(130L)).thenReturn(Optional.of(order));
        when(orderRepository.cancelExpiredPendingOrder(130L, BASE)).thenReturn(0);

        Optional<Long> tripId = orderService.cancelExpiredOrder(130L, BASE);

        assertThat(tripId).isEmpty();
    }

    @Test
    void restoreCanceledOrderForReleaseRetryReturnsTrueOnlyWhenConditionalUpdateSucceeds() {
        when(orderRepository.restoreCanceledExpiredOrderForReleaseRetry(130L, BASE)).thenReturn(1);

        boolean restored = orderService.restoreCanceledOrderForReleaseRetry(130L, BASE);

        assertThat(restored).isTrue();
    }

    @Test
    void restoreCanceledOrderForReleaseRetryReturnsFalseWhenConditionalUpdateLosesRace() {
        when(orderRepository.restoreCanceledExpiredOrderForReleaseRetry(130L, BASE)).thenReturn(0);

        boolean restored = orderService.restoreCanceledOrderForReleaseRetry(130L, BASE);

        assertThat(restored).isFalse();
    }

    private static User user(Long id, boolean enabled) {
        User user = new User("alice", "hash", Role.USER, enabled, BASE);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private static Reservation reservation(Long id, Long userId, Long tripId) {
        Reservation reservation = new Reservation(
                userId,
                tripId,
                "key-1",
                "RESERVED",
                BASE.plus(Duration.ofMinutes(15)),
                BASE);
        ReflectionTestUtils.setField(reservation, "id", id);
        return reservation;
    }

    private static TicketOrder order(
            String orderNo,
            Long userId,
            Long tripId,
            Long reservationId,
            Instant expiresAt,
            Instant createdAt) {
        TicketOrder order = new TicketOrder(orderNo, userId, tripId, reservationId, 5000, expiresAt, createdAt);
        ReflectionTestUtils.setField(order, "id", reservationId + 100L);
        return order;
    }

    private static TransactionOperations inlineTransaction() {
        return new TransactionOperations() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(new SimpleTransactionStatus());
            }
        };
    }
}
