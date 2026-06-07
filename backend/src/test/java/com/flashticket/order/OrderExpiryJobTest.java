package com.flashticket.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.flashticket.common.TimeProvider;
import com.flashticket.reservation.InventoryGateway;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class OrderExpiryJobTest {

    private static final Instant BASE = Instant.parse("2026-06-07T10:00:00Z");

    private final TicketOrderRepository orderRepository = mock(TicketOrderRepository.class);
    private final InventoryGateway inventoryGateway = mock(InventoryGateway.class);
    private final TimeProvider timeProvider = mock(TimeProvider.class);
    private final OrderExpiryJob expiryJob = new OrderExpiryJob(orderRepository, inventoryGateway, timeProvider);

    @Test
    void expiredPendingOrderReleasesInventoryOnlyWhenConditionalCancelUpdatesOneRow() {
        TicketOrder order = order("O-1", 20L, BASE.minusSeconds(1));
        when(timeProvider.now()).thenReturn(BASE);
        when(orderRepository.findPendingOrdersExpiredBefore(BASE)).thenReturn(List.of(order));
        when(orderRepository.cancelExpiredPendingOrder(40L, BASE))
                .thenReturn(1)
                .thenReturn(0);

        expiryJob.cancelExpiredOrders();
        expiryJob.cancelExpiredOrders();

        verify(inventoryGateway, times(1)).release(20L, 1);
        verify(orderRepository, times(2)).cancelExpiredPendingOrder(40L, BASE);
    }

    @Test
    void paidOrderIsNotCanceledOrReleasedByExpiryJob() {
        TicketOrder order = order("O-1", 20L, BASE.minusSeconds(1));
        order.markPaid(BASE.minusSeconds(30));
        when(timeProvider.now()).thenReturn(BASE);
        when(orderRepository.findPendingOrdersExpiredBefore(BASE)).thenReturn(List.of(order));

        expiryJob.cancelExpiredOrders();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        verify(inventoryGateway, never()).release(20L, 1);
        verify(orderRepository, never()).cancelExpiredPendingOrder(40L, BASE);
    }

    private static TicketOrder order(String orderNo, Long tripId, Instant expiresAt) {
        TicketOrder order = new TicketOrder(orderNo, 10L, tripId, 30L, 5000, expiresAt, BASE.minusSeconds(60));
        ReflectionTestUtils.setField(order, "id", 40L);
        return order;
    }
}
