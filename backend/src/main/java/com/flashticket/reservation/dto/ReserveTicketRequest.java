package com.flashticket.reservation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReserveTicketRequest(
        @NotNull Long tripId,
        @NotBlank @Size(max = 96) String idempotencyKey) {
}
