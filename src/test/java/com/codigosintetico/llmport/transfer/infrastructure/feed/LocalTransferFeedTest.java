package com.codigosintetico.llmport.transfer.infrastructure.feed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.codigosintetico.llmport.shared.domain.Money;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferOrder;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import reactor.core.Disposable;

class LocalTransferFeedTest {

    private static final int FOLLOWERS = 10_000;
    private static final int TRANSFERS = 100;

    private final LocalTransferFeed feed = new LocalTransferFeed();

    @Test
    void str5_tenThousandFollowersEachReceiveOnlyTheirTransferAndLeaveNothingBehind() {
        AtomicInteger delivered = new AtomicInteger();
        AtomicInteger misdelivered = new AtomicInteger();
        List<Disposable> followers = IntStream.range(0, FOLLOWERS).mapToObj(n -> follow("t-" + n % TRANSFERS,
                delivered, misdelivered)).toList();

        IntStream.range(0, TRANSFERS).parallel().forEach(n -> feed.publish(transfer("t-" + n)));
        await().atMost(Duration.ofSeconds(5)).until(() -> delivered.get() == FOLLOWERS);
        followers.forEach(Disposable::dispose);

        assertThat(misdelivered).hasValue(0);
        assertThat(feed.followers()).isZero();
    }

    private Disposable follow(String id, AtomicInteger delivered, AtomicInteger misdelivered) {
        return feed.changesOf(id).subscribe(transfer -> (transfer.id().equals(id) ? delivered : misdelivered)
                .incrementAndGet());
    }

    private static Transfer transfer(String id) {
        TransferOrder order = new TransferOrder("PE-001", "PE-002", Money.of("10", "PEN"));
        return Transfer.receive(id, order, Instant.EPOCH);
    }
}
