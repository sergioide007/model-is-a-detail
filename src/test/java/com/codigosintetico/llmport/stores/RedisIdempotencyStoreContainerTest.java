package com.codigosintetico.llmport.stores;

import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.transfer.infrastructure.idempotency.RedisIdempotencyStore;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class RedisIdempotencyStoreContainerTest {

    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Test
    void sto1_theFirstRequestOwnsTheKeyAndRetriesGetTheSameTransfer() {
        LettuceConnectionFactory connections = new LettuceConnectionFactory(REDIS.getHost(), REDIS.getMappedPort(6379));
        connections.afterPropertiesSet();
        RedisIdempotencyStore store = new RedisIdempotencyStore(new StringRedisTemplate(connections), Duration.ofHours(1));

        assertThat(store.transferIdOwning("key-1", "transfer-a")).isEqualTo("transfer-a");
        assertThat(store.transferIdOwning("key-1", "transfer-b")).isEqualTo("transfer-a");
        connections.destroy();
    }
}
