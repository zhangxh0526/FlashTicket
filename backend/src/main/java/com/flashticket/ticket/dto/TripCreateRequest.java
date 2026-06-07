package com.flashticket.ticket.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record TripCreateRequest(
        @NotBlank @Size(max = 32) String tripNo,
        @NotBlank @Size(max = 16) String fromStationCode,
        @NotBlank @Size(max = 16) String toStationCode,
        @NotNull Instant departAt,
        @NotNull Instant arriveAt,
        @NotNull @Min(1) Integer totalQuantity) {
}
