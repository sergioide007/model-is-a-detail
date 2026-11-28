package com.codigosintetico.llmport.policy.domain;

import java.util.List;

public interface PolicyIndex {

    void store(PolicyClause clause, Embedding embedding);

    List<PolicyClause> nearestTo(Embedding embedding, int limit);
}
