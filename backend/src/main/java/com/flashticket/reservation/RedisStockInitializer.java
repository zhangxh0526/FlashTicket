package com.flashticket.reservation;

import com.flashticket.ticket.TicketInventory;
import com.flashticket.ticket.TicketInventoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Component;

@Component
@Profile("redis")
public class RedisStockInitializer implements CommandLineRunner {

    private final TicketInventoryRepository inventoryRepository;
    private final StringRedisTemplate redisTemplate;

    public RedisStockInitializer(
            TicketInventoryRepository inventoryRepository,
            StringRedisTemplate redisTemplate) {
        this.inventoryRepository = inventoryRepository;
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void run(String... args) {
        initializeMissingStockKeys();
    }

    void initializeMissingStockKeys() {
        ValueOperations<String, String> stock = redisTemplate.opsForValue();
        for (TicketInventory inventory : inventoryRepository.findAll()) {
            stock.setIfAbsent(stockKey(inventory.getTripId()), String.valueOf(inventory.getAvailableQuantity()));
        }
    }

    private static String stockKey(Long tripId) {
        return "stock:trip:" + tripId;
    }
}
