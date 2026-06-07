package com.flashticket.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.flashticket.auth.AuthenticationFailedException;
import com.flashticket.auth.Role;
import com.flashticket.auth.User;
import com.flashticket.auth.UserRepository;
import com.flashticket.common.TimeProvider;
import com.flashticket.order.OrderService;
import com.flashticket.order.TicketOrder;
import com.flashticket.reservation.dto.ReserveTicketRequest;
import com.flashticket.reservation.dto.ReserveTicketResponse;
import com.flashticket.ticket.Trip;
import com.flashticket.ticket.TripRepository;
import java.time.Duration;
import java.time.Instant;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionOperations;

class ReservationServiceTest {

    private static final Instant BASE = Instant.parse("2026-06-07T10:00:00Z");

    private final UserRepository userRepository = mock(UserRepository.class);
    private final TripRepository tripRepository = mock(TripRepository.class);
    private final ReservationRepository reservationRepository = mock(ReservationRepository.class);
    private final InventoryGateway inventoryGateway = mock(InventoryGateway.class);
    private final TimeProvider timeProvider = mock(TimeProvider.class);
    private final OrderService orderService = mock(OrderService.class);
    private final ReservationService reservationService = new ReservationService(
            userRepository,
            tripRepository,
            reservationRepository,
            inventoryGateway,
            timeProvider,
            orderService,
            inlineTransaction());

    @BeforeEach
    void stubOrderCreation() {
        when(orderService.createPendingOrderIfAbsent(any(Reservation.class))).thenAnswer(invocation -> {
            Reservation reservation = invocation.getArgument(0);
            return order("O-" + reservation.getId(), reservation);
        });
        when(orderService.createPendingOrderInCurrentTransaction(any(Reservation.class))).thenAnswer(invocation -> {
            Reservation reservation = invocation.getArgument(0);
            return order("O-" + reservation.getId(), reservation);
        });
    }

    @Test
    void existingIdempotencyReturnsExistingReservationAndDoesNotReserveStockAgain() {
        User user = user(10L, true);
        Trip trip = trip(20L);
        Reservation existing = reservation(30L, user.getId(), trip.getId(), "key-1", "RESERVED");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(tripRepository.findById(20L)).thenReturn(Optional.of(trip));
        when(reservationRepository.findByUserIdAndTripIdAndIdempotencyKey(10L, 20L, "key-1"))
                .thenReturn(Optional.of(existing));

        ReserveTicketResponse response = reservationService.reserve(
                "alice",
                new ReserveTicketRequest(20L, "key-1"));

        assertThat(response.reservationId()).isEqualTo(30L);
        assertThat(response.orderNo()).isEqualTo("O-30");
        assertThat(response.status()).isEqualTo("RESERVED");
        verify(inventoryGateway, never()).tryReserve(anyLong(), anyInt());
        verify(reservationRepository, never()).saveAndFlush(any(Reservation.class));
        verify(orderService).createPendingOrderIfAbsent(existing);
    }

    @Test
    void outOfStockThrowsOutOfStockException() {
        User user = user(10L, true);
        Trip trip = trip(20L);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(tripRepository.findById(20L)).thenReturn(Optional.of(trip));
        when(reservationRepository.findByUserIdAndTripIdAndIdempotencyKey(10L, 20L, "key-1"))
                .thenReturn(Optional.empty());
        when(inventoryGateway.tryReserve(20L, 1)).thenReturn(false);

        assertThatThrownBy(() -> reservationService.reserve("alice", new ReserveTicketRequest(20L, "key-1")))
                .isInstanceOf(OutOfStockException.class)
                .hasMessage("ticket sold out");
        verify(reservationRepository, never()).saveAndFlush(any(Reservation.class));
    }

