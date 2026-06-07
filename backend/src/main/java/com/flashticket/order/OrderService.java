package com.flashticket.order;

import com.flashticket.auth.AuthenticationFailedException;
import com.flashticket.auth.User;
import com.flashticket.auth.UserRepository;
import com.flashticket.order.dto.OrderResponse;
import com.flashticket.reservation.Reservation;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OrderService {

    private static final int MVP_AMOUNT_CENTS = 5000;
    private static final int ORDER_LOCK_STRIPES = 64;

    private final UserRepository userRepository;
    private final TicketOrderRepository orderRepository;
    private final TransactionOperations orderWriteTransaction;
    private final Object[] orderLocks = new Object[ORDER_LOCK_STRIPES];

    @Autowired
    public OrderService(
            UserRepository userRepository,
            TicketOrderRepository orderRepository,
            PlatformTransactionManager transactionManager) {
        this(userRepository, orderRepository, requiresNewTransaction(transactionManager));
    }

    OrderService(
            UserRepository userRepository,
            TicketOrderRepository orderRepository,
            TransactionOperations orderWriteTransaction) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.orderWriteTransaction = orderWriteTransaction;
        for (int i = 0; i < orderLocks.length; i++) {
            orderLocks[i] = new Object();
        }
    }

    public TicketOrder createPendingOrderIfAbsent(Reservation reservation) {
        if (reservation.getId() == null) {
            throw new IllegalArgumentException("reservation id is required");
        }

        synchronized (orderLock(reservation.getId())) {
            return orderRepository.findByReservationId(reservation.getId())
                    .orElseGet(() -> createPendingOrderWithDuplicateRecovery(reservation));
        }
    }

    public TicketOrder createPendingOrderInCurrentTransaction(Reservation reservation) {
        if (reservation.getId() == null) {
            throw new IllegalArgumentException("reservation id is required");
        }

        return orderRepository.findByReservationId(reservation.getId())
                .orElseGet(() -> orderRepository.saveAndFlush(new TicketOrder(
                        generateOrderNo(),
                        reservation.getUserId(),
                        reservation.getTripId(),
                        reservation.getId(),
                        MVP_AMOUNT_CENTS,
                        reservation.getExpiresAt(),
                        reservation.getCreatedAt())));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> listOrders(String username) {
        User user = requireEnabledUser(username);
        return orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(String username, String orderNo) {
        User user = requireEnabledUser(username);
        TicketOrder order = orderRepository.findByOrderNoAndUserId(orderNo, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("order not found"));
        return toResponse(order);
    }

    @Transactional
    public Optional<Long> cancelExpiredOrder(Long orderId, Instant now) {
        return orderRepository.findById(orderId)
                .filter(order -> order.getStatus() == OrderStatus.PENDING_PAYMENT)
                .filter(order -> orderRepository.cancelExpiredPendingOrder(order.getId(), now) == 1)
                .map(TicketOrder::getTripId);
    }

    @Transactional
    public boolean restoreCanceledOrderForReleaseRetry(Long orderId, Instant now) {
        return orderRepository.restoreCanceledExpiredOrderForReleaseRetry(orderId, now) == 1;
    }

    public OrderResponse toResponse(TicketOrder order) {
        return new OrderResponse(
                order.getOrderNo(),
                order.getTripId(),
                order.getStatus().name(),
                order.getAmountCents(),
                order.getExpiresAt());
    }

    private User requireEnabledUser(String username) {
        return userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new AuthenticationFailedException("invalid authentication"));
    }

    private Object orderLock(Long reservationId) {
        int index = Math.floorMod(Objects.hashCode(reservationId), orderLocks.length);
        return orderLocks[index];
    }

    private TicketOrder createPendingOrderWithDuplicateRecovery(Reservation reservation) {
        try {
            return orderWriteTransaction.execute(status -> createPendingOrderInCurrentTransaction(reservation));
        } catch (DataIntegrityViolationException ex) {
            return orderRepository.findByReservationId(reservation.getId())
                    .orElseThrow(() -> ex);
        }
    }

    private static TransactionOperations requiresNewTransaction(PlatformTransactionManager transactionManager) {
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return transactionTemplate;
    }

    private static String generateOrderNo() {
        return "ORD-" + UUID.randomUUID();
    }
}
