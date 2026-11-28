package com.codigosintetico.llmport.prompt.domain;

public record RenderedPrompt(String id, String version, String system, String user) {

    public String reference() {
        return id + "@" + version;
    }
}
