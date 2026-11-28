package com.codigosintetico.llmport.policy.infrastructure.index;

import com.codigosintetico.llmport.policy.domain.Embedding;
import com.codigosintetico.llmport.policy.domain.PolicyClause;
import com.codigosintetico.llmport.policy.domain.PolicyIndex;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryPolicyIndex implements PolicyIndex {

    private final Map<PolicyClause, Embedding> embeddings = new ConcurrentHashMap<>();

    @Override
    public void store(PolicyClause clause, Embedding embedding) {
        embeddings.put(clause, embedding);
    }

    @Override
    public List<PolicyClause> nearestTo(Embedding embedding, int limit) {
        Comparator<PolicyClause> bySimilarity = Comparator.comparingDouble(
                clause -> embeddings.get(clause).similarityTo(embedding));
        return embeddings.keySet().stream().sorted(bySimilarity.reversed()).limit(limit).toList();
    }
}
