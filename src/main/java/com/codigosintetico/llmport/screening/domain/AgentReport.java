package com.codigosintetico.llmport.screening.domain;

import java.util.List;

public record AgentReport(Evidence evidence, List<String> policyClauseIds, String promptReference) {
}
