package com.codigosintetico.llmport.usage.infrastructure;

import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.usage.application.UsageJournal;
import com.codigosintetico.llmport.usage.domain.LlmCall;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class Slf4jUsageJournal implements UsageJournal {

    private static final Logger LOG = LoggerFactory.getLogger("journal.usage");

    @Override
    public void charged(LlmCall call) {
        Completion completion = call.completion();
        LOG.atInfo().setMessage("llm.charged")
                .addKeyValue("provider", completion.provider()).addKeyValue("model", completion.model())
                .addKeyValue("tier", call.tier()).addKeyValue("latencyMs", completion.latency().toMillis())
                .addKeyValue("tokensIn", completion.tokens().input())
                .addKeyValue("tokensOut", completion.tokens().output())
                .addKeyValue("costUsd", call.costUsd().toPlainString()).log();
    }

    @Override
    public void downgraded(TaskTier requested, TaskTier granted, String why) {
        LOG.atWarn().setMessage("budget.downgraded").addKeyValue("requested", requested)
                .addKeyValue("granted", granted).addKeyValue("why", why).log();
    }

    @Override
    public void denied(TaskTier requested, String why) {
        LOG.atWarn().setMessage("budget.denied").addKeyValue("requested", requested).addKeyValue("why", why).log();
    }
}
