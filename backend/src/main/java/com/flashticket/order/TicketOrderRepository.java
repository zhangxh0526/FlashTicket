package com.flashticket.order;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketOrderRepository extends JpaRepository<TicketOrder, Long> {

    Optional<TicketOrder> findByOrderNo(String orderNo);

    Optional<TicketOrder> findByReservationId(Long reservationId);

    Optional<TicketOrder> findByOrderNoAndUserId(String orderNo, Long userId);

    List<TicketOrder> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByReservationId(Long reservationId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update TicketOrder ticketOrder
            set ticketOrder.status = com.flashticket.order.OrderStatus.PAID,
                ticketOrder.paidAt = :paidAt
            where ticketOrder.id = :orderId
              and ticketOrder.userId = :userId
              and ticketOrder.orderNo = :orderNo
              and ticketOrder.status = com.flashticket.order.OrderStatus.PENDING_PAYMENT
              and ticketOrder.expiresAt >= :paidAt
            """)
    int markPendingOrderPaid(
            @Param("orderId") Long orderId,
            @Param("userId") Long userId,
            @Param("orderNo") String orderNo,
            @Param("paidAt") Instant paidAt);

    @Query("""
            select ticketOrder
            from TicketOrder ticketOrder
            where ticketOrder.status = com.flashticket.order.OrderStatus.PENDING_PAYMENT
              and ticketOrder.expiresAt < :now
            """)
    List<TicketOrder> findPendingOrdersExpiredBefore(@Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update TicketOrder ticketOrder
            set ticketOrder.status = com.flashticket.order.OrderStatus.CANCELED
            where ticketOrder.id = :orderId
              and ticketOrder.status = com.flashticket.order.OrderStatus.PENDING_PAYMENT
              and ticketOrder.expiresAt < :now
            """)
    int cancelExpiredPendingOrder(@Param("orderId") Long orderId, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update TicketOrder ticketOrder
            set ticketOrder.status = com.flashticket.order.OrderStatus.PENDING_PAYMENT
            where ticketOrder.id = :orderId
              and ticketOrder.status = com.flashticket.order.OrderStatus.CANCELED
              and ticketOrder.expiresAt < :now
            """)
    int restoreCanceledExpiredOrderForReleaseRetry(@Param("orderId") Long orderId, @Param("now") Instant now);
}
