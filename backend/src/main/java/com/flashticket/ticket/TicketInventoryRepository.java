package com.flashticket.ticket;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketInventoryRepository extends JpaRepository<TicketInventory, Long> {

    Optional<TicketInventory> findByTripId(Long tripId);

    List<TicketInventory> findAllByTripIdIn(Collection<Long> tripIds);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update TicketInventory inventory
            set inventory.availableQuantity = inventory.availableQuantity - :quantity,
                inventory.version = inventory.version + 1
            where inventory.tripId = :tripId
              and inventory.availableQuantity >= :quantity
            """)
    int decrementAvailableIfEnough(@Param("tripId") Long tripId, @Param("quantity") int quantity);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update TicketInventory inventory
            set inventory.availableQuantity = inventory.availableQuantity + :quantity,
                inventory.version = inventory.version + 1
            where inventory.tripId = :tripId
            """)
    int incrementAvailable(@Param("tripId") Long tripId, @Param("quantity") int quantity);
}
