package com.flashticket.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.flashticket.ticket.dto.TripCreateRequest;
import com.flashticket.ticket.dto.TripResponse;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

class TicketServiceTest {

    private static final Instant DEPART_AT = Instant.parse("2026-06-08T08:00:00Z");
    private static final Instant ARRIVE_AT = Instant.parse("2026-06-08T10:30:00Z");

    private final StationRepository stationRepository = mock(StationRepository.class);
    private final TripRepository tripRepository = mock(TripRepository.class);
    private final TicketInventoryRepository inventoryRepository = mock(TicketInventoryRepository.class);
    private final TicketService ticketService = new TicketService(
            stationRepository,
            tripRepository,
            inventoryRepository);

    @Test
    void listOnSaleTripsReturnsEmptyWhenNoOnSaleTripsExist() {
        when(tripRepository.findBySaleStatusOrderByDepartAtAsc("ON_SALE")).thenReturn(List.of());

        List<TripResponse> trips = ticketService.listOnSaleTrips();

        assertThat(trips).isEmpty();
        verifyNoInteractions(stationRepository, inventoryRepository);
    }

    @Test
    void createTripRejectsInvalidTime() {
        TripCreateRequest request = new TripCreateRequest(
                "G1001",
                "SHA",
                "NJB",
                DEPART_AT,
                DEPART_AT,
                80);

        assertThatThrownBy(() -> ticketService.createTrip(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("arriveAt must be after departAt");
        verifyNoInteractions(stationRepository, tripRepository, inventoryRepository);
    }

    @Test
    void createTripRejectsMissingStation() {
        TripCreateRequest request = createRequest();
        when(tripRepository.findByTripNo("G1001")).thenReturn(Optional.empty());
        when(stationRepository.findByCode("SHA")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ticketService.createTrip(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("station not found");
        verify(tripRepository, never()).save(any());
        verify(inventoryRepository, never()).save(any());
    }

    @Test
    void createTripRejectsDuplicateTripNo() {
        TripCreateRequest request = createRequest();
        Station fromStation = station(1L, "SHA", "Shanghai Hongqiao");
        Station toStation = station(2L, "NJB", "Nanjing South");
        when(stationRepository.findByCode("SHA")).thenReturn(Optional.of(fromStation));
        when(stationRepository.findByCode("NJB")).thenReturn(Optional.of(toStation));
        when(tripRepository.findByTripNo("G1001")).thenReturn(Optional.of(trip(
                10L,
                "G1001",
                fromStation.getId(),
                toStation.getId(),
                DEPART_AT,
                ARRIVE_AT,
                "ON_SALE")));

        assertThatThrownBy(() -> ticketService.createTrip(request))
                .isInstanceOf(DuplicateTripException.class)
                .hasMessage("tripNo already exists");
        verify(tripRepository, never()).save(any());
        verify(inventoryRepository, never()).save(any());
    }

    @Test
    void createTripConvertsSaveRaceToDuplicateTrip() {
        TripCreateRequest request = createRequest();
        Station fromStation = station(1L, "SHA", "Shanghai Hongqiao");
        Station toStation = station(2L, "NJB", "Nanjing South");
        when(stationRepository.findByCode("SHA")).thenReturn(Optional.of(fromStation));
        when(stationRepository.findByCode("NJB")).thenReturn(Optional.of(toStation));
        when(tripRepository.findByTripNo("G1001")).thenReturn(Optional.empty());
        when(tripRepository.save(any(Trip.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> ticketService.createTrip(request))
                .isInstanceOf(DuplicateTripException.class)
                .hasMessage("tripNo already exists");
        verify(inventoryRepository, never()).save(any());
    }

    @Test
    void createTripSavesTripAndInventoryAndReturnsResponse() {
        TripCreateRequest request = createRequest();
        Station fromStation = station(1L, "SHA", "Shanghai Hongqiao");
        Station toStation = station(2L, "NJB", "Nanjing South");
        when(stationRepository.findByCode("SHA")).thenReturn(Optional.of(fromStation));
        when(stationRepository.findByCode("NJB")).thenReturn(Optional.of(toStation));
        when(tripRepository.findByTripNo("G1001")).thenReturn(Optional.empty());
        when(tripRepository.save(any(Trip.class))).thenAnswer(invocation -> {
            Trip saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 20L);
            return saved;
        });
        when(inventoryRepository.save(any(TicketInventory.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TripResponse response = ticketService.createTrip(request);

        assertThat(response.id()).isEqualTo(20L);
        assertThat(response.tripNo()).isEqualTo("G1001");
        assertThat(response.fromStation()).isEqualTo("Shanghai Hongqiao");
        assertThat(response.toStation()).isEqualTo("Nanjing South");
        assertThat(response.departAt()).isEqualTo(DEPART_AT);
        assertThat(response.arriveAt()).isEqualTo(ARRIVE_AT);
        assertThat(response.availableQuantity()).isEqualTo(80);
        assertThat(response.saleStatus()).isEqualTo("ON_SALE");

        ArgumentCaptor<Trip> tripCaptor = ArgumentCaptor.forClass(Trip.class);
        verify(tripRepository).save(tripCaptor.capture());
        Trip savedTrip = tripCaptor.getValue();
        assertThat(savedTrip.getTripNo()).isEqualTo("G1001");
        assertThat(savedTrip.getFromStationId()).isEqualTo(1L);
        assertThat(savedTrip.getToStationId()).isEqualTo(2L);
        assertThat(savedTrip.getDepartAt()).isEqualTo(DEPART_AT);
        assertThat(savedTrip.getArriveAt()).isEqualTo(ARRIVE_AT);
        assertThat(savedTrip.getSaleStatus()).isEqualTo("ON_SALE");

        ArgumentCaptor<TicketInventory> inventoryCaptor = ArgumentCaptor.forClass(TicketInventory.class);
        verify(inventoryRepository).save(inventoryCaptor.capture());
        TicketInventory inventory = inventoryCaptor.getValue();
        assertThat(inventory.getTripId()).isEqualTo(20L);
        assertThat(inventory.getTotalQuantity()).isEqualTo(80);
        assertThat(inventory.getAvailableQuantity()).isEqualTo(80);
    }

    @Test
    void listOnSaleTripsMapsStationsAndAvailableQuantity() {
        Station fromStation = station(1L, "SHA", "Shanghai Hongqiao");
        Station toStation = station(2L, "NJB", "Nanjing South");
        Trip trip = trip(30L, "G1002", 1L, 2L, DEPART_AT, ARRIVE_AT, "ON_SALE");
        when(tripRepository.findBySaleStatusOrderByDepartAtAsc("ON_SALE")).thenReturn(List.of(trip));
        when(stationRepository.findAllById(any())).thenReturn(List.of(fromStation, toStation));
        when(inventoryRepository.findAllByTripIdIn(any())).thenReturn(List.of(new TicketInventory(30L, 120, 57)));

        List<TripResponse> trips = ticketService.listOnSaleTrips();

        assertThat(trips).containsExactly(new TripResponse(
                30L,
                "G1002",
                "Shanghai Hongqiao",
                "Nanjing South",
                DEPART_AT,
                ARRIVE_AT,
                57,
                "ON_SALE"));
        verify(stationRepository, never()).findById(any());
        verify(inventoryRepository, never()).findByTripId(any());
    }

    @Test
    void listOnSaleTripsUsesZeroWhenInventoryIsMissing() {
        Station fromStation = station(1L, "SHA", "Shanghai Hongqiao");
        Station toStation = station(2L, "NJB", "Nanjing South");
        Trip trip = trip(30L, "G1002", 1L, 2L, DEPART_AT, ARRIVE_AT, "ON_SALE");
        when(tripRepository.findBySaleStatusOrderByDepartAtAsc("ON_SALE")).thenReturn(List.of(trip));
        when(stationRepository.findAllById(any())).thenReturn(List.of(fromStation, toStation));
        when(inventoryRepository.findAllByTripIdIn(any())).thenReturn(List.of());

        List<TripResponse> trips = ticketService.listOnSaleTrips();

        assertThat(trips).hasSize(1);
        assertThat(trips.getFirst().availableQuantity()).isZero();
        verify(stationRepository, never()).findById(any());
        verify(inventoryRepository, never()).findByTripId(any());
    }

    private static TripCreateRequest createRequest() {
        return new TripCreateRequest(
                "G1001",
                "SHA",
                "NJB",
                DEPART_AT,
                ARRIVE_AT,
                80);
    }

    private static Station station(Long id, String code, String name) {
        Station station = new Station(code, name);
        ReflectionTestUtils.setField(station, "id", id);
        return station;
    }

    private static Trip trip(
            Long id,
            String tripNo,
            Long fromStationId,
            Long toStationId,
            Instant departAt,
            Instant arriveAt,
            String saleStatus) {
        Trip trip = new Trip(tripNo, fromStationId, toStationId, departAt, arriveAt, saleStatus);
        ReflectionTestUtils.setField(trip, "id", id);
        return trip;
    }
}
