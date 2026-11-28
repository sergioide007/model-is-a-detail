package com.codigosintetico.llmport.policy.infrastructure;

import com.codigosintetico.llmport.policy.domain.PolicyCatalog;
import com.codigosintetico.llmport.policy.domain.PolicyClause;
import java.io.InputStream;
import java.util.List;
import java.util.Objects;
import tools.jackson.databind.json.JsonMapper;

final class ClasspathPolicyCatalog implements PolicyCatalog {

    private static final String FILE = "/policies/transfer-policy.json";

    private final JsonMapper json;

    ClasspathPolicyCatalog(JsonMapper json) {
        this.json = json;
    }

    @Override
    public List<PolicyClause> clauses() {
        InputStream file = Objects.requireNonNull(getClass().getResourceAsStream(FILE), FILE);
        return json.readValue(file, PolicyFile.class).clauses();
    }

    private record PolicyFile(String version, List<PolicyClause> clauses) {
    }
}
