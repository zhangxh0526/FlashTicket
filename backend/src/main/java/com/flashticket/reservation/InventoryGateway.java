package com.flashticket.reservation;

public interface InventoryGateway {
    boolean tryReserve(Long tripId, int quantity);

    void release(Long tripId, int quantity);

    int available(Long tripId);
}
