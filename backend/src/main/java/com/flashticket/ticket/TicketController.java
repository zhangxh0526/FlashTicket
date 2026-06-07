package com.flashticket.ticket;

import com.flashticket.common.ApiResponse;
import com.flashticket.ticket.dto.TripResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trips")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @GetMapping
    public ApiResponse<List<TripResponse>> listTrips() {
        return ApiResponse.ok(ticketService.listOnSaleTrips());
    }
}
