package com.flashticket.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.flashticket.auth.Role;
import com.flashticket.auth.User;
import com.flashticket.auth.UserRepository;
import com.flashticket.common.TimeProvider;
import com.flashticket.order.OrderStatus;
import com.flashticket.order.TicketOrder;
import com.flashticket.order.TicketOrderRepository;
import com.flashticket.order.dto.OrderResponse;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

class PaymentServiceTest {

    private static final Instant BASE = Instant.parse("2026-06-07T10:00:00Z");

    private final UserRepository userRepository = mock(UserRepository.class);
    private final TicketOrderRepository orderRepository = mock(TicketOrderRepository.class);
    private final PaymentRepository paymentRepository = mock(PaymentRepository.class);
    private final TimeProvider timeProvider = mock(TimeProvider.class);
    private final PaymentService paymentService = new PaymentService(
            userRepository,
            orderRepository,
            paymentRepository,
            timeProvider);

    @Test
    void paymentMarksPendingOrderPaidAndCreatesPaidPayment() {
        User user = user(10L);
        TicketOrder order = order("O-1", BASE.plusSeconds(60));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(orderRepository.findByOrderNoAndUserId("O-1", 10L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderId(40L)).thenReturn(Optional.empty());
        when(timeProvider.now()).thenReturn(BASE.plusSeconds(30));
        when(orderRepository.save(order)).thenReturn(order);
        when(paymentRepository.saveAndFlush(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse response = paymentService.pay("alice", "O-1");

        assertThat(response.orderNo()).isEqualTo("O-1");
        assertThat(response.status()).isEqualTo("PAID");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getPaidAt()).isEqualTo(BASE.plusSeconds(30));

        ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).saveAndFlush(paymentCaptor.capture());
        Payment payment = paymentCaptor.getValue();
        assertThat(payment.getPaymentNo()).isNotBlank();
        assertThat(payment.getOrderId()).isEqualTo(40L);
        assertThat(payment.getStatus()).isEqualTo("PAID");
        assertThat(payment.getAmountCents()).isEqualTo(5000);
        assertThat(payment.getCreatedAt()).isEqualTo(BASE.plusSeconds(30));
    }

    @Test
    void repeatedPaymentIsIdempotentAndDoesNotCreateSecondPaymentOrOverwritePaidAt() {
        User user = user(10L);
        TicketOrder order = order("O-1", BASE.plusSeconds(60));
        Instant firstPaidAt = BASE.plusSeconds(30);
        order.markPaid(firstPaidAt);
        Payment existingPayment = new Payment("P-1", 40L, "PAID", 5000, firstPaidAt);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(orderRepository.findByOrderNoAndUserId("O-1", 10L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderId(40L)).thenReturn(Optional.of(existingPayment));

        OrderResponse response = paymentService.pay("alice", "O-1");

        assertThat(response.status()).isEqualTo("PAID");
        assertThat(order.getPaidAt()).isEqualTo(firstPaidAt);
        verify(paymentRepository, never()).saveAndFlush(any(Payment.class));
        verify(orderRepository, never()).save(order);
        verify(timeProvider, never()).now();
    }

    @Test
    void concurrentPaymentInsertRaceReturnsExistingPaymentOrderWithoutSecondRow() {
        User user = user(10L);
        TicketOrder order = order("O-1", BASE.plusSeconds(60));
        Instant paidAt = BASE.plusSeconds(30);
        Payment existingPayment = new Payment("P-1", 40L, "PAID", 5000, paidAt);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(orderRepository.findByOrderNoAndUserId("O-1", 10L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderId(40L))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(existingPayment));
        when(timeProvider.now()).thenReturn(paidAt);
        when(orderRepository.save(order)).thenReturn(order);
        when(paymentRepository.saveAndFlush(any(Payment.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate payment"));

        OrderResponse response = paymentService.pay("alice", "O-1");

        assertThat(response.status()).isEqualTo("PAID");
        assertThat(order.getPaidAt()).isEqualTo(paidAt);
        verify(paymentRepository).saveAndFlush(any(Payment.class));
    }

    @Test
    void canceledOrderCannotBePaid() {
        User user = user(10L);
        TicketOrder order = order("O-1", BASE.plusSeconds(60));
        order.cancelIfExpired(BASE.plusSeconds(61));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(orderRepository.findByOrderNoAndUserId("O-1", 10L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderId(40L)).thenReturn(Optional.empty());
        when(timeProvider.now()).thenReturn(BASE.plusSeconds(30));

        assertThatThrownBy(() -> paymentService.pay("alice", "O-1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("canceled order cannot be paid");
        verify(paymentRepository, never()).saveAndFlush(any(Payment.class));
    }

    @Test
    void expiredOrderCannotBePaid() {
        User user = user(10L);
        TicketOrder order = order("O-1", BASE.plusSeconds(60));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(orderRepository.findByOrderNoAndUserId("O-1", 10L)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderId(40L)).thenReturn(Optional.empty());
        when(timeProvider.now()).thenReturn(BASE.plusSeconds(61));

        assertThatThrownBy(() -> paymentService.pay("alice", "O-1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("expired order cannot be paid");
        verify(paymentRepository, never()).saveAndFlush(any(Payment.class));
    }

    private static User user(Long id) {
        User user = new User("alice", "hash", Role.USER, true, BASE);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private static TicketOrder order(String orderNo, Instant expiresAt) {
        TicketOrder order = new TicketOrder(orderNo, 10L, 20L, 30L, 5000, expiresAt, BASE);
        ReflectionTestUtils.setField(order, "id", 40L);
        return order;
    }
}
