package com.codigosintetico.llmport.usage.application;

import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.usage.domain.LlmCall;

public interface UsageJournal {

    void charged(LlmCall call);

    void downgraded(TaskTier requested, TaskTier granted, String why);

    void denied(TaskTier requested, String why);
}
