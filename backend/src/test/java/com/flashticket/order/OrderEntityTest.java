package com.flashticket.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class OrderEntityTest {

    private static final Instant BASE = Instant.parse("2026-06-07T10:00:00Z");

    @Test
    void constructorSetsPendingPaymentStatus() {
        TicketOrder order = newOrder(BASE.plusSeconds(60));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    void ticketOrderDeclaresUniqueReservationConstraint() {
        Table table = TicketOrder.class.getAnnotation(Table.class);

        assertThat(table.uniqueConstraints())
                .anySatisfy(constraint -> {
                    assertThat(constraint.name()).isEqualTo("uk_ticket_order_reservation_id");
                    assertThat(Arrays.asList(constraint.columnNames())).containsExactly("reservation_id");
                });
    }

    @Test
    void markPaidSetsPaidStatusAndPaidAt() {
        TicketOrder order = newOrder(BASE.plusSeconds(60));
        Instant paidAt = BASE.plusSeconds(30);

        order.markPaid(paidAt);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getPaidAt()).isEqualTo(paidAt);
    }

    @Test
    void markPaidRejectsNullPaidAt() {
        TicketOrder order = newOrder(BASE.plusSeconds(60));

        assertThatThrownBy(() -> order.markPaid(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("paidAt is required");
    }

    @Test
    void canceledOrderCannotBePaid() {
        TicketOrder order = newOrder(BASE.plusSeconds(60));
        order.cancelIfExpired(BASE.plusSeconds(61));

        assertThatThrownBy(() -> order.markPaid(BASE.plusSeconds(30)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("canceled order cannot be paid");
    }

    @Test
    void alreadyPaidOrderDoesNotOverwritePaidAt() {
        TicketOrder order = newOrder(BASE.plusSeconds(60));
        Instant firstPaidAt = BASE.plusSeconds(30);

        order.markPaid(firstPaidAt);
        order.markPaid(BASE.plusSeconds(40));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getPaidAt()).isEqualTo(firstPaidAt);
    }

    @Test
    void expiredOrderCannotBePaid() {
        TicketOrder order = newOrder(BASE.plusSeconds(60));

        assertThatThrownBy(() -> order.markPaid(BASE.plusSeconds(61)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("expired order cannot be paid");
    }

    @Test
    void cancelIfExpiredDoesNotCancelNonExpiredPendingOrder() {
        TicketOrder order = newOrder(BASE.plusSeconds(60));

        boolean changed = order.cancelIfExpired(BASE.plusSeconds(59));

        assertThat(changed).isFalse();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    void cancelIfExpiredDoesNotCancelPaidOrderAfterExpiry() {
        TicketOrder order = newOrder(BASE.plusSeconds(60));
        order.markPaid(BASE.plusSeconds(30));

        boolean changed = order.cancelIfExpired(BASE.plusSeconds(61));

        assertThat(changed).isFalse();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void cancelIfExpiredDoesNotCancelAtExactExpiryBoundary() {
        TicketOrder order = newOrder(BASE.plusSeconds(60));

        boolean changed = order.cancelIfExpired(BASE.plusSeconds(60));

        assertThat(changed).isFalse();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    void cancelIfExpiredChangesPendingOrderToCanceled() {
        TicketOrder order = newOrder(BASE.plusSeconds(60));

        boolean changed = order.cancelIfExpired(BASE.plusSeconds(61));

        assertThat(changed).isTrue();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELED);
    }

    private static TicketOrder newOrder(Instant expiresAt) {
        return new TicketOrder("O1", 1L, 2L, 3L, 5000, expiresAt, BASE);
    }
}
