package com.flashticket.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class PaymentSchemaTest {

    @Test
    void v1SchemaMakesOrderIdUniqueForPayments() throws IOException {
        String schema = Files.readString(Path.of("src/main/resources/db/migration/V1__init_schema.sql"));

        assertThat(schema).contains("CONSTRAINT uk_payment_order_id UNIQUE (order_id)");
    }
}
