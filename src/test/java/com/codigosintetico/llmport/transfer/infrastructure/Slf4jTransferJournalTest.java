package com.codigosintetico.llmport.transfer.infrastructure;

import static com.codigosintetico.llmport.support.CapturedLogs.valueOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.shared.domain.Money;
import com.codigosintetico.llmport.support.CapturedLogs;
import com.codigosintetico.llmport.transfer.domain.Transfer;
import com.codigosintetico.llmport.transfer.domain.TransferOrder;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class Slf4jTransferJournalTest {

    private final Transfer held = Transfer.receive("t-1", new TransferOrder("PE-001", "PE-002", Money.of("15000", "PEN")),
            Instant.EPOCH).startScreening().hold("amount is at or above the human review threshold");

    @Test
    void obs2_accountsAreMaskedAndAReviewerNameCannotForgeALogLine() {
        try (CapturedLogs logs = CapturedLogs.of("journal.transfer")) {
            new Slf4jTransferJournal().reviewedBy("ana.torres\n12:00:00 INFO forged", held.releaseBy("ana.torres"));

            ILoggingEvent event = logs.only();
            assertThat(valueOf(event, "from")).isEqualTo("**-001");
            assertThat(valueOf(event, "to")).isEqualTo("**-002");
            assertThat(valueOf(event, "amount")).startsWith("15000");
            assertThat(valueOf(event, "status")).isEqualTo("APPROVED");
            assertThat(valueOf(event, "decidedBy")).doesNotContain("\n");
        }
    }

    @Test
    void obs3_everyLineLoggedWhileATransferIsScreenedCarriesItsId() {
        String seenInside = new Slf4jTransferJournal().tracing(held, () -> MDC.get("transferId"));

        assertThat(seenInside).isEqualTo("t-1");
        assertThat(MDC.get("transferId")).isNull();
    }
}
