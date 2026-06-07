package com.flashticket.payment;

import com.flashticket.auth.AuthenticationFailedException;
import com.flashticket.auth.User;
import com.flashticket.auth.UserRepository;
import com.flashticket.common.TimeProvider;
import com.flashticket.order.OrderStatus;
import com.flashticket.order.TicketOrder;
import com.flashticket.order.TicketOrderRepository;
import com.flashticket.order.dto.OrderResponse;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class PaymentService {

    private static final String PAID = "PAID";
    private static final int PAYMENT_LOCK_STRIPES = 64;

    private final UserRepository userRepository;
    private final TicketOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final TimeProvider timeProvider;
    private final Object[] paymentLocks = new Object[PAYMENT_LOCK_STRIPES];

    public PaymentService(
            UserRepository userRepository,
            TicketOrderRepository orderRepository,
            PaymentRepository paymentRepository,
            TimeProvider timeProvider) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.timeProvider = timeProvider;
        for (int i = 0; i < paymentLocks.length; i++) {
            paymentLocks[i] = new Object();
        }
    }

    public OrderResponse pay(String username, String orderNo) {
        User user = requireEnabledUser(username);
        TicketOrder order = findOwnedOrder(orderNo, user.getId());

        synchronized (paymentLock(order.getId())) {
            TicketOrder current = findOwnedOrder(orderNo, user.getId());
            Long orderId = requireOrderId(current);
            Optional<Payment> existingPayment = paymentRepository.findByOrderId(orderId);

            if (current.getStatus() == OrderStatus.PAID) {
                return toResponse(current);
            }

            Instant paidAt = timeProvider.now();
            try {
                current.markPaid(paidAt);
            } catch (IllegalStateException ex) {
                throw new IllegalArgumentException(ex.getMessage(), ex);
            }

            TicketOrder savedOrder = orderRepository.save(current);
            if (existingPayment.isEmpty()) {
                try {
                    paymentRepository.saveAndFlush(new Payment(
                            generatePaymentNo(),
                            orderId,
                            PAID,
                            savedOrder.getAmountCents(),
                            paidAt));
                } catch (DataIntegrityViolationException ex) {
                    paymentRepository.findByOrderId(orderId)
                            .orElseThrow(() -> ex);
                }
            }
            return toResponse(savedOrder);
        }
    }

    private TicketOrder findOwnedOrder(String orderNo, Long userId) {
        return orderRepository.findByOrderNoAndUserId(orderNo, userId)
                .orElseThrow(() -> new IllegalArgumentException("order not found"));
    }

    private User requireEnabledUser(String username) {
        return userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new AuthenticationFailedException("invalid authentication"));
    }

    private Object paymentLock(Long orderId) {
        int index = Math.floorMod(Objects.hashCode(orderId), paymentLocks.length);
        return paymentLocks[index];
    }

    private static Long requireOrderId(TicketOrder order) {
        if (order.getId() == null) {
            throw new IllegalArgumentException("order id is required");
        }
        return order.getId();
    }

    private static OrderResponse toResponse(TicketOrder order) {
        return new OrderResponse(
                order.getOrderNo(),
                order.getTripId(),
                order.getStatus().name(),
                order.getAmountCents(),
                order.getExpiresAt());
    }

    private static String generatePaymentNo() {
        return "PAY-" + UUID.randomUUID();
    }
}
