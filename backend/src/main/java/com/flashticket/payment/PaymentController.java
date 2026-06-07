package com.flashticket.payment;

import com.flashticket.common.ApiResponse;
import com.flashticket.order.dto.OrderResponse;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/{orderNo}/pay")
    public ApiResponse<OrderResponse> pay(Authentication authentication, @PathVariable String orderNo) {
        return ApiResponse.ok(paymentService.pay(authentication.getName(), orderNo));
    }
}
