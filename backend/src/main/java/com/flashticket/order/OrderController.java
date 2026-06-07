package com.flashticket.order;

import com.flashticket.common.ApiResponse;
import com.flashticket.order.dto.OrderResponse;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public ApiResponse<List<OrderResponse>> listOrders(Authentication authentication) {
        return ApiResponse.ok(orderService.listOrders(authentication.getName()));
    }

    @GetMapping("/{orderNo}")
    public ApiResponse<OrderResponse> getOrder(Authentication authentication, @PathVariable String orderNo) {
        return ApiResponse.ok(orderService.getOrder(authentication.getName(), orderNo));
    }
}
