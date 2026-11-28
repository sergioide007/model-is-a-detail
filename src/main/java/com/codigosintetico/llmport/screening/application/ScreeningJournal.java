package com.codigosintetico.llmport.screening.application;

import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.screening.domain.ScreeningCase;

public interface ScreeningJournal {

    void decided(ScreeningCase decided, TaskTier requestedTier);
}
