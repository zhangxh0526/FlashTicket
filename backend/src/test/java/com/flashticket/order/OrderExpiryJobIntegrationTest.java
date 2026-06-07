package com.flashticket.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.flashticket.auth.Role;
import com.flashticket.auth.User;
import com.flashticket.auth.UserRepository;
import com.flashticket.common.TimeProvider;
import com.flashticket.reservation.InventoryGateway;
import com.flashticket.reservation.Reservation;
import com.flashticket.reservation.ReservationRepository;
import com.flashticket.ticket.Trip;
import com.flashticket.ticket.TripRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class OrderExpiryJobIntegrationTest {

    private static final Instant BASE = Instant.parse("2026-06-07T10:00:00Z");

    @Autowired
    private OrderService orderService;

    @Autowired
    private TicketOrderRepository orderRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Test
    void releaseFailureRestoresExpiredOrderSoNextScanCanRetryInventoryRelease() {
        User user = userRepository.save(new User(
                "expiry-" + unique(),
                "hash",
                Role.USER,
                true,
                BASE));
        Trip trip = tripRepository.save(trip("EXP-" + unique()));
        Reservation reservation = reservationRepository.saveAndFlush(new Reservation(
                user.getId(),
                trip.getId(),
                "key-" + unique(),
                "RESERVED",
                BASE.minusSeconds(1),
                BASE.minus(Duration.ofMinutes(15))));
        TicketOrder order = orderRepository.saveAndFlush(new TicketOrder(
                "O-" + unique(),
                user.getId(),
                trip.getId(),
                reservation.getId(),
                5000,
                BASE.minusSeconds(1),
                BASE.minus(Duration.ofMinutes(15))));
        RetryableReleaseGateway inventoryGateway = new RetryableReleaseGateway();
        OrderExpiryJob expiryJob = new OrderExpiryJob(
                orderRepository,
                orderService,
                inventoryGateway,
                new FixedTimeProvider(BASE));

        assertThatCode(expiryJob::cancelExpiredOrders).doesNotThrowAnyException();

        TicketOrder afterFailedRelease = orderRepository.findByOrderNo(order.getOrderNo()).orElseThrow();
        assertThat(afterFailedRelease.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(inventoryGateway.releaseAttempts()).isEqualTo(1);
        assertThat(inventoryGateway.successfulReleases()).isZero();

        assertThatCode(expiryJob::cancelExpiredOrders).doesNotThrowAnyException();
        assertThatCode(expiryJob::cancelExpiredOrders).doesNotThrowAnyException();

        TicketOrder afterRetry = orderRepository.findByOrderNo(order.getOrderNo()).orElseThrow();
        assertThat(afterRetry.getStatus()).isEqualTo(OrderStatus.CANCELED);
        assertThat(inventoryGateway.releaseAttempts()).isEqualTo(2);
        assertThat(inventoryGateway.successfulReleases()).isEqualTo(1);
    }

    private static Trip trip(String tripNo) {
        return new Trip(
                tripNo,
                1L,
                2L,
                BASE.plus(Duration.ofHours(1)),
                BASE.plus(Duration.ofHours(2)),
                "ON_SALE");
    }

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 12);
    }

    private static final class FixedTimeProvider extends TimeProvider {

        private final Instant now;

        private FixedTimeProvider(Instant now) {
            this.now = now;
        }

        @Override
        public Instant now() {
            return now;
        }
    }

    private static final class RetryableReleaseGateway implements InventoryGateway {

        private final AtomicInteger releaseAttempts = new AtomicInteger();
        private final AtomicInteger successfulReleases = new AtomicInteger();

        @Override
        public boolean tryReserve(Long tripId, int quantity) {
            return false;
        }

        @Override
        public void release(Long tripId, int quantity) {
            if (releaseAttempts.incrementAndGet() == 1) {
                throw new IllegalStateException("temporary release failure");
            }
            successfulReleases.incrementAndGet();
        }

        @Override
        public int available(Long tripId) {
            return 0;
        }

        int releaseAttempts() {
            return releaseAttempts.get();
        }

        int successfulReleases() {
            return successfulReleases.get();
        }
    }
}
