package com.codigosintetico.llmport.screening.domain;

import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.screening.domain.Evidence.Assessed;
import com.codigosintetico.llmport.screening.domain.Evidence.Unassessed;
import com.codigosintetico.llmport.shared.domain.Money;

public record ScreeningPolicy(Money reviewThreshold, Money standardThreshold) {

    public TaskTier tierFor(Money amount) {
        if (amount.isAtLeast(reviewThreshold)) {
            return TaskTier.QUALITY;
        }
        return amount.isAtLeast(standardThreshold) ? TaskTier.BALANCED : TaskTier.FAST;
    }

    public Ruling rule(Money amount, Evidence evidence) {
        return switch (evidence) {
            case Unassessed(String why) -> Ruling.held(ScreeningGround.NOT_ASSESSED, "not assessed: " + why);
            case Assessed(ModelAssessment assessment, _) -> ruleOnAssessment(amount, assessment);
        };
    }

    private Ruling ruleOnAssessment(Money amount, ModelAssessment assessment) {
        if (assessment.verdict() == ModelVerdict.SUSPICIOUS) {
            return Ruling.held(ScreeningGround.FLAGGED_BY_MODEL, "flagged by the model: " + assessment.rationale());
        }
        if (amount.isAtLeast(reviewThreshold)) {
            return Ruling.held(ScreeningGround.REVIEW_THRESHOLD, "amount is at or above the human review threshold");
        }
        return Ruling.cleared(assessment.rationale());
    }
}
