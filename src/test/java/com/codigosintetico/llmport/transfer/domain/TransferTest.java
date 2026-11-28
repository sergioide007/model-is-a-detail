package com.codigosintetico.llmport.transfer.domain;

import static com.codigosintetico.llmport.support.Bank.CLOCK;
import static com.codigosintetico.llmport.support.Bank.pen;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class TransferTest {

    private final Transfer received =
            Transfer.receive("t-1", new TransferOrder("PE-001", "PE-002", pen("500")), CLOCK.instant());

    @Test
    void trf3_aReceivedTransferCannotBeSettledBeforeItIsScreenedAndApproved() {
        assertThatThrownBy(received::settle).isInstanceOf(IllegalTransition.class);
    }

    @Test
    void trf3_theOnlyPathToSettledGoesThroughScreeningAndApproval() {
        Transfer settled = received.startScreening().approve("clear").settle();

        assertThat(settled.status()).isEqualTo(TransferStatus.SETTLED);
    }

    @Test
    void trf3_aSettledTransferIsFinal() {
        Transfer settled = received.startScreening().approve("clear").settle();

        assertThatThrownBy(() -> settled.reject("too late")).isInstanceOf(IllegalTransition.class);
    }

    @Test
    void trf1_anOrderBetweenTheSameAccountIsRefused() {
        assertThatThrownBy(() -> new TransferOrder("PE-001", "PE-001", pen("10")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void trf1_anOrderWithoutAPositiveAmountIsRefused() {
        assertThatThrownBy(() -> new TransferOrder("PE-001", "PE-002", pen("0")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
