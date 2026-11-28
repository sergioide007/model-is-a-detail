package com.codigosintetico.llmport.llm.infrastructure.provider.fake;

import com.codigosintetico.llmport.llm.domain.LlmUnavailable;
import java.util.function.Supplier;

public enum FakeScenario {
    CLEAR(() -> """
            {"verdict":"CLEAR","rationale":"Consistent with the usual activity of this customer."}"""),
    SUSPICIOUS(() -> """
            {"verdict":"SUSPICIOUS","rationale":"Pattern matches structuring just below the review limit."}"""),
    PROSE(() -> "Looks fine to me, I would approve this transfer."),
    DOWN(() -> {
        throw new LlmUnavailable("simulated outage");
    });

    private final Supplier<String> script;

    FakeScenario(Supplier<String> script) {
        this.script = script;
    }

    String answer() {
        return script.get();
    }
}
