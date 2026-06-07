package com.flashticket.payment;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.Table;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class PaymentEntityTest {

    @Test
    void paymentDeclaresUniqueOrderConstraint() {
        Table table = Payment.class.getAnnotation(Table.class);

        assertThat(table.uniqueConstraints())
                .anySatisfy(constraint -> {
                    assertThat(constraint.name()).isEqualTo("uk_payment_order_id");
                    assertThat(Arrays.asList(constraint.columnNames())).containsExactly("order_id");
                });
    }
}
