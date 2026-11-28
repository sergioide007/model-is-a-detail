package com.codigosintetico.llmport.screening.domain;

import java.time.Instant;
import java.util.List;

public record ScreeningCase(
        String transferId,
        ScreeningDecision decision,
        ScreeningGround ground,
        String reason,
        List<String> policyClauseIds,
        String promptReference,
        String answeredBy,
        Instant decidedAt) {

    public static ScreeningCase decided(String transferId, Ruling ruling, AgentReport report, Instant now) {
        return new ScreeningCase(transferId, ruling.decision(), ruling.ground(), ruling.reason(),
                report.policyClauseIds(), report.promptReference(), report.evidence().answeredBy(), now);
    }

    public boolean clearsTheTransfer() {
        return decision == ScreeningDecision.CLEARED;
    }
}
