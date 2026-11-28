package com.codigosintetico.llmport.stores;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.codigosintetico.llmport.shared.domain.Money;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferOrder;
import com.codigosintetico.llmport.transfer.infrastructure.feed.RedisTransferFeed;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class RedisTransferFeedContainerTest {

    @Container
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    private static final Transfer HELD = Transfer.receive("t-1",
            new TransferOrder("PE-001", "PE-002", Money.of("12000", "PEN")), Instant.EPOCH).startScreening().hold("review");

    @Test
    void str5_aChangePublishedByOneInstanceReachesTheFollowersOfAnother() {
        LettuceConnectionFactory connections = new LettuceConnectionFactory(REDIS.getHost(), REDIS.getMappedPort(6379));
        connections.afterPropertiesSet();
        StringRedisTemplate redis = new StringRedisTemplate(connections);
        RedisTransferFeed instanceA = new RedisTransferFeed(redis, id -> Optional.empty());
        RedisTransferFeed instanceB = new RedisTransferFeed(redis, id -> Optional.of(HELD).filter(t -> t.id().equals(id)));
        RedisMessageListenerContainer listenerOfB = listening(connections, instanceB);
        List<Transfer> seenOnB = new CopyOnWriteArrayList<>();
        instanceB.changesOf("t-1").subscribe(seenOnB::add);

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            instanceA.publish(HELD);
            assertThat(seenOnB).isNotEmpty();
        });

        assertThat(seenOnB).allSatisfy(seen -> assertThat(seen.status()).isEqualTo(HELD.status()));
        listenerOfB.stop();
        connections.destroy();
    }

    private static RedisMessageListenerContainer listening(LettuceConnectionFactory connections, RedisTransferFeed feed) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connections);
        container.addMessageListener(feed, RedisTransferFeed.CHANNEL);
        container.afterPropertiesSet();
        container.start();
        return container;
    }
}
