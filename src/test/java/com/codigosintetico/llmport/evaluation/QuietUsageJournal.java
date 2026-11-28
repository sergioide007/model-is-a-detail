package com.codigosintetico.llmport.evaluation;

import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.usage.application.UsageJournal;
import com.codigosintetico.llmport.usage.domain.LlmCall;

final class QuietUsageJournal implements UsageJournal {

    @Override
    public void charged(LlmCall call) {
    }

    @Override
    public void downgraded(TaskTier requested, TaskTier granted, String why) {
    }

    @Override
    public void denied(TaskTier requested, String why) {
    }
}
