package com.flashticket.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import com.flashticket.auth.Role;
import com.flashticket.auth.User;
import com.flashticket.auth.UserRepository;
import com.flashticket.common.TimeProvider;
import com.flashticket.order.OrderService;
import com.flashticket.order.TicketOrderRepository;
import com.flashticket.reservation.dto.ReserveTicketRequest;
import com.flashticket.reservation.dto.ReserveTicketResponse;
import com.flashticket.ticket.Trip;
import com.flashticket.ticket.TripRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
class ReservationServiceIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private TicketOrderRepository orderRepository;

    @Autowired
    private TimeProvider timeProvider;

    @Autowired
    private OrderService orderService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void duplicateReservationConflictReturnsExistingReservationAndOrderAfterFailedTransactionRollsBack()
            throws Exception {
        User user = userRepository.save(new User(
                "race-" + unique(),
                "hash",
                Role.USER,
                true,
                Instant.now()));
        Trip trip = tripRepository.save(trip("RACE-" + unique()));
        BlockingInventoryGateway inventoryGateway = new BlockingInventoryGateway();
        ReservationService firstService = reservationService(inventoryGateway);
        ReservationService secondService = reservationService(inventoryGateway);
        ReserveTicketRequest request = new ReserveTicketRequest(trip.getId(), "key-" + unique());
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Future<ReserveTicketResponse> first = executor.submit(() -> reserveInOuterTransaction(
                    firstService,
                    user.getUsername(),
                    request,
                    start));
            Future<ReserveTicketResponse> second = executor.submit(() -> reserveInOuterTransaction(
                    secondService,
                    user.getUsername(),
                    request,
                    start));
            start.countDown();

            ReserveTicketResponse firstResponse = get(first);
            ReserveTicketResponse secondResponse = get(second);

            assertThat(firstResponse.reservationId()).isEqualTo(secondResponse.reservationId());
            assertThat(firstResponse.orderNo()).isEqualTo(secondResponse.orderNo());
            assertThat(firstResponse.status()).isEqualTo("RESERVED");
            assertThat(secondResponse.status()).isEqualTo("RESERVED");
            assertThat(reservationRepository.findByUserIdAndTripIdAndIdempotencyKey(
                            user.getId(),
                            trip.getId(),
                            request.idempotencyKey()))
                    .isPresent();
            assertThat(orderRepository.countByReservationId(firstResponse.reservationId())).isEqualTo(1);
            assertThat(inventoryGateway.reserved()).isEqualTo(2);
            assertThat(inventoryGateway.released()).isEqualTo(1);
            assertThat(inventoryGateway.reserved() - inventoryGateway.released()).isEqualTo(1);
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    private ReservationService reservationService(InventoryGateway inventoryGateway) {
        return new ReservationService(
                userRepository,
                tripRepository,
                reservationRepository,
                inventoryGateway,
                timeProvider,
                orderService,
                transactionManager);
    }

    private ReserveTicketResponse reserveInOuterTransaction(
            ReservationService reservationService,
            String username,
            ReserveTicketRequest request,
            CountDownLatch start) throws Exception {
        start.await();
        return new TransactionTemplate(transactionManager)
                .execute(status -> reservationService.reserve(username, request));
    }

    private static ReserveTicketResponse get(Future<ReserveTicketResponse> future) throws Exception {
        try {
            return future.get(5, TimeUnit.SECONDS);
        } catch (ExecutionException ex) {
            throw new AssertionError("reservation call failed", ex.getCause());
        }
    }

    private static Trip trip(String tripNo) {
        Instant departAt = Instant.now().plus(Duration.ofHours(1));
        return new Trip(
                tripNo,
                1L,
                2L,
                departAt,
                departAt.plus(Duration.ofHours(2)),
                "ON_SALE");
    }

    private static String unique() {
        return UUID.randomUUID().toString().substring(0, 12);
    }

    private static final class BlockingInventoryGateway implements InventoryGateway {

        private final CyclicBarrier reserveBarrier = new CyclicBarrier(2);
        private final AtomicInteger reserved = new AtomicInteger();
        private final AtomicInteger released = new AtomicInteger();

        @Override
        public boolean tryReserve(Long tripId, int quantity) {
            reserved.addAndGet(quantity);
            try {
                reserveBarrier.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(ex);
            } catch (BrokenBarrierException | TimeoutException ex) {
                throw new IllegalStateException(ex);
            }
            return true;
        }

        @Override
        public void release(Long tripId, int quantity) {
            released.addAndGet(quantity);
        }

        @Override
        public int available(Long tripId) {
            return 0;
        }

        int reserved() {
            return reserved.get();
        }

        int released() {
            return released.get();
        }
    }
}
