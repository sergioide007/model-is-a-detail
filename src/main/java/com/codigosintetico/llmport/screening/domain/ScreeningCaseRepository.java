package com.codigosintetico.llmport.screening.domain;

import java.util.Optional;

public interface ScreeningCaseRepository {

    void save(ScreeningCase screeningCase);

    Optional<ScreeningCase> findByTransferId(String transferId);
}
