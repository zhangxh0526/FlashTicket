package com.flashticket.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class OrderEntityTest {

    @Test
    void cancelIfExpiredChangesPendingOrderToCanceled() {
        Instant base = Instant.parse("2026-06-07T10:00:00Z");
        TicketOrder order = new TicketOrder("O1", 1L, 2L, 3L, 5000, base.plusSeconds(60), base);

        boolean changed = order.cancelIfExpired(base.plusSeconds(61));

        assertThat(changed).isTrue();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELED);
    }
}
