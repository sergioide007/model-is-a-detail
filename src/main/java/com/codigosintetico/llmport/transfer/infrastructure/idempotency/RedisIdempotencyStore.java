package com.codigosintetico.llmport.transfer.infrastructure.idempotency;

import com.codigosintetico.llmport.transfer.domain.IdempotencyStore;
import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;

public final class RedisIdempotencyStore implements IdempotencyStore {

    private static final String KEY_PREFIX = "transfer:idempotency:";

    private final StringRedisTemplate redis;
    private final Duration retention;

    public RedisIdempotencyStore(StringRedisTemplate redis, Duration retention) {
        this.redis = redis;
        this.retention = retention;
    }

    @Override
    public String transferIdOwning(String idempotencyKey, String candidateTransferId) {
        String key = KEY_PREFIX + idempotencyKey;
        Boolean isFirstRequest = redis.opsForValue().setIfAbsent(key, candidateTransferId, retention);
        return Boolean.TRUE.equals(isFirstRequest) ? candidateTransferId : redis.opsForValue().get(key);
    }
}
