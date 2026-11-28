package com.codigosintetico.llmport.usage.domain;

import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.TaskTier;
import java.math.BigDecimal;
import java.time.Instant;

public record LlmCall(Completion completion, TaskTier tier, BigDecimal costUsd, Instant at) {
}
