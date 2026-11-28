package com.codigosintetico.llmport.prompt.application;

import com.codigosintetico.llmport.prompt.domain.PromptCatalog;
import com.codigosintetico.llmport.prompt.domain.RenderedPrompt;
import com.codigosintetico.llmport.shared.domain.NotFound;
import java.util.Map;

public final class PromptService {

    private final PromptCatalog catalog;

    public PromptService(PromptCatalog catalog) {
        this.catalog = catalog;
    }

    public RenderedPrompt render(String id, Map<String, String> variables) {
        return catalog.find(id)
                .orElseThrow(() -> new NotFound("prompt", id))
                .render(variables);
    }
}
