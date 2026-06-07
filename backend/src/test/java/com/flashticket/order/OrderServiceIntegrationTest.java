package com.flashticket.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.flashticket.auth.Role;
import com.flashticket.auth.User;
import com.flashticket.auth.UserRepository;
import com.flashticket.reservation.Reservation;
import com.flashticket.reservation.ReservationRepository;
import com.flashticket.ticket.Trip;
import com.flashticket.ticket.TripRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class OrderServiceIntegrationTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private TicketOrderRepository orderRepository;

    @Test
    void createPendingOrderIfAbsentPersistsOneOrderPerReservation() {
        User user = userRepository.save(new User(
                "order-" + unique(),
                "hash",
                Role.USER,
                true,
                Instant.now()));
        Trip trip = tripRepository.save(trip("ORD-" + unique()));
        Instant now = Instant.now();
        Reservation reservation = reservationRepository.saveAndFlush(new Reservation(
                user.getId(),
                trip.getId(),
                "key-" + unique(),
                "RESERVED",
                now.plus(Duration.ofMinutes(15)),
                now));

        TicketOrder first = orderService.createPendingOrderIfAbsent(reservation);
        TicketOrder second = orderService.createPendingOrderIfAbsent(reservation);

        assertThat(second.getOrderNo()).isEqualTo(first.getOrderNo());
        assertThat(orderRepository.countByReservationId(reservation.getId())).isEqualTo(1);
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
}
