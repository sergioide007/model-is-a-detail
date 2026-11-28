package com.codigosintetico.llmport.prompt.domain;

import java.util.Optional;

public interface PromptCatalog {

    Optional<PromptTemplate> find(String id);
}
