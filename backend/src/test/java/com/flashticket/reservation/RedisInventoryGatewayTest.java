package com.flashticket.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.flashticket.ticket.TicketInventoryRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

class RedisInventoryGatewayTest {

    private final StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
    private final ValueOperations<String, String> valueOperations = mockValueOperations();
    private final TicketInventoryRepository inventoryRepository = mock(TicketInventoryRepository.class);
    private final RedisInventoryGateway inventoryGateway = new RedisInventoryGateway(redisTemplate, inventoryRepository);

    @Test
    void redisGatewayIsRedisProfileComponent() {
        assertThat(RedisInventoryGateway.class.isAnnotationPresent(Component.class)).isTrue();
        Profile profile = RedisInventoryGateway.class.getAnnotation(Profile.class);
        assertThat(profile.value()).containsExactly("redis");
    }

    @Test
    void tryReserveReturnsTrueWhenScriptReturnsOne() {
        when(redisTemplate.execute(anyRedisScript(), eq(List.of("stock:trip:42")), eq("2")))
                .thenReturn(1L);
        when(inventoryRepository.decrementAvailableIfEnough(42L, 2)).thenReturn(1);

        assertThat(inventoryGateway.tryReserve(42L, 2)).isTrue();
        verify(inventoryRepository).decrementAvailableIfEnough(42L, 2);
    }

    @Test
    void tryReserveUsesAtomicLuaScriptWithLongResultType() {
        when(redisTemplate.execute(anyRedisScript(), eq(List.of("stock:trip:42")), eq("2")))
                .thenReturn(1L);
        when(inventoryRepository.decrementAvailableIfEnough(42L, 2)).thenReturn(1);
        ArgumentCaptor<RedisScript<Long>> scriptCaptor = redisScriptCaptor();

        inventoryGateway.tryReserve(42L, 2);

        verify(redisTemplate).execute(scriptCaptor.capture(), eq(List.of("stock:trip:42")), eq("2"));
        RedisScript<Long> script = scriptCaptor.getValue();
        String scriptText = script.getScriptAsString();

        assertThat(scriptText).contains(
                "redis.call('GET', KEYS[1])",
                "or '0'",
                "tonumber(ARGV[1])",
                "current < quantity",
                "return 0",
                "redis.call('DECRBY', KEYS[1], quantity)",
                "return 1");
        assertThat(indexOf(scriptText, "redis.call('GET', KEYS[1])"))
                .isLessThan(indexOf(scriptText, "current < quantity"));
        assertThat(indexOf(scriptText, "current < quantity"))
                .isLessThan(indexOf(scriptText, "return 0"));
        assertThat(indexOf(scriptText, "return 0"))
                .isLessThan(indexOf(scriptText, "redis.call('DECRBY', KEYS[1], quantity)"));
        assertThat(indexOf(scriptText, "redis.call('DECRBY', KEYS[1], quantity)"))
                .isLessThan(indexOf(scriptText, "return 1"));
        assertThat(script.getResultType()).isEqualTo(Long.class);
    }

    @Test
    void tryReserveReturnsFalseWhenScriptReturnsZero() {
        when(redisTemplate.execute(anyRedisScript(), eq(List.of("stock:trip:42")), eq("2")))
                .thenReturn(0L);

        assertThat(inventoryGateway.tryReserve(42L, 2)).isFalse();
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    void tryReserveReturnsFalseWhenScriptReturnsNull() {
        when(redisTemplate.execute(anyRedisScript(), eq(List.of("stock:trip:42")), eq("2")))
                .thenReturn(null);

        assertThat(inventoryGateway.tryReserve(42L, 2)).isFalse();
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    void tryReserveReleasesRedisStockWhenDatabaseCannotMirrorReserve() {
        when(redisTemplate.execute(anyRedisScript(), eq(List.of("stock:trip:42")), eq("2")))
                .thenReturn(1L);
        when(inventoryRepository.decrementAvailableIfEnough(42L, 2)).thenReturn(0);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        assertThat(inventoryGateway.tryReserve(42L, 2)).isFalse();

        verify(valueOperations).increment("stock:trip:42", 2);
    }

    @Test
    void tryReserveReleasesRedisStockWhenDatabaseMirrorThrows() {
        when(redisTemplate.execute(anyRedisScript(), eq(List.of("stock:trip:42")), eq("2")))
                .thenReturn(1L);
        when(inventoryRepository.decrementAvailableIfEnough(42L, 2))
                .thenThrow(new IllegalStateException("database unavailable"));
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        assertThatThrownBy(() -> inventoryGateway.tryReserve(42L, 2))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("database unavailable");

        verify(valueOperations).increment("stock:trip:42", 2);
    }

    @Test
    void tryReserveRejectsZeroQuantity() {
        assertThatThrownBy(() -> inventoryGateway.tryReserve(42L, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("quantity must be positive");
        verifyNoInteractions(redisTemplate, inventoryRepository);
    }

    @Test
    void tryReserveRejectsNegativeQuantity() {
        assertThatThrownBy(() -> inventoryGateway.tryReserve(42L, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("quantity must be positive");
        verifyNoInteractions(redisTemplate, inventoryRepository);
    }

    @Test
    void releaseIncrementsExpectedStockKey() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        inventoryGateway.release(42L, 3);

        verify(valueOperations).increment("stock:trip:42", 3);
        verify(inventoryRepository).incrementAvailable(42L, 3);
    }

    @Test
    void releaseRejectsZeroQuantity() {
        assertThatThrownBy(() -> inventoryGateway.release(42L, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("quantity must be positive");
        verifyNoInteractions(redisTemplate, inventoryRepository);
    }

    @Test
    void releaseRejectsNegativeQuantity() {
        assertThatThrownBy(() -> inventoryGateway.release(42L, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("quantity must be positive");
        verifyNoInteractions(redisTemplate, inventoryRepository);
    }

    @Test
    void availableReturnsZeroWhenStockKeyMissing() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("stock:trip:42")).thenReturn(null);

        assertThat(inventoryGateway.available(42L)).isZero();
    }

    @Test
    void availableParsesExistingStockValue() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("stock:trip:42")).thenReturn("17");

        assertThat(inventoryGateway.available(42L)).isEqualTo(17);
    }

    private static RedisScript<Long> anyRedisScript() {
        return ArgumentMatchers.any();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static ArgumentCaptor<RedisScript<Long>> redisScriptCaptor() {
        return (ArgumentCaptor) ArgumentCaptor.forClass(RedisScript.class);
    }

    private static int indexOf(String value, String fragment) {
        return value.indexOf(fragment);
    }

    @SuppressWarnings("unchecked")
    private static ValueOperations<String, String> mockValueOperations() {
        return mock(ValueOperations.class);
    }
}
