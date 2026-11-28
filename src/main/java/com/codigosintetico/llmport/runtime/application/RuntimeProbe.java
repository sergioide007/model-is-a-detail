package com.codigosintetico.llmport.runtime.application;

import com.codigosintetico.llmport.runtime.domain.RuntimeSnapshot;

public interface RuntimeProbe {

    RuntimeSnapshot read();
}
