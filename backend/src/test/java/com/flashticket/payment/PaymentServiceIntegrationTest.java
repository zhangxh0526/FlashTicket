package com.flashticket.payment;

import static org.assertj.core.api.Assertions.assertThat;

import com.flashticket.auth.Role;
import com.flashticket.auth.User;
import com.flashticket.auth.UserRepository;
import com.flashticket.order.OrderStatus;
import com.flashticket.order.TicketOrder;
import com.flashticket.order.TicketOrderRepository;
import com.flashticket.order.dto.OrderResponse;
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
class PaymentServiceIntegrationTest {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private ReservationRepository reservationRepository;

    @Autowired
    private TicketOrderRepository orderRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    void repeatedPayCreatesOnePaymentAndDoesNotOverwritePaidAt() {
        User user = userRepository.save(new User(
                "payment-" + unique(),
                "hash",
                Role.USER,
                true,
                Instant.now()));
        Trip trip = tripRepository.save(trip("PAY-" + unique()));
        Instant now = Instant.now();
        Reservation reservation = reservationRepository.saveAndFlush(new Reservation(
                user.getId(),
                trip.getId(),
                "key-" + unique(),
                "RESERVED",
                now.plus(Duration.ofMinutes(15)),
                now));
        TicketOrder order = orderRepository.saveAndFlush(new TicketOrder(
                "O-" + unique(),
                user.getId(),
                trip.getId(),
                reservation.getId(),
                5000,
                now.plus(Duration.ofMinutes(15)),
                now));

        OrderResponse first = paymentService.pay(user.getUsername(), order.getOrderNo());
        TicketOrder paidOrder = orderRepository.findByOrderNo(order.getOrderNo()).orElseThrow();
        Instant paidAt = paidOrder.getPaidAt();
        OrderResponse second = paymentService.pay(user.getUsername(), order.getOrderNo());
        TicketOrder afterRepeat = orderRepository.findByOrderNo(order.getOrderNo()).orElseThrow();

        assertThat(first.status()).isEqualTo("PAID");
        assertThat(second.status()).isEqualTo("PAID");
        assertThat(afterRepeat.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(afterRepeat.getPaidAt()).isEqualTo(paidAt);
        assertThat(paymentRepository.countByOrderId(order.getId())).isEqualTo(1);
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
