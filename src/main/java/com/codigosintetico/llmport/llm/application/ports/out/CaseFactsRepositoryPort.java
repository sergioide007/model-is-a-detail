package com.codigosintetico.llmport.llm.application.ports.out;

import com.codigosintetico.llmport.llm.domain.model.CaseFacts;
import java.util.Optional;

public interface CaseFactsRepositoryPort {

    void save(CaseFacts caseFacts);

    Optional<CaseFacts> findByCaseId(String caseId);
}
