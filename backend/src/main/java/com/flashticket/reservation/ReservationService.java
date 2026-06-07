package com.flashticket.reservation;

import com.flashticket.auth.AuthenticationFailedException;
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
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.locks.LockSupport;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ReservationService {

    private static final int RESERVATION_QUANTITY = 1;
    private static final Duration RESERVATION_TTL = Duration.ofMinutes(15);
    private static final int EXISTING_RESERVATION_RETRY_ATTEMPTS = 3;
    private static final Duration EXISTING_RESERVATION_RETRY_PAUSE = Duration.ofMillis(5);
    private static final int IDEMPOTENCY_LOCK_STRIPES = 64;
    private static final String RESERVED = "RESERVED";

    private final UserRepository userRepository;
    private final TripRepository tripRepository;
    private final ReservationRepository reservationRepository;
    private final InventoryGateway inventoryGateway;
    private final TimeProvider timeProvider;
    private final OrderService orderService;
    private final TransactionOperations reservationWriteTransaction;
    private final Object[] idempotencyLocks = new Object[IDEMPOTENCY_LOCK_STRIPES];

    @Autowired
    public ReservationService(
            UserRepository userRepository,
            TripRepository tripRepository,
            ReservationRepository reservationRepository,
            InventoryGateway inventoryGateway,
            TimeProvider timeProvider,
            OrderService orderService,
            PlatformTransactionManager transactionManager) {
        this(
                userRepository,
                tripRepository,
                reservationRepository,
                inventoryGateway,
                timeProvider,
                orderService,
                requiresNewTransaction(transactionManager));
    }

    ReservationService(
            UserRepository userRepository,
            TripRepository tripRepository,
            ReservationRepository reservationRepository,
            InventoryGateway inventoryGateway,
            TimeProvider timeProvider,
            OrderService orderService,
            TransactionOperations reservationWriteTransaction) {
        this.userRepository = userRepository;
        this.tripRepository = tripRepository;
        this.reservationRepository = reservationRepository;
        this.inventoryGateway = inventoryGateway;
        this.timeProvider = timeProvider;
        this.orderService = orderService;
        this.reservationWriteTransaction = reservationWriteTransaction;
        for (int i = 0; i < idempotencyLocks.length; i++) {
            idempotencyLocks[i] = new Object();
        }
    }

    public ReserveTicketResponse reserve(String username, ReserveTicketRequest request) {
        User user = userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new AuthenticationFailedException("invalid authentication"));
        Trip trip = tripRepository.findById(request.tripId())
                .orElseThrow(() -> new IllegalArgumentException("trip not found"));

        // MVP-local striping serializes same idempotency keys within one JVM.
        // The Redis/distributed inventory design can replace this boundary later.
        synchronized (idempotencyLock(user.getId(), trip.getId(), request.idempotencyKey())) {
            return reservationRepository.findByUserIdAndTripIdAndIdempotencyKey(
                            user.getId(),
                            trip.getId(),
                            request.idempotencyKey())
                    .map(this::toResponse)
                    .orElseGet(() -> createReservation(user, trip, request.idempotencyKey()));
        }
    }

    private ReserveTicketResponse createReservation(User user, Trip trip, String idempotencyKey) {
        if (!inventoryGateway.tryReserve(trip.getId(), RESERVATION_QUANTITY)) {
            return findExistingReservationWithRetry(user.getId(), trip.getId(), idempotencyKey)
                    .map(this::toResponse)
                    .orElseThrow(() -> new OutOfStockException("ticket sold out"));
        }

        try {
            return reservationWriteTransaction.execute(
                    status -> createReservationInCurrentTransaction(user, trip, idempotencyKey));
        } catch (DataIntegrityViolationException ex) {
            inventoryGateway.release(trip.getId(), RESERVATION_QUANTITY);
            return reservationRepository.findByUserIdAndTripIdAndIdempotencyKey(
                            user.getId(),
                            trip.getId(),
                            idempotencyKey)
                    .map(this::toResponse)
                    .orElseThrow(() -> ex);
        } catch (RuntimeException ex) {
            inventoryGateway.release(trip.getId(), RESERVATION_QUANTITY);
            throw ex;
        }
    }

    private Optional<Reservation> findExistingReservationWithRetry(
            Long userId,
            Long tripId,
            String idempotencyKey) {
        for (int attempt = 0; attempt < EXISTING_RESERVATION_RETRY_ATTEMPTS; attempt++) {
            Optional<Reservation> existing = reservationRepository.findByUserIdAndTripIdAndIdempotencyKey(
                    userId,
                    tripId,
                    idempotencyKey);
            if (existing.isPresent()) {
                return existing;
            }
            if (attempt + 1 < EXISTING_RESERVATION_RETRY_ATTEMPTS) {
                LockSupport.parkNanos(EXISTING_RESERVATION_RETRY_PAUSE.toNanos());
            }
        }
        return Optional.empty();
    }

    private ReserveTicketResponse createReservationInCurrentTransaction(
            User user,
            Trip trip,
            String idempotencyKey) {
        Instant now = timeProvider.now();
        Reservation reservation = new Reservation(
                user.getId(),
                trip.getId(),
                idempotencyKey,
                RESERVED,
                now.plus(RESERVATION_TTL),
                now);
        // Flush here so a database race rolls back this write transaction before duplicate recovery.
        Reservation savedReservation = reservationRepository.saveAndFlush(reservation);
        TicketOrder order = orderService.createPendingOrderInCurrentTransaction(savedReservation);
        return toResponse(savedReservation, order);
    }

    private ReserveTicketResponse toResponse(Reservation reservation) {
        TicketOrder order = orderService.createPendingOrderIfAbsent(reservation);
        return toResponse(reservation, order);
    }

    private ReserveTicketResponse toResponse(Reservation reservation, TicketOrder order) {
        return new ReserveTicketResponse(reservation.getId(), order.getOrderNo(), reservation.getStatus());
    }

    private Object idempotencyLock(Long userId, Long tripId, String idempotencyKey) {
        int index = Math.floorMod(
                Objects.hash(userId, tripId, idempotencyKey),
                idempotencyLocks.length);
        return idempotencyLocks[index];
    }

    private static TransactionOperations requiresNewTransaction(PlatformTransactionManager transactionManager) {
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return transactionTemplate;
    }
}
