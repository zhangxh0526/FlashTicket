package com.flashticket.ticket;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketInventoryRepository extends JpaRepository<TicketInventory, Long> {

    Optional<TicketInventory> findByTripId(Long tripId);
}
