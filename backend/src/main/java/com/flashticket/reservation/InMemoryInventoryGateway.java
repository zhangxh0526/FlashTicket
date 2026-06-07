package com.flashticket.reservation;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!redis")
public class InMemoryInventoryGateway implements InventoryGateway {

    private final ConcurrentHashMap<Long, AtomicInteger> availableByTripId = new ConcurrentHashMap<>();

    public void setAvailable(Long tripId, int quantity) {
        requireNonNegative(quantity);
        availableByTripId.put(tripId, new AtomicInteger(quantity));
    }

    @Override
    public boolean tryReserve(Long tripId, int quantity) {
        requirePositive(quantity);
        AtomicInteger available = availableByTripId.computeIfAbsent(tripId, ignored -> new AtomicInteger(0));
        while (true) {
            int current = available.get();
            if (current < quantity) {
                return false;
            }
            if (available.compareAndSet(current, current - quantity)) {
                return true;
            }
        }
    }

    @Override
    public void release(Long tripId, int quantity) {
        requirePositive(quantity);
        availableByTripId.computeIfAbsent(tripId, ignored -> new AtomicInteger(0)).addAndGet(quantity);
    }

    @Override
    public int available(Long tripId) {
        AtomicInteger available = availableByTripId.get(tripId);
        return available == null ? 0 : available.get();
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
    }

    private static void requireNonNegative(int quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("quantity must be non-negative");
        }
    }
}
