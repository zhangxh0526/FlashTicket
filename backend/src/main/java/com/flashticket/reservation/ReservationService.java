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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationService {

    private static final int RESERVATION_QUANTITY = 1;
    private static final Duration RESERVATION_TTL = Duration.ofMinutes(15);
    private static final int IDEMPOTENCY_LOCK_STRIPES = 64;
    private static final String RESERVED = "RESERVED";

    private final UserRepository userRepository;
    private final TripRepository tripRepository;
    private final ReservationRepository reservationRepository;
    private final InventoryGateway inventoryGateway;
    private final TimeProvider timeProvider;
    private final OrderService orderService;
    private final Object[] idempotencyLocks = new Object[IDEMPOTENCY_LOCK_STRIPES];

    public ReservationService(
            UserRepository userRepository,
            TripRepository tripRepository,
            ReservationRepository reservationRepository,
            InventoryGateway inventoryGateway,
            TimeProvider timeProvider,
            OrderService orderService) {
        this.userRepository = userRepository;
        this.tripRepository = tripRepository;
        this.reservationRepository = reservationRepository;
        this.inventoryGateway = inventoryGateway;
        this.timeProvider = timeProvider;
        this.orderService = orderService;
        for (int i = 0; i < idempotencyLocks.length; i++) {
            idempotencyLocks[i] = new Object();
        }
    }

    @Transactional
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
            throw new OutOfStockException("ticket sold out");
        }

        try {
            Instant now = timeProvider.now();
            Reservation reservation = new Reservation(
                    user.getId(),
                    trip.getId(),
                    idempotencyKey,
                    RESERVED,
                    now.plus(RESERVATION_TTL),
                    now);
            // Flush here so a database race is visible before returning without releasing stock.
            return toResponse(reservationRepository.saveAndFlush(reservation));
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

    private ReserveTicketResponse toResponse(Reservation reservation) {
        TicketOrder order = orderService.createPendingOrderIfAbsent(reservation);
        return new ReserveTicketResponse(reservation.getId(), order.getOrderNo(), reservation.getStatus());
    }

    private Object idempotencyLock(Long userId, Long tripId, String idempotencyKey) {
        int index = Math.floorMod(
                Objects.hash(userId, tripId, idempotencyKey),
                idempotencyLocks.length);
        return idempotencyLocks[index];
    }
}
