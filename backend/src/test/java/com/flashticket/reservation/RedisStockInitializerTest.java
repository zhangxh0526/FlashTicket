package com.flashticket.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.flashticket.ticket.TicketInventory;
import com.flashticket.ticket.TicketInventoryRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Component;

class RedisStockInitializerTest {

    private final TicketInventoryRepository inventoryRepository = mock(TicketInventoryRepository.class);
    private final StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
    private final ValueOperations<String, String> valueOperations = mockValueOperations();
    private final RedisStockInitializer initializer = new RedisStockInitializer(
            inventoryRepository,
            redisTemplate);

    @Test
    void initializerIsRedisProfileComponent() {
        assertThat(RedisStockInitializer.class.isAnnotationPresent(Component.class)).isTrue();
        Profile profile = RedisStockInitializer.class.getAnnotation(Profile.class);
        assertThat(profile.value()).containsExactly("redis");
    }

    @Test
    void initializesMissingStockKeysFromAvailableQuantity() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(inventoryRepository.findAll()).thenReturn(List.of(
                new TicketInventory(1L, 100, 80),
                new TicketInventory(2L, 50, 50)));

        initializer.initializeMissingStockKeys();

        verify(valueOperations).setIfAbsent("stock:trip:1", "80");
        verify(valueOperations).setIfAbsent("stock:trip:2", "50");
    }

    @Test
    void doesNotOverwriteExistingStockKeys() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent("stock:trip:7", "12")).thenReturn(false);
        when(inventoryRepository.findAll()).thenReturn(List.of(new TicketInventory(7L, 20, 12)));

        initializer.initializeMissingStockKeys();

        verify(valueOperations).setIfAbsent("stock:trip:7", "12");
        verify(valueOperations, never()).set(eq("stock:trip:7"), anyString());
    }

    @SuppressWarnings("unchecked")
    private static ValueOperations<String, String> mockValueOperations() {
        return mock(ValueOperations.class);
    }
}
