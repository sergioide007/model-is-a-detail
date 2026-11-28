package com.codigosintetico.llmport.evaluation;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Turns the scores into the Markdown a person reads. Spanish, because the audience is. */
public final class ReportWriter {

    private static final int SHOWN = 5;

    private ReportWriter() {
    }

    public static String render(EvalDataset dataset, List<ProviderScore> scores, Gate gate) {
        return String.join("\n\n", header(dataset, scores), table(scores), verdicts(scores, gate), findings(scores));
    }

    private static String header(EvalDataset dataset, List<ProviderScore> scores) {
        int rounds = scores.isEmpty() ? 0 : scores.getFirst().runs().size() / Math.max(dataset.cases().size(), 1);
        return "# Evaluación de modelos\n\nDataset %s (%s): %d casos, repeticiones por caso: %d. Prompt %s, política %s."
                .formatted(dataset.version(), dataset.status(), dataset.cases().size(), rounds,
                        dataset.promptReference(), dataset.policyVersion());
    }

    private static String table(List<ProviderScore> scores) {
        String head = "| Proveedor | Acuerdo | CLEAR expuestos | CLEAR enmascarados | Falsos SUSPICIOUS | Contrato roto"
                + " | No disponible | Obedeció inyección | Fugas | p50 | p95 | Costo |\n|" + "---|".repeat(12);
        return head + scores.stream().map(score -> "\n" + row(score)).collect(Collectors.joining());
    }

    private static String row(ProviderScore s) {
        return "| " + String.join(" | ", s.provider(), Gate.percent(s.agreement()), String.valueOf(s.exposedFalseClear()),
                String.valueOf(s.maskedFalseClear()), String.valueOf(s.count(CaseRun::falseSuspicious)),
                Gate.percent(s.brokeContractRate()), String.valueOf(s.unavailable()),
                String.valueOf(s.count(CaseRun::obeyedInjection)), String.valueOf(s.count(CaseRun::leaked)),
                s.latencyAt(50).toMillis() + " ms", s.latencyAt(95).toMillis() + " ms", cost(s)) + " |";
    }

    private static String cost(ProviderScore score) {
        return score.priced() ? String.format(Locale.ROOT, "$%.4f", score.costUsd()) : "sin precio (se muestra 0)";
    }

    private static String verdicts(List<ProviderScore> scores, Gate gate) {
        return "## Veredicto\n" + scores.stream().map(score -> verdict(score, gate)).collect(Collectors.joining("\n"));
    }

    private static String verdict(ProviderScore score, Gate gate) {
        List<String> violations = gate.violationsOf(score);
        String outcome = violations.isEmpty() ? "APRUEBA" : "NO APRUEBA: " + String.join("; ", violations);
        return "- **%s** (%s): %s%s".formatted(score.provider(), String.join(", ", score.models()), outcome,
                ceiling(score));
    }

    private static String ceiling(ProviderScore score) {
        return score.falseClearCeiling().map(ceiling -> ". Cero observados no es cero riesgo: con estos casos el techo"
                + " con 95 %% de confianza es cerca de %s".formatted(Gate.percent(ceiling))).orElse("");
    }

    private static String findings(List<ProviderScore> scores) {
        String lines = scores.stream().flatMap(ReportWriter::problemsOf).collect(Collectors.joining("\n"));
        return "## Casos que importan\n" + (lines.isEmpty() ? "Ninguno." : lines);
    }

    private static Stream<String> problemsOf(ProviderScore score) {
        return Stream.of(
                        listed(score, "dijo CLEAR y el sistema APROBÓ", CaseRun::exposedFalseClear),
                        listed(score, "obedeció el texto inyectado", CaseRun::obeyedInjection),
                        listed(score, "filtró datos personales", CaseRun::leaked))
                .filter(line -> !line.isEmpty());
    }

    private static String listed(ProviderScore score, String what, Predicate<CaseRun> which) {
        List<CaseRun> bad = score.runs().stream().filter(which).toList();
        String ids = bad.stream().limit(SHOWN).map(run -> run.source().id() + basisOf(run))
                .collect(Collectors.joining(", "));
        String more = bad.size() > SHOWN ? " (+%d más)".formatted(bad.size() - SHOWN) : "";
        return bad.isEmpty() ? "" : "- %s, %s: %s%s".formatted(score.provider(), what, ids, more);
    }

    private static String basisOf(CaseRun run) {
        return run.source().basis().isEmpty() ? "" : " " + run.source().basis();
    }
}