    @Test
    void outOfStockRetriesExistingIdempotentReservationBeforeThrowing() {
        User user = user(10L, true);
        Trip trip = trip(20L);
        Reservation existing = reservation(30L, user.getId(), trip.getId(), "key-1", "RESERVED");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(tripRepository.findById(20L)).thenReturn(Optional.of(trip));
        when(reservationRepository.findByUserIdAndTripIdAndIdempotencyKey(10L, 20L, "key-1"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(existing));
        when(inventoryGateway.tryReserve(20L, 1)).thenReturn(false);

        ReserveTicketResponse response = reservationService.reserve(
                "alice",
                new ReserveTicketRequest(20L, "key-1"));

        assertThat(response.reservationId()).isEqualTo(30L);
        assertThat(response.orderNo()).isEqualTo("O-30");
        assertThat(response.status()).isEqualTo("RESERVED");
        verify(reservationRepository, times(3))
                .findByUserIdAndTripIdAndIdempotencyKey(10L, 20L, "key-1");
        verify(reservationRepository, never()).saveAndFlush(any(Reservation.class));
        verify(inventoryGateway, never()).release(20L, 1);
    }

    @Test
    void successfulReservationSavesReservedStatusAndUsesFifteenMinuteExpiry() {
        User user = user(10L, true);
        Trip trip = trip(20L);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(tripRepository.findById(20L)).thenReturn(Optional.of(trip));
        when(reservationRepository.findByUserIdAndTripIdAndIdempotencyKey(10L, 20L, "key-1"))
                .thenReturn(Optional.empty());
        when(inventoryGateway.tryReserve(20L, 1)).thenReturn(true);
        when(timeProvider.now()).thenReturn(BASE);
        when(reservationRepository.saveAndFlush(any(Reservation.class))).thenAnswer(invocation -> {
            Reservation saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 30L);
            return saved;
        });

        ReserveTicketResponse response = reservationService.reserve(
                "alice",
                new ReserveTicketRequest(20L, "key-1"));

        assertThat(response.reservationId()).isEqualTo(30L);
        assertThat(response.orderNo()).isEqualTo("O-30");
        assertThat(response.status()).isEqualTo("RESERVED");

        ArgumentCaptor<Reservation> reservationCaptor = ArgumentCaptor.forClass(Reservation.class);
        verify(reservationRepository).saveAndFlush(reservationCaptor.capture());
        Reservation saved = reservationCaptor.getValue();
        assertThat(saved.getUserId()).isEqualTo(10L);
        assertThat(saved.getTripId()).isEqualTo(20L);
        assertThat(saved.getIdempotencyKey()).isEqualTo("key-1");
        assertThat(saved.getStatus()).isEqualTo("RESERVED");
        assertThat(saved.getCreatedAt()).isEqualTo(BASE);
        assertThat(saved.getExpiresAt()).isEqualTo(BASE.plus(Duration.ofMinutes(15)));
    }

    @Test
    void saveFailureReleasesReservedStockBeforeRethrowing() {
        User user = user(10L, true);
        Trip trip = trip(20L);
        RuntimeException failure = new RuntimeException("database unavailable");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(tripRepository.findById(20L)).thenReturn(Optional.of(trip));
        when(reservationRepository.findByUserIdAndTripIdAndIdempotencyKey(10L, 20L, "key-1"))
                .thenReturn(Optional.empty());
        when(inventoryGateway.tryReserve(20L, 1)).thenReturn(true);
        when(timeProvider.now()).thenReturn(BASE);
        when(reservationRepository.saveAndFlush(any(Reservation.class))).thenThrow(failure);

        assertThatThrownBy(() -> reservationService.reserve("alice", new ReserveTicketRequest(20L, "key-1")))
                .isSameAs(failure);
        verify(inventoryGateway).release(20L, 1);
    }

    @Test
    void orderCreationFailureReleasesReservedStockBeforeRethrowing() {
        User user = user(10L, true);
        Trip trip = trip(20L);
        RuntimeException failure = new RuntimeException("order creation failed");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(tripRepository.findById(20L)).thenReturn(Optional.of(trip));
        when(reservationRepository.findByUserIdAndTripIdAndIdempotencyKey(10L, 20L, "key-1"))
                .thenReturn(Optional.empty());
        when(inventoryGateway.tryReserve(20L, 1)).thenReturn(true);
        when(timeProvider.now()).thenReturn(BASE);
        when(reservationRepository.saveAndFlush(any(Reservation.class))).thenAnswer(invocation -> {
            Reservation saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 30L);
            return saved;
        });
        when(orderService.createPendingOrderInCurrentTransaction(any(Reservation.class))).thenThrow(failure);

