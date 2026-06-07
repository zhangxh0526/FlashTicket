package com.flashticket.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.flashticket.common.ApiResponse;
import com.flashticket.reservation.dto.ReserveTicketRequest;
import com.flashticket.reservation.dto.ReserveTicketResponse;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

class ReservationControllerTest {

    private final ReservationService reservationService = mock(ReservationService.class);

    @Test
    void reserveWrapsSuccessfulResponse() {
        ReservationController controller = new ReservationController(reservationService);
        ReserveTicketRequest request = new ReserveTicketRequest(20L, "key-1");
        ReserveTicketResponse reservation = new ReserveTicketResponse(30L, "O-30", "RESERVED");
        Authentication authentication = new UsernamePasswordAuthenticationToken("alice", null);
        when(reservationService.reserve("alice", request)).thenReturn(reservation);

        ApiResponse<ReserveTicketResponse> response = controller.reserve(authentication, request);

        assertThat(response.success()).isTrue();
        assertThat(response.data()).isSameAs(reservation);
    }
}
