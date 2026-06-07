package com.flashticket.ticket;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TripRepository extends JpaRepository<Trip, Long> {

    Optional<Trip> findByTripNo(String tripNo);

    List<Trip> findBySaleStatusOrderByDepartAtAsc(String saleStatus);
}
