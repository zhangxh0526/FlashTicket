package com.flashticket.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
        name = "ticket_order",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_ticket_order_reservation_id",
                columnNames = "reservation_id"))
public class TicketOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_no", nullable = false, unique = true, length = 64)
    private String orderNo;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "trip_id", nullable = false)
    private Long tripId;

    @Column(name = "reservation_id", nullable = false)
    private Long reservationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private OrderStatus status;

    @Column(name = "amount_cents", nullable = false)
    private int amountCents;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TicketOrder() {
    }

    public TicketOrder(
            String orderNo,
            Long userId,
            Long tripId,
            Long reservationId,
            int amountCents,
            Instant expiresAt,
            Instant createdAt) {
        this.orderNo = orderNo;
        this.userId = userId;
        this.tripId = tripId;
        this.reservationId = reservationId;
        this.amountCents = amountCents;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
        this.status = OrderStatus.PENDING_PAYMENT;
    }

    public void markPaid(Instant paidAt) {
        if (paidAt == null) {
            throw new IllegalArgumentException("paidAt is required");
        }
        if (status == OrderStatus.CANCELED) {
            throw new IllegalStateException("canceled order cannot be paid");
        }
        if (status == OrderStatus.PAID) {
            return;
        }
        if (paidAt.isAfter(expiresAt)) {
            throw new IllegalStateException("expired order cannot be paid");
        }
        this.status = OrderStatus.PAID;
        this.paidAt = paidAt;
    }

    public boolean cancelIfExpired(Instant now) {
        if (status == OrderStatus.PENDING_PAYMENT && now.isAfter(expiresAt)) {
            status = OrderStatus.CANCELED;
            return true;
        }
        return false;
    }

    public Long getId() {
        return id;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getTripId() {
        return tripId;
    }

    public Long getReservationId() {
        return reservationId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public int getAmountCents() {
        return amountCents;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
