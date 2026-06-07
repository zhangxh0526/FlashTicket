package com.flashticket.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.flashticket.common.ApiResponse;
import com.flashticket.ticket.dto.TripCreateRequest;
import com.flashticket.ticket.dto.TripResponse;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class TicketControllerTest {

    private static final Instant DEPART_AT = Instant.parse("2026-06-08T08:00:00Z");
    private static final Instant ARRIVE_AT = Instant.parse("2026-06-08T10:30:00Z");

    private final TicketService ticketService = mock(TicketService.class);

    @Test
    void ticketControllerReturnsOnSaleTripsInApiResponse() {
        TicketController controller = new TicketController(ticketService);
        List<TripResponse> trips = List.of(response());
        when(ticketService.listOnSaleTrips()).thenReturn(trips);

        ApiResponse<List<TripResponse>> apiResponse = controller.listTrips();

        assertThat(apiResponse.success()).isTrue();
        assertThat(apiResponse.data()).isSameAs(trips);
    }

    @Test
    void ticketAdminControllerCreatesTripInApiResponse() {
        TicketAdminController controller = new TicketAdminController(ticketService);
        TripCreateRequest request = new TripCreateRequest("G1001", "SHA", "NJB", DEPART_AT, ARRIVE_AT, 80);
        TripResponse trip = response();
        when(ticketService.createTrip(request)).thenReturn(trip);

        ApiResponse<TripResponse> apiResponse = controller.createTrip(request);

        assertThat(apiResponse.success()).isTrue();
        assertThat(apiResponse.data()).isSameAs(trip);
    }

    private static TripResponse response() {
        return new TripResponse(
                20L,
                "G1001",
                "Shanghai Hongqiao",
                "Nanjing South",
                DEPART_AT,
                ARRIVE_AT,
                80,
                "ON_SALE");
    }
}
