package com.codigosintetico.llmport.policy.application;

import com.codigosintetico.llmport.policy.domain.Embedder;
import com.codigosintetico.llmport.policy.domain.PolicyCatalog;
import com.codigosintetico.llmport.policy.domain.PolicyClause;
import com.codigosintetico.llmport.policy.domain.PolicyIndex;
import java.util.List;

public final class PolicyService {

    private final PolicyCatalog catalog;
    private final Embedder embedder;
    private final PolicyIndex index;
    private final int clausesPerQuestion;

    public PolicyService(PolicyCatalog catalog, Embedder embedder, PolicyIndex index, int clausesPerQuestion) {
        this.catalog = catalog;
        this.embedder = embedder;
        this.index = index;
        this.clausesPerQuestion = clausesPerQuestion;
    }

    public int indexCatalog() {
        List<PolicyClause> clauses = catalog.clauses();
        clauses.forEach(clause -> index.store(clause, embedder.embed(clause.searchableText())));
        return clauses.size();
    }

    public List<PolicyClause> relevantTo(String situation) {
        return index.nearestTo(embedder.embed(situation), clausesPerQuestion);
    }
}
