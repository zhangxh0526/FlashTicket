package com.flashticket.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class OrderSchemaTest {

    @Test
    void v1SchemaMakesReservationIdUniqueForTicketOrders() throws IOException {
        String schema = Files.readString(Path.of("src/main/resources/db/migration/V1__init_schema.sql"));

        assertThat(schema).contains("CONSTRAINT uk_ticket_order_reservation_id UNIQUE (reservation_id)");
    }
}
