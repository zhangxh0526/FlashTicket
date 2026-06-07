package com.flashticket.ticket;

import com.flashticket.common.ApiResponse;
import com.flashticket.ticket.dto.TripCreateRequest;
import com.flashticket.ticket.dto.TripResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/trips")
public class TicketAdminController {

    private final TicketService ticketService;

    public TicketAdminController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @PostMapping
    public ApiResponse<TripResponse> createTrip(@Valid @RequestBody TripCreateRequest request) {
        return ApiResponse.ok(ticketService.createTrip(request));
    }
}
