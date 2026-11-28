package com.codigosintetico.llmport.llm.infrastructure.adapters.persistence;

import com.codigosintetico.llmport.llm.application.ports.out.CaseFactsRepositoryPort;
import com.codigosintetico.llmport.llm.domain.model.CaseFacts;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryCaseFactsAdapter implements CaseFactsRepositoryPort {

    private final Map<String, CaseFacts> store = new ConcurrentHashMap<>();

    @Override
    public void save(CaseFacts caseFacts) {
        store.put(caseFacts.caseId(), caseFacts);
    }

    @Override
    public Optional<CaseFacts> findByCaseId(String caseId) {
        return Optional.ofNullable(store.get(caseId));
    }
}
