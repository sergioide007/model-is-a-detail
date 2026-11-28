package com.codigosintetico.llmport.prompt.domain;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record PromptTemplate(String id, String version, String system, String userTemplate) {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");

    public RenderedPrompt render(Map<String, String> variables) {
        return new RenderedPrompt(id, version, system, fill(userTemplate, variables));
    }

    private String fill(String template, Map<String, String> variables) {
        return PLACEHOLDER.matcher(template)
                .replaceAll(placeholder -> Matcher.quoteReplacement(valueOf(placeholder.group(1), variables)));
    }

    private String valueOf(String name, Map<String, String> variables) {
        String value = variables.get(name);
        if (value == null) {
            throw new UnresolvedPlaceholder(id, name);
        }
        return value;
    }
}
