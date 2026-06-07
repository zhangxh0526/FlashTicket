package com.flashticket.order.dto;

import java.time.Instant;

public record OrderResponse(String orderNo, Long tripId, String status, int amountCents, Instant expiresAt) {
}
