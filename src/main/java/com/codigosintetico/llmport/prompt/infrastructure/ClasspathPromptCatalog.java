package com.codigosintetico.llmport.prompt.infrastructure;

import com.codigosintetico.llmport.prompt.domain.PromptCatalog;
import com.codigosintetico.llmport.prompt.domain.PromptTemplate;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;
import tools.jackson.databind.json.JsonMapper;

public final class ClasspathPromptCatalog implements PromptCatalog {

    private final JsonMapper json;

    public ClasspathPromptCatalog(JsonMapper json) {
        this.json = json;
    }

    @Override
    public Optional<PromptTemplate> find(String id) {
        InputStream file = getClass().getResourceAsStream("/prompts/" + id + ".json");
        return Optional.ofNullable(file).map(this::read);
    }

    private PromptTemplate read(InputStream file) {
        return json.readValue(file, PromptFile.class).toTemplate();
    }

    private record PromptFile(String id, String version, List<String> system, List<String> user) {

        PromptTemplate toTemplate() {
            return new PromptTemplate(id, version, String.join("\n", system), String.join("\n", user));
        }
    }
}
