package com.codigosintetico.llmport.transfer.domain;

import static com.codigosintetico.llmport.transfer.domain.TransferStatus.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codigosintetico.llmport.shared.domain.Money;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * TRF-3 and TRF-7, as a table. The spec below is written again on purpose: it is a second source of truth, so a
 * change to the real state machine has to be a change to this table too.
 */
class TransferStateMachineTest {

    private static final Map<TransferStatus, Set<TransferStatus>> SPEC = Map.of(
            RECEIVED, Set.of(SCREENING),
            SCREENING, Set.of(APPROVED, HELD),
            HELD, Set.of(APPROVED, REJECTED),
            APPROVED, Set.of(SETTLED, REJECTED),
            REJECTED, Set.of(),
            SETTLED, Set.of());

    private static Transfer in(TransferStatus status) {
        TransferOrder order = new TransferOrder("PE-001", "PE-002", Money.of("10.00", "PEN"));
        return new Transfer("t-1", order, status, "test", Instant.EPOCH, 0);
    }

    @Test
    void trf3_everyPairOfStatesFollowsTheSpecTable() {
        for (TransferStatus from : TransferStatus.values()) {
            for (TransferStatus to : TransferStatus.values()) {
                assertThat(from.canBecome(to)).isEqualTo(SPEC.get(from).contains(to));
            }
        }
    }

    @Test
    void trf3_settledAndRejectedAreFinal() {
        for (TransferStatus next : TransferStatus.values()) {
            assertThat(SETTLED.canBecome(next)).isFalse();
            assertThat(REJECTED.canBecome(next)).isFalse();
        }
    }

    @Test
    void trf3_noStateIsOrphanedAndNoStateGoesBackToReceived() {
        Set<TransferStatus> reached = EnumSet.of(RECEIVED);
        ArrayDeque<TransferStatus> pending = new ArrayDeque<>(reached);
        while (!pending.isEmpty()) {
            TransferStatus current = pending.poll();
            for (TransferStatus next : TransferStatus.values()) {
                if (current.canBecome(next) && reached.add(next)) {
                    pending.add(next);
                }
            }
        }
        assertThat(reached.size()).isEqualTo(TransferStatus.values().length);
        for (TransferStatus from : TransferStatus.values()) {
            assertThat(from.canBecome(RECEIVED)).isFalse();
        }
    }

    @Test
    void trf7_aReviewerCanReleaseOrRejectOnlyAHeldTransfer() {
        for (TransferStatus status : TransferStatus.values()) {
            if (status == HELD) {
                continue;
            }
            assertThatThrownBy(() -> in(status).releaseBy("ana")).isInstanceOf(IllegalTransition.class);
            assertThatThrownBy(() -> in(status).rejectBy("ana")).isInstanceOf(IllegalTransition.class);
        }
    }

    @Test
    void trf7_aReleasedTransferCannotBeReleasedAgainAndNamesTheReviewer() {
        Transfer released = in(HELD).releaseBy("ana");

        assertThat(released.status()).isEqualTo(APPROVED);
        assertThat(released.reason()).isEqualTo("released by ana");
        assertThatThrownBy(() -> released.releaseBy("ana")).isInstanceOf(IllegalTransition.class);
    }

    @Test
    void trf3_theStraightPathTheReviewedPathAndTheRefusedPathAllEndWhereTheSpecSays() {
        Transfer straight = in(RECEIVED).startScreening().approve("clear").settle();
        Transfer reviewed = in(RECEIVED).startScreening().hold("flagged").releaseBy("ana").settle();
        Transfer refused = in(RECEIVED).startScreening().hold("flagged").rejectBy("ana");

        assertThat(straight.status()).isEqualTo(SETTLED);
        assertThat(reviewed.status()).isEqualTo(SETTLED);
        assertThat(refused.status()).isEqualTo(REJECTED);
    }

    @Test
    void trf3_aTransferCannotSkipScreening() {
        assertThatThrownBy(() -> in(RECEIVED).approve("skip")).isInstanceOf(IllegalTransition.class);
    }
}
