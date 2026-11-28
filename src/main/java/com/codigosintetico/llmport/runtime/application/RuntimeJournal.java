package com.codigosintetico.llmport.runtime.application;

import com.codigosintetico.llmport.runtime.domain.RuntimeSnapshot;

public interface RuntimeJournal {

    void started(RuntimeSnapshot snapshot);

    void underPressure(RuntimeSnapshot snapshot, double threshold);
}
