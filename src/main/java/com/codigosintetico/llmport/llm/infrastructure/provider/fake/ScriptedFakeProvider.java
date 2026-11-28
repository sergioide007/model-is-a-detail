package com.codigosintetico.llmport.llm.infrastructure.provider.fake;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.LlmProvider;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import java.time.Duration;

public final class ScriptedFakeProvider implements LlmProvider {

    private static final int CHARACTERS_PER_TOKEN = 4;

    private final String name;
    private final FakeScenario scenario;

    public ScriptedFakeProvider(String name, FakeScenario scenario) {
        this.name = name;
        this.scenario = scenario;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public Completion complete(ChatRequest request) {
        String answer = scenario.answer();
        int promptLength = request.system().length() + request.user().length();
        TokenUsage tokens = new TokenUsage(tokensIn(promptLength), tokensIn(answer.length()));
        return new Completion(answer, name, "scripted-" + scenario.name().toLowerCase(), tokens, Duration.ZERO);
    }

    private static int tokensIn(int characters) {
        return characters / CHARACTERS_PER_TOKEN;
    }
}
