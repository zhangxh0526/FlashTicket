package com.flashticket.ticket.dto;

import java.time.Instant;

public record TripResponse(
        Long id,
        String tripNo,
        String fromStation,
        String toStation,
        Instant departAt,
        Instant arriveAt,
        int availableQuantity,
        String saleStatus) {
}
