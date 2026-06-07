package com.flashticket.order;

import com.flashticket.common.TimeProvider;
import com.flashticket.reservation.InventoryGateway;
import java.time.Instant;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OrderExpiryJob {

    private static final int RESERVED_QUANTITY = 1;

    private final TicketOrderRepository orderRepository;
    private final InventoryGateway inventoryGateway;
    private final TimeProvider timeProvider;

    public OrderExpiryJob(
            TicketOrderRepository orderRepository,
            InventoryGateway inventoryGateway,
            TimeProvider timeProvider) {
        this.orderRepository = orderRepository;
        this.inventoryGateway = inventoryGateway;
        this.timeProvider = timeProvider;
    }

    @Scheduled(fixedDelayString = "${flashticket.order.expiry-scan-ms:60000}")
    @Transactional
    public void cancelExpiredOrders() {
        Instant now = timeProvider.now();
        for (TicketOrder order : orderRepository.findPendingOrdersExpiredBefore(now)) {
            if (order.getStatus() == OrderStatus.PENDING_PAYMENT
                    && orderRepository.cancelExpiredPendingOrder(order.getId(), now) == 1) {
                inventoryGateway.release(order.getTripId(), RESERVED_QUANTITY);
            }
        }
    }
}

@Configuration
@EnableScheduling
class OrderSchedulingConfiguration {
}
