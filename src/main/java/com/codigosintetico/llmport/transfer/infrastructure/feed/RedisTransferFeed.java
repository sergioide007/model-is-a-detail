package com.codigosintetico.llmport.transfer.infrastructure.feed;

import com.codigosintetico.llmport.transfer.domain.Transfer;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import reactor.core.publisher.Flux;

public final class RedisTransferFeed implements TransferFeed, MessageListener {

    public static final ChannelTopic CHANNEL = new ChannelTopic("transfers.status-changed");

    private final LocalTransferFeed local = new LocalTransferFeed();
    private final StringRedisTemplate redis;
    private final Function<String, Optional<Transfer>> reader;

    public RedisTransferFeed(StringRedisTemplate redis, Function<String, Optional<Transfer>> reader) {
        this.redis = redis;
        this.reader = reader;
    }

    @Override
    public void publish(Transfer transfer) {
        redis.convertAndSend(CHANNEL.getTopic(), transfer.id());
    }

    @Override
    public Flux<Transfer> changesOf(String transferId) {
        return local.changesOf(transferId);
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        if (local.hasFollowers()) {
            reader.apply(new String(message.getBody(), StandardCharsets.UTF_8)).ifPresent(local::publish);
        }
    }
}
