package com.codigosintetico.llmport.transfer.infrastructure;

import com.codigosintetico.llmport.account.application.AccountService;
import com.codigosintetico.llmport.screening.application.ScreeningService;
import com.codigosintetico.llmport.shared.application.UnitOfWork;
import com.codigosintetico.llmport.transfer.application.RequestTransfer;
import com.codigosintetico.llmport.transfer.application.ScreenReceivedTransfers;
import com.codigosintetico.llmport.transfer.application.SettleApprovedTransfers;
import com.codigosintetico.llmport.transfer.application.TransferJournal;
import com.codigosintetico.llmport.transfer.application.TransferService;
import com.codigosintetico.llmport.transfer.domain.IdempotencyStore;
import com.codigosintetico.llmport.transfer.domain.TransferRepository;
import com.codigosintetico.llmport.transfer.infrastructure.feed.PublishingTransferJournal;
import com.codigosintetico.llmport.transfer.infrastructure.feed.TransferFeed;
import com.codigosintetico.llmport.transfer.infrastructure.idempotency.InMemoryIdempotencyStore;
import com.codigosintetico.llmport.transfer.infrastructure.idempotency.RedisIdempotencyStore;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
class TransferModule {

    private final TransferFeed feed;

    TransferModule(TransferFeed feed) {
        this.feed = feed;
    }

    @Bean
    TransferRepository transferRepository(SpringDataTransferRepository repository) {
        return new JpaTransferRepository(repository);
    }

    @Bean
    TransferJournal transferJournal() {
        return new PublishingTransferJournal(new Slf4jTransferJournal(), feed);
    }

    @Bean
    TransferService transferService(TransferRepository transfers, AccountService accounts) {
        return new TransferService(transfers, accounts, transferJournal());
    }

    @Bean
    TransferTimeline transferTimeline(TransferService transfers, TransferProperties properties) {
        return new TransferTimeline(transfers, feed, properties.follow());
    }

    @Bean
    RequestTransfer requestTransfer(
            TransferRepository transfers, IdempotencyStore idempotency, AccountService accounts, Clock clock) {
        return new RequestTransfer(transfers, idempotency, accounts, transferJournal(), clock);
    }

    @Bean
    ScreenReceivedTransfers screenReceivedTransfers(
            TransferRepository transfers, AccountService accounts, ScreeningService screening,
            TransferProperties properties) {
        return new ScreenReceivedTransfers(transfers, accounts, screening, transferJournal(), properties.screening());
    }

    @Bean
    SettleApprovedTransfers settleApprovedTransfers(
            TransferRepository transfers, AccountService accounts, UnitOfWork unitOfWork,
            TransferProperties properties) {
        return new SettleApprovedTransfers(transfers, accounts, unitOfWork, transferJournal(), properties.settlement());
    }

    @Bean
    @ConditionalOnProperty(name = "storage.idempotency", havingValue = "memory", matchIfMissing = true)
    IdempotencyStore inMemoryIdempotencyStore() {
        return new InMemoryIdempotencyStore();
    }

    @Bean
    @ConditionalOnProperty(name = "storage.idempotency", havingValue = "redis")
    IdempotencyStore redisIdempotencyStore(StringRedisTemplate redis, TransferProperties properties) {
        return new RedisIdempotencyStore(redis, properties.idempotencyRetention());
    }
}
