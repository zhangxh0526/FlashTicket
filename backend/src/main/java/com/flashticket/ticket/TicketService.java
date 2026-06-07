package com.flashticket.ticket;

import com.flashticket.ticket.dto.TripCreateRequest;
import com.flashticket.ticket.dto.TripResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketService {

    private static final String ON_SALE = "ON_SALE";

    private final StationRepository stationRepository;
    private final TripRepository tripRepository;
    private final TicketInventoryRepository inventoryRepository;

    public TicketService(
            StationRepository stationRepository,
            TripRepository tripRepository,
            TicketInventoryRepository inventoryRepository) {
        this.stationRepository = stationRepository;
        this.tripRepository = tripRepository;
        this.inventoryRepository = inventoryRepository;
    }

    @Transactional(readOnly = true)
    public List<TripResponse> listOnSaleTrips() {
        return tripRepository.findBySaleStatusOrderByDepartAtAsc(ON_SALE).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public TripResponse createTrip(TripCreateRequest request) {
        if (!request.arriveAt().isAfter(request.departAt())) {
            throw new IllegalArgumentException("arriveAt must be after departAt");
        }

        Station fromStation = stationRepository.findByCode(request.fromStationCode())
                .orElseThrow(() -> new IllegalArgumentException("station not found"));
        Station toStation = stationRepository.findByCode(request.toStationCode())
                .orElseThrow(() -> new IllegalArgumentException("station not found"));

        if (tripRepository.findByTripNo(request.tripNo()).isPresent()) {
            throw new IllegalArgumentException("tripNo already exists");
        }

        Trip trip = new Trip(
                request.tripNo(),
                fromStation.getId(),
                toStation.getId(),
                request.departAt(),
                request.arriveAt(),
                ON_SALE);
        Trip savedTrip = tripRepository.save(trip);
        TicketInventory inventory = new TicketInventory(
                savedTrip.getId(),
                request.totalQuantity(),
                request.totalQuantity());
        inventoryRepository.save(inventory);

        return toResponse(savedTrip, fromStation, toStation, request.totalQuantity());
    }

    private TripResponse toResponse(Trip trip) {
        Station fromStation = stationRepository.findById(trip.getFromStationId())
                .orElseThrow(() -> new IllegalArgumentException("station not found"));
        Station toStation = stationRepository.findById(trip.getToStationId())
                .orElseThrow(() -> new IllegalArgumentException("station not found"));
        int availableQuantity = inventoryRepository.findByTripId(trip.getId())
                .map(TicketInventory::getAvailableQuantity)
                .orElse(0);

        return toResponse(trip, fromStation, toStation, availableQuantity);
    }

    private TripResponse toResponse(
            Trip trip,
            Station fromStation,
            Station toStation,
            int availableQuantity) {
        return new TripResponse(
                trip.getId(),
                trip.getTripNo(),
                fromStation.getName(),
                toStation.getName(),
                trip.getDepartAt(),
                trip.getArriveAt(),
                availableQuantity,
                trip.getSaleStatus());
    }
}
