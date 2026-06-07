package com.flashticket.reservation;

import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

@Component
@Profile("redis")
public class RedisInventoryGateway implements InventoryGateway {

    private static final RedisScript<Long> RESERVE_SCRIPT = reserveScript();

    private final StringRedisTemplate redisTemplate;

    public RedisInventoryGateway(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean tryReserve(Long tripId, int quantity) {
        requirePositive(quantity);
        Long result = redisTemplate.execute(RESERVE_SCRIPT, List.of(stockKey(tripId)), String.valueOf(quantity));
        return Long.valueOf(1L).equals(result);
    }

    @Override
    public void release(Long tripId, int quantity) {
        requirePositive(quantity);
        redisTemplate.opsForValue().increment(stockKey(tripId), quantity);
    }

    @Override
    public int available(Long tripId) {
        String value = redisTemplate.opsForValue().get(stockKey(tripId));
        return value == null ? 0 : Integer.parseInt(value);
    }

    private static String stockKey(Long tripId) {
        return "stock:trip:" + tripId;
    }

    private static RedisScript<Long> reserveScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setScriptText("""
                local current = tonumber(redis.call('GET', KEYS[1]) or '0')
                local quantity = tonumber(ARGV[1])
                if current < quantity then return 0 end
                redis.call('DECRBY', KEYS[1], quantity)
                return 1
                """);
        script.setResultType(Long.class);
        return script;
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
    }
}
