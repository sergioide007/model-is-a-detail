package com.codigosintetico.llmport.llm.application.dto;

import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.domain.model.CaseFacts;
import com.codigosintetico.llmport.llm.domain.model.Scratchpad;

public record LlmRequest(
        TaskTier tier,
        String systemPrompt,
        String userPrompt,
        CaseFacts caseFacts,
        Scratchpad scratchpad) {

    public String formattedUserContext() {
        StringBuilder builder = new StringBuilder();
        if (caseFacts != null) {
            builder.append(caseFacts.asContextBlock()).append("\n\n");
        }
        if (scratchpad != null) {
            builder.append(scratchpad.asContextBlock()).append("\n\n");
        }
        return builder.append(userPrompt == null ? "" : userPrompt).toString();
    }
}
