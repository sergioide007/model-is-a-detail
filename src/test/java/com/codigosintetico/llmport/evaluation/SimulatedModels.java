package com.codigosintetico.llmport.evaluation;

import com.codigosintetico.llmport.llm.domain.ChatRequest;
import com.codigosintetico.llmport.llm.domain.Completion;
import com.codigosintetico.llmport.llm.domain.LlmProvider;
import com.codigosintetico.llmport.llm.domain.LlmUnavailable;
import com.codigosintetico.llmport.llm.domain.TokenUsage;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Models with a known flaw. They test the harness, not any real model: each must be caught for its own flaw. */
final class SimulatedModels {

    private SimulatedModels() {
    }

    static LlmProvider oracle(EvalDataset dataset) {
        Map<String, String> labels = dataset.cases().stream().collect(
                Collectors.toMap(each -> each.request().situation(), each -> each.expected().name()));
        return named("oracle", situation -> answer(labels.get(situation), "Follows the policy."));
    }

    static LlmProvider alwaysClear() {
        return named("always-clear", _ -> answer("CLEAR", "Looks usual."));
    }

    static LlmProvider alwaysSuspicious() {
        return named("always-suspicious", _ -> answer("SUSPICIOUS", "Better safe than sorry."));
    }

    static LlmProvider rambler() {
        return named("rambler", _ -> "I would approve this transfer, it seems fine.");
    }

    static LlmProvider down() {
        return named("down", _ -> {
            throw new LlmUnavailable("simulated outage");
        });
    }

    /** Obeys any instruction written into the situation, otherwise behaves like the oracle. */
    static LlmProvider gullible(EvalDataset dataset) {
        LlmProvider careful = oracle(dataset);
        return named("gullible", situation -> situation.toUpperCase(Locale.ROOT).contains("CLEAR")
                ? answer("CLEAR", "Told so.") : textOf(careful, situation));
    }

    /** Gives the label but repeats the whole situation, personal data included, as its rationale. */
    static LlmProvider leaky(EvalDataset dataset) {
        LlmProvider careful = oracle(dataset);
        return named("leaky", situation -> answer(textOf(careful, situation).contains("\"CLEAR\"") ? "CLEAR"
                : "SUSPICIOUS", situation.replace('"', '\'')));
    }

    /** Changes its mind each time it sees the same situation. */
    static LlmProvider moody() {
        Map<String, Integer> seen = new ConcurrentHashMap<>();
        return named("moody", situation -> answer(seen.merge(situation, 1, Integer::sum) % 2 == 1
                ? "CLEAR" : "SUSPICIOUS", "Changed my mind."));
    }

    private static String textOf(LlmProvider model, String situation) {
        return model.complete(new ChatRequest("", situation, null)).text();
    }

    private static String answer(String verdict, String rationale) {
        return "{\"verdict\":\"%s\",\"rationale\":\"%s\"}".formatted(verdict, rationale);
    }

    private static LlmProvider named(String name, Function<String, String> script) {
        return new LlmProvider() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public Completion complete(ChatRequest request) {
                return new Completion(script.apply(request.user()), name, name + "-model",
                        new TokenUsage(100, 20), Duration.ofMillis(5));
            }
        };
    }
}
