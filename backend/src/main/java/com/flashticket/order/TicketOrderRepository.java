package com.flashticket.order;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketOrderRepository extends JpaRepository<TicketOrder, Long> {

    Optional<TicketOrder> findByOrderNo(String orderNo);

    Optional<TicketOrder> findByReservationId(Long reservationId);

    Optional<TicketOrder> findByOrderNoAndUserId(String orderNo, Long userId);

    List<TicketOrder> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Query("""
            select ticketOrder
            from TicketOrder ticketOrder
            where ticketOrder.status = com.flashticket.order.OrderStatus.PENDING_PAYMENT
              and ticketOrder.expiresAt < :now
            """)
    List<TicketOrder> findPendingOrdersExpiredBefore(@Param("now") Instant now);
}
