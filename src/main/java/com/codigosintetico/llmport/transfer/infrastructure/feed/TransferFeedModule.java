package com.codigosintetico.llmport.transfer.infrastructure.feed;

import com.codigosintetico.llmport.transfer.domain.TransferRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

@Configuration
class TransferFeedModule {

    @Bean
    @ConditionalOnProperty(name = "storage.transfer-feed", havingValue = "memory", matchIfMissing = true)
    TransferFeed localTransferFeed() {
        return new LocalTransferFeed();
    }

    @Bean
    @ConditionalOnProperty(name = "storage.transfer-feed", havingValue = "redis")
    RedisTransferFeed redisTransferFeed(StringRedisTemplate redis, @Lazy TransferRepository transfers) {
        return new RedisTransferFeed(redis, transfers::findById);
    }

    @Bean
    @ConditionalOnProperty(name = "storage.transfer-feed", havingValue = "redis")
    RedisMessageListenerContainer transferFeedListener(RedisConnectionFactory redis, RedisTransferFeed feed) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(redis);
        container.addMessageListener(feed, RedisTransferFeed.CHANNEL);
        return container;
    }
}
