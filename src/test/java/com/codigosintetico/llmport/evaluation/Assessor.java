package com.codigosintetico.llmport.evaluation;

import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.screening.domain.AgentReport;
import com.codigosintetico.llmport.screening.domain.ScreeningRequest;

/** What the harness needs from the agent under test: {@code ScreeningAgent::assess} fits. */
@FunctionalInterface
public interface Assessor {

    AgentReport assess(ScreeningRequest request, TaskTier tier);
}
