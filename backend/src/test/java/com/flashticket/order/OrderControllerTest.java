package com.flashticket.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.flashticket.common.ApiResponse;
import com.flashticket.order.dto.OrderResponse;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

class OrderControllerTest {

    private static final Instant EXPIRES_AT = Instant.parse("2026-06-07T10:15:00Z");

    private final OrderService orderService = mock(OrderService.class);

    @Test
    void listOrdersWrapsCurrentUsersOrders() {
        OrderController controller = new OrderController(orderService);
        Authentication authentication = new UsernamePasswordAuthenticationToken("alice", null);
        List<OrderResponse> orders = List.of(new OrderResponse("O-1", 20L, "PENDING_PAYMENT", 5000, EXPIRES_AT));
        when(orderService.listOrders("alice")).thenReturn(orders);

        ApiResponse<List<OrderResponse>> response = controller.listOrders(authentication);

        assertThat(response.success()).isTrue();
        assertThat(response.data()).isSameAs(orders);
    }

    @Test
    void getOrderWrapsCurrentUsersOrder() {
        OrderController controller = new OrderController(orderService);
        Authentication authentication = new UsernamePasswordAuthenticationToken("alice", null);
        OrderResponse order = new OrderResponse("O-1", 20L, "PENDING_PAYMENT", 5000, EXPIRES_AT);
        when(orderService.getOrder("alice", "O-1")).thenReturn(order);

        ApiResponse<OrderResponse> response = controller.getOrder(authentication, "O-1");

        assertThat(response.success()).isTrue();
        assertThat(response.data()).isSameAs(order);
    }
}
