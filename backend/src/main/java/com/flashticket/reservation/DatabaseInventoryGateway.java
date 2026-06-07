package com.flashticket.reservation;

import com.flashticket.ticket.TicketInventory;
import com.flashticket.ticket.TicketInventoryRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("!redis")
public class DatabaseInventoryGateway implements InventoryGateway {

    private final TicketInventoryRepository inventoryRepository;

    public DatabaseInventoryGateway(TicketInventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }

    @Override
    @Transactional
    public boolean tryReserve(Long tripId, int quantity) {
        requirePositive(quantity);
        return inventoryRepository.decrementAvailableIfEnough(tripId, quantity) == 1;
    }

    @Override
    @Transactional
    public void release(Long tripId, int quantity) {
        requirePositive(quantity);
        inventoryRepository.incrementAvailable(tripId, quantity);
    }

    @Override
    @Transactional(readOnly = true)
    public int available(Long tripId) {
        return inventoryRepository.findByTripId(tripId)
                .map(TicketInventory::getAvailableQuantity)
                .orElse(0);
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
    }
}
