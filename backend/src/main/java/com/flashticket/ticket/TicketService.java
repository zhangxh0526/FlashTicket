package com.flashticket.ticket;

import com.flashticket.ticket.dto.TripCreateRequest;
import com.flashticket.ticket.dto.TripResponse;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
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
        List<Trip> trips = tripRepository.findBySaleStatusOrderByDepartAtAsc(ON_SALE);
        if (trips.isEmpty()) {
            return List.of();
        }

        Set<Long> stationIds = new LinkedHashSet<>();
        Set<Long> tripIds = new LinkedHashSet<>();
        for (Trip trip : trips) {
            stationIds.add(trip.getFromStationId());
            stationIds.add(trip.getToStationId());
            tripIds.add(trip.getId());
        }

        Map<Long, Station> stationsById = new HashMap<>();
        for (Station station : stationRepository.findAllById(stationIds)) {
            stationsById.put(station.getId(), station);
        }

        Map<Long, Integer> availableByTripId = new HashMap<>();
        for (TicketInventory inventory : inventoryRepository.findAllByTripIdIn(tripIds)) {
            availableByTripId.put(inventory.getTripId(), inventory.getAvailableQuantity());
        }

        return trips.stream()
                .map(trip -> toResponse(
                        trip,
                        requireStation(stationsById, trip.getFromStationId()),
                        requireStation(stationsById, trip.getToStationId()),
                        availableByTripId.getOrDefault(trip.getId(), 0)))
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
            throw new DuplicateTripException("tripNo already exists");
        }

        Trip trip = new Trip(
                request.tripNo(),
                fromStation.getId(),
                toStation.getId(),
                request.departAt(),
                request.arriveAt(),
                ON_SALE);
        try {
            int totalQuantity = request.totalQuantity();
            Trip savedTrip = tripRepository.save(trip);
            TicketInventory inventory = new TicketInventory(
                    savedTrip.getId(),
                    totalQuantity,
                    totalQuantity);
            inventoryRepository.save(inventory);

            return toResponse(savedTrip, fromStation, toStation, totalQuantity);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateTripException("tripNo already exists", ex);
        }
    }

    private Station requireStation(Map<Long, Station> stationsById, Long stationId) {
        Station station = stationsById.get(stationId);
        if (station == null) {
            throw new IllegalArgumentException("station not found");
        }
        return station;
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
