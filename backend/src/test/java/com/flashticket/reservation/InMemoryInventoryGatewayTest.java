package com.flashticket.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.stereotype.Component;

class InMemoryInventoryGatewayTest {

    @Test
    void inMemoryGatewayIsNotDefaultSpringComponent() {
        assertThat(InMemoryInventoryGateway.class.isAnnotationPresent(Component.class)).isFalse();
    }

    @Test
    void concurrentReserveDoesNotOversell() throws Exception {
        InMemoryInventoryGateway inventoryGateway = new InMemoryInventoryGateway();
        inventoryGateway.setAvailable(1L, 10);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(20);
        List<Future<Boolean>> attempts = new ArrayList<>();

        try {
            for (int i = 0; i < 100; i++) {
                attempts.add(executor.submit(() -> {
                    start.await();
                    return inventoryGateway.tryReserve(1L, 1);
                }));
            }

            start.countDown();

            int successes = 0;
            for (Future<Boolean> attempt : attempts) {
                if (attempt.get()) {
                    successes++;
                }
            }

            assertThat(successes).isEqualTo(10);
            assertThat(inventoryGateway.available(1L)).isZero();
        } finally {
            executor.shutdownNow();
            assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void releaseRestoresStock() {
        InMemoryInventoryGateway inventoryGateway = new InMemoryInventoryGateway();
        inventoryGateway.setAvailable(2L, 3);

        assertThat(inventoryGateway.tryReserve(2L, 2)).isTrue();
        assertThat(inventoryGateway.available(2L)).isEqualTo(1);

        inventoryGateway.release(2L, 2);

        assertThat(inventoryGateway.available(2L)).isEqualTo(3);
    }
}
