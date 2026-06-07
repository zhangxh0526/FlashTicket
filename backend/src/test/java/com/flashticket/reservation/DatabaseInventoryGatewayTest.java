package com.flashticket.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import com.flashticket.ticket.TicketInventory;
import com.flashticket.ticket.TicketInventoryRepository;
import com.flashticket.ticket.Trip;
import com.flashticket.ticket.TripRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class DatabaseInventoryGatewayTest {

    private static final Instant DEPART_AT = Instant.parse("2026-06-08T08:00:00Z");

    @Autowired
    private DatabaseInventoryGateway inventoryGateway;

    @Autowired
    private TicketInventoryRepository inventoryRepository;

    @Autowired
    private TripRepository tripRepository;

    @Test
    void reservesPersistedInventoryAndRefusesOverReserve() {
        Trip trip = tripRepository.save(new Trip(
                "DB-" + UUID.randomUUID().toString().substring(0, 12),
                1L,
                2L,
                DEPART_AT,
                DEPART_AT.plus(Duration.ofHours(2)),
                "ON_SALE"));
        inventoryRepository.saveAndFlush(new TicketInventory(trip.getId(), 2, 2));

        assertThat(inventoryGateway.available(trip.getId())).isEqualTo(2);

        assertThat(inventoryGateway.tryReserve(trip.getId(), 1)).isTrue();
        assertThat(inventoryGateway.available(trip.getId())).isEqualTo(1);

        assertThat(inventoryGateway.tryReserve(trip.getId(), 2)).isFalse();
        assertThat(inventoryGateway.available(trip.getId())).isEqualTo(1);

        inventoryGateway.release(trip.getId(), 1);
        assertThat(inventoryGateway.available(trip.getId())).isEqualTo(2);
    }
}