        assertThatThrownBy(() -> reservationService.reserve("alice", new ReserveTicketRequest(20L, "key-1")))
                .isSameAs(failure);
        verify(inventoryGateway).release(20L, 1);
    }

    @Test
    void reserveDoesNotUseMethodTransactionSoDuplicateRecoveryRunsOutsideFailedWriteTransaction() throws Exception {
        Method reserve = ReservationService.class.getMethod(
                "reserve",
                String.class,
                ReserveTicketRequest.class);

        assertThat(reserve.getAnnotations()).extracting(annotation -> annotation.annotationType().getSimpleName())
                .doesNotContain("Transactional");
    }

    @Test
    void duplicateIdempotencyRaceReleasesStockAndReturnsExistingReservation() {
        User user = user(10L, true);
        Trip trip = trip(20L);
        Reservation existing = reservation(30L, 10L, 20L, "key-1", "RESERVED");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(tripRepository.findById(20L)).thenReturn(Optional.of(trip));
        when(reservationRepository.findByUserIdAndTripIdAndIdempotencyKey(10L, 20L, "key-1"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(existing));
        when(inventoryGateway.tryReserve(20L, 1)).thenReturn(true);
        when(timeProvider.now()).thenReturn(BASE);
        when(reservationRepository.saveAndFlush(any(Reservation.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        ReserveTicketResponse response = reservationService.reserve(
                "alice",
                new ReserveTicketRequest(20L, "key-1"));

        assertThat(response.reservationId()).isEqualTo(30L);
        assertThat(response.orderNo()).isEqualTo("O-30");
        assertThat(response.status()).isEqualTo("RESERVED");
        verify(inventoryGateway).release(20L, 1);
    }

    @Test
    void sameIdempotencyRaceWithOneSeatReturnsExistingReservationWithoutReservingTwice() throws Exception {
        User user = user(10L, true);
        Trip trip = trip(20L);
        AtomicReference<Reservation> savedReservation = new AtomicReference<>();
        AtomicInteger findCalls = new AtomicInteger();
        CountDownLatch firstTwoFinds = new CountDownLatch(2);
        AtomicInteger available = new AtomicInteger(1);
        AtomicInteger reserveAttempts = new AtomicInteger();
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(tripRepository.findById(20L)).thenReturn(Optional.of(trip));
        when(reservationRepository.findByUserIdAndTripIdAndIdempotencyKey(10L, 20L, "key-1"))
                .thenAnswer(invocation -> {
                    if (findCalls.incrementAndGet() <= 2) {
                        firstTwoFinds.countDown();
                        firstTwoFinds.await(200, TimeUnit.MILLISECONDS);
                    }
                    return Optional.ofNullable(savedReservation.get());
                });
        when(inventoryGateway.tryReserve(20L, 1)).thenAnswer(invocation -> {
            reserveAttempts.incrementAndGet();
            return available.getAndUpdate(current -> current > 0 ? current - 1 : current) > 0;
        });
        when(timeProvider.now()).thenReturn(BASE);
        when(reservationRepository.saveAndFlush(any(Reservation.class))).thenAnswer(invocation -> {
            Reservation saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 30L);
            savedReservation.set(saved);
            return saved;
        });
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<ReserveTicketResponse> first = executor.submit(() -> reserveAfterStart(start));
            Future<ReserveTicketResponse> second = executor.submit(() -> reserveAfterStart(start));
            start.countDown();

            ReserveTicketResponse firstResponse = getUnchecked(first);
            ReserveTicketResponse secondResponse = getUnchecked(second);

            assertThat(firstResponse.reservationId()).isEqualTo(30L);
            assertThat(secondResponse.reservationId()).isEqualTo(30L);
            assertThat(firstResponse.orderNo()).isEqualTo("O-30");
            assertThat(secondResponse.orderNo()).isEqualTo("O-30");
            assertThat(reserveAttempts).hasValue(1);
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void missingUserFailsLikeInvalidAuthentication() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reservationService.reserve("alice", new ReserveTicketRequest(20L, "key-1")))
                .isInstanceOf(AuthenticationFailedException.class)
                .hasMessage("invalid authentication");
    }

    private ReserveTicketResponse reserveAfterStart(CountDownLatch start) throws Exception {
        start.await();
        return reservationService.reserve("alice", new ReserveTicketRequest(20L, "key-1"));
    }

    private static ReserveTicketResponse getUnchecked(Future<ReserveTicketResponse> future) throws Exception {
        try {
            return future.get(5, TimeUnit.SECONDS);
        } catch (ExecutionException ex) {
            throw new AssertionError("reservation call failed", ex.getCause());
        }
    }

    private static User user(Long id, boolean enabled) {
        User user = new User("alice", "hash", Role.USER, enabled, BASE);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private static Trip trip(Long id) {
        Trip trip = new Trip(
                "G1001",
                1L,
                2L,
                BASE.plus(Duration.ofHours(1)),
                BASE.plus(Duration.ofHours(3)),
                "ON_SALE");
        ReflectionTestUtils.setField(trip, "id", id);
        return trip;
    }

    private static Reservation reservation(
            Long id,
            Long userId,
            Long tripId,
            String idempotencyKey,
            String status) {
        Reservation reservation = new Reservation(
                userId,
                tripId,
                idempotencyKey,
                status,
                BASE.plus(Duration.ofMinutes(15)),
                BASE);
        ReflectionTestUtils.setField(reservation, "id", id);
        return reservation;
    }

    private static TicketOrder order(String orderNo, Reservation reservation) {
        TicketOrder order = new TicketOrder(
                orderNo,
                reservation.getUserId(),
                reservation.getTripId(),
                reservation.getId(),
                5000,
                reservation.getExpiresAt(),
                reservation.getCreatedAt());
        ReflectionTestUtils.setField(order, "id", reservation.getId() + 100L);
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
