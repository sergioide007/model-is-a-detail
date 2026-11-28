package com.codigosintetico.llmport.screening.infrastructure;

import static com.codigosintetico.llmport.support.CapturedLogs.valueOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.screening.domain.ScreeningCase;
import com.codigosintetico.llmport.screening.domain.ScreeningDecision;
import com.codigosintetico.llmport.screening.domain.ScreeningGround;
import com.codigosintetico.llmport.support.CapturedLogs;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class Slf4jScreeningJournalTest {

    @Test
    void obs4_theDecisionIsLoggedAsCodesAndNeverAsTheWordsOfTheModel() {
        ScreeningCase cleared = caseOf(ScreeningDecision.CLEARED, ScreeningGround.CLEAR_ASSESSMENT);
        try (CapturedLogs logs = CapturedLogs.of("journal.screening")) {
            new Slf4jScreeningJournal().decided(cleared, TaskTier.FAST);

            ILoggingEvent event = logs.only();
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(valueOf(event, "ground")).isEqualTo("CLEAR_ASSESSMENT");
            assertThat(valueOf(event, "prompt")).isEqualTo("transfer-screening@1.0.0");
            assertThat(valueOf(event, "policyClauses")).isEqualTo("POL-03,POL-01");
            assertThat(event.getFormattedMessage() + event.getKeyValuePairs()).doesNotContain("Rosa");
        }
    }

    @Test
    void obs5_aCaseThatNobodyAssessedIsAWarning() {
        try (CapturedLogs logs = CapturedLogs.of("journal.screening")) {
            new Slf4jScreeningJournal().decided(caseOf(ScreeningDecision.HELD, ScreeningGround.NOT_ASSESSED), TaskTier.FAST);

            assertThat(logs.only().getLevel()).isEqualTo(Level.WARN);
        }
    }

    private static ScreeningCase caseOf(ScreeningDecision decision, ScreeningGround ground) {
        return new ScreeningCase("t-1", decision, ground, "Rosa Quispe pays her usual supplier",
                List.of("POL-03", "POL-01"), "transfer-screening@1.0.0", "gemini", Instant.EPOCH);
    }
}
