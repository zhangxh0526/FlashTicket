package com.flashticket.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.flashticket.common.ApiResponse;
import com.flashticket.order.dto.OrderResponse;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

class PaymentControllerTest {

    @Test
    void payWrapsPaidOrderForCurrentUser() {
        PaymentService paymentService = mock(PaymentService.class);
        PaymentController controller = new PaymentController(paymentService);
        Authentication authentication = new UsernamePasswordAuthenticationToken("alice", null);
        OrderResponse paidOrder = new OrderResponse(
                "O-1",
                20L,
                "PAID",
                5000,
                Instant.parse("2026-06-07T10:15:00Z"));
        when(paymentService.pay("alice", "O-1")).thenReturn(paidOrder);

        ApiResponse<OrderResponse> response = controller.pay(authentication, "O-1");

        assertThat(response.success()).isTrue();
        assertThat(response.data()).isSameAs(paidOrder);
    }
}
