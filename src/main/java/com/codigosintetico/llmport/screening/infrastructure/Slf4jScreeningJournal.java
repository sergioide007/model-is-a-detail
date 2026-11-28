package com.codigosintetico.llmport.screening.infrastructure;

import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.screening.application.ScreeningJournal;
import com.codigosintetico.llmport.screening.domain.ScreeningCase;
import com.codigosintetico.llmport.screening.domain.ScreeningGround;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.spi.LoggingEventBuilder;

final class Slf4jScreeningJournal implements ScreeningJournal {

    private static final Logger LOG = LoggerFactory.getLogger("journal.screening");

    @Override
    public void decided(ScreeningCase decided, TaskTier requestedTier) {
        levelFor(decided).setMessage("screening.decided")
                .addKeyValue("transferId", decided.transferId())
                .addKeyValue("decision", decided.decision()).addKeyValue("ground", decided.ground())
                .addKeyValue("tierRequested", requestedTier).addKeyValue("answeredBy", decided.answeredBy())
                .addKeyValue("prompt", decided.promptReference())
                .addKeyValue("policyClauses", String.join(",", decided.policyClauseIds())).log();
    }

    private static LoggingEventBuilder levelFor(ScreeningCase decided) {
        return decided.ground() == ScreeningGround.NOT_ASSESSED ? LOG.atWarn() : LOG.atInfo();
    }
}
