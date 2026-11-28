package com.codigosintetico.llmport.transfer.infrastructure;

import com.codigosintetico.llmport.shared.application.Caller;
import com.codigosintetico.llmport.transfer.application.TransferService;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferStatus;
import com.codigosintetico.llmport.transfer.infrastructure.feed.TransferFeed;
import java.time.Duration;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

public final class TransferTimeline {

    private static final Set<TransferStatus> UNDECIDED = EnumSet.of(TransferStatus.RECEIVED, TransferStatus.SCREENING);

    private final TransferService transfers;
    private final TransferFeed feed;
    private final FollowLimits limits;

    public TransferTimeline(TransferService transfers, TransferFeed feed, FollowLimits limits) {
        this.transfers = transfers;
        this.feed = feed;
        this.limits = limits;
    }

    public Flux<Transfer> follow(Caller caller, String id) {
        Transfer now = transfers.findFor(caller, id);
        return Flux.defer(() -> Flux.merge(Flux.just(now), sourcesOf(caller, id)).filter(new OnlyNewer()))
                .distinctUntilChanged(Transfer::status)
                .takeUntil(TransferTimeline::isFinal)
                .take(limits.maxDuration());
    }

    public Mono<Transfer> decision(Caller caller, String id, Duration wait) {
        return follow(caller, id).take(limits.capped(wait)).takeUntil(TransferTimeline::isDecided).last();
    }

    private Flux<Transfer> sourcesOf(Caller caller, String id) {
        return Flux.merge(feed.changesOf(id), read(caller, id), reconciliationOf(caller, id));
    }

    private Flux<Transfer> reconciliationOf(Caller caller, String id) {
        return Flux.interval(limits.reconcileEvery()).onBackpressureDrop().concatMap(tick -> read(caller, id));
    }

    private Mono<Transfer> read(Caller caller, String id) {
        return Mono.fromCallable(() -> transfers.findFor(caller, id)).subscribeOn(Schedulers.boundedElastic());
    }

    private static boolean isDecided(Transfer transfer) {
        return !UNDECIDED.contains(transfer.status());
    }

    private static boolean isFinal(Transfer transfer) {
        return Arrays.stream(TransferStatus.values()).noneMatch(transfer.status()::canBecome);
    }

    private static final class OnlyNewer implements Predicate<Transfer> {

        private long newest = Long.MIN_VALUE;

        @Override
        public boolean test(Transfer transfer) {
            boolean newer = transfer.version() > newest;
            newest = Math.max(newest, transfer.version());
            return newer;
        }
    }
}
