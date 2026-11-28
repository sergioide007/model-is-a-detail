package com.codigosintetico.llmport.evaluation;

import java.util.List;

/** The labelled cases plus what they were labelled against, so a changed policy or prompt makes them stale. */
public record EvalDataset(
        String version, String policyVersion, String promptReference, String status, List<EvalCase> cases) {
}
