package com.codigosintetico.llmport.screening.infrastructure.cases;

import com.codigosintetico.llmport.screening.domain.ScreeningCase;
import com.codigosintetico.llmport.screening.domain.ScreeningCaseRepository;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryScreeningCaseRepository implements ScreeningCaseRepository {

    private final Map<String, ScreeningCase> casesByTransferId = new ConcurrentHashMap<>();

    @Override
    public void save(ScreeningCase screeningCase) {
        casesByTransferId.put(screeningCase.transferId(), screeningCase);
    }

    @Override
    public Optional<ScreeningCase> findByTransferId(String transferId) {
        return Optional.ofNullable(casesByTransferId.get(transferId));
    }
}
