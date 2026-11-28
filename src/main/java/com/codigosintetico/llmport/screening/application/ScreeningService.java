package com.codigosintetico.llmport.screening.application;

import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.screening.domain.AgentReport;
import com.codigosintetico.llmport.screening.domain.Ruling;
import com.codigosintetico.llmport.screening.domain.ScreeningCase;
import com.codigosintetico.llmport.screening.domain.ScreeningCaseRepository;
import com.codigosintetico.llmport.screening.domain.ScreeningPolicy;
import com.codigosintetico.llmport.screening.domain.ScreeningRequest;
import com.codigosintetico.llmport.shared.domain.NotFound;
import java.time.Clock;

public final class ScreeningService {

    private final ScreeningAgent agent;
    private final ScreeningPolicy policy;
    private final ScreeningCaseRepository cases;
    private final ScreeningJournal journal;
    private final Clock clock;

    public ScreeningService(ScreeningAgent agent, ScreeningPolicy policy, ScreeningCaseRepository cases,
            ScreeningJournal journal, Clock clock) {
        this.agent = agent;
        this.policy = policy;
        this.cases = cases;
        this.journal = journal;
        this.clock = clock;
    }

    public ScreeningCase screen(ScreeningRequest request) {
        TaskTier tier = policy.tierFor(request.amount());
        AgentReport report = agent.assess(request, tier);
        Ruling ruling = policy.rule(request.amount(), report.evidence());
        ScreeningCase decided = ScreeningCase.decided(request.transferId(), ruling, report, clock.instant());
        cases.save(decided);
        journal.decided(decided, tier);
        return decided;
    }

    public ScreeningCase findByTransferId(String transferId) {
        return cases.findByTransferId(transferId).orElseThrow(() -> new NotFound("screening of transfer", transferId));
    }
}
