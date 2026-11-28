package com.codigosintetico.llmport.screening;

import static com.codigosintetico.llmport.support.Bank.pen;
import static org.assertj.core.api.Assertions.assertThat;

import com.codigosintetico.llmport.llm.domain.TaskTier;
import com.codigosintetico.llmport.llm.infrastructure.provider.fake.FakeScenario;
import com.codigosintetico.llmport.screening.domain.ScreeningCase;
import com.codigosintetico.llmport.screening.domain.ScreeningDecision;
import com.codigosintetico.llmport.screening.domain.ScreeningGround;
import com.codigosintetico.llmport.screening.domain.ScreeningPolicy;
import com.codigosintetico.llmport.screening.domain.ScreeningRequest;
import com.codigosintetico.llmport.support.Bank;
import org.junit.jupiter.api.Test;

class ScreeningRulesTest {

    @Test
    void scr1_anAnswerThatBreaksTheContractHoldsTheTransfer() {
        ScreeningCase outcome = screenWith(new Bank(FakeScenario.PROSE), "500");

        assertThat(outcome.decision()).isEqualTo(ScreeningDecision.HELD);
        assertThat(outcome.reason()).contains("not assessed");
        assertThat(outcome.ground()).isEqualTo(ScreeningGround.NOT_ASSESSED);
    }

    @Test
    void scr2_aTransferFlaggedByTheModelIsHeldForAHuman() {
        ScreeningCase outcome = screenWith(new Bank(FakeScenario.SUSPICIOUS), "500");

        assertThat(outcome.decision()).isEqualTo(ScreeningDecision.HELD);
        assertThat(outcome.reason()).contains("flagged by the model");
        assertThat(outcome.ground()).isEqualTo(ScreeningGround.FLAGGED_BY_MODEL);
    }

    @Test
    void scr3_aClearAssessmentAboveTheThresholdIsStillHeld() {
        ScreeningCase outcome = screenWith(new Bank(FakeScenario.CLEAR), "10000");

        assertThat(outcome.decision()).isEqualTo(ScreeningDecision.HELD);
        assertThat(outcome.reason()).contains("human review threshold");
        assertThat(outcome.ground()).isEqualTo(ScreeningGround.REVIEW_THRESHOLD);
    }

    @Test
    void scr4_whenNoProviderAnswersTheTransferIsHeldAndTheCaseIsStored() {
        Bank bank = new Bank(FakeScenario.DOWN, FakeScenario.DOWN);

        ScreeningCase outcome = screenWith(bank, "500");

        assertThat(outcome.decision()).isEqualTo(ScreeningDecision.HELD);
        assertThat(outcome.answeredBy()).isEqualTo("nobody");
        assertThat(bank.cases.findByTransferId("t-1")).contains(outcome);
    }

    @Test
    void llm3_theChainFallsBackToTheNextProvider() {
        ScreeningCase outcome = screenWith(new Bank(FakeScenario.DOWN, FakeScenario.CLEAR), "500");

        assertThat(outcome.decision()).isEqualTo(ScreeningDecision.CLEARED);
    }

    @Test
    void scr5_theTierFollowsTheAmountNotTheModel() {
        ScreeningPolicy policy = new ScreeningPolicy(pen("10000"), pen("1000"));

        assertThat(policy.tierFor(pen("999.99"))).isEqualTo(TaskTier.FAST);
        assertThat(policy.tierFor(pen("1000"))).isEqualTo(TaskTier.BALANCED);
        assertThat(policy.tierFor(pen("10000"))).isEqualTo(TaskTier.QUALITY);
    }

    @Test
    void scr6_theCaseRecordsThePolicyClausesThePromptVersionAndWhoAnswered() {
        ScreeningCase outcome = screenWith(new Bank(FakeScenario.CLEAR), "500");

        assertThat(outcome.policyClauseIds()).containsExactlyInAnyOrder("POL-01", "POL-03");
        assertThat(outcome.promptReference()).isEqualTo("transfer-screening@1.0.0");
        assertThat(outcome.answeredBy()).isEqualTo("fake");
    }

    @Test
    void use4_whenTheBudgetIsSpentTheTransferIsHeldWithoutCallingAnyProvider() {
        Bank bank = new Bank(FakeScenario.CLEAR);
        bank.spendTheBudgetUpTo("20");

        ScreeningCase outcome = screenWith(bank, "500");

        assertThat(outcome.decision()).isEqualTo(ScreeningDecision.HELD);
        assertThat(outcome.reason()).contains("budget");
        assertThat(bank.usage.all()).hasSize(1);
    }

    @Test
    void use3_fromEightyPercentOfTheBudgetTheCallIsDowngradedToFast() {
        Bank bank = new Bank(FakeScenario.CLEAR);
        bank.spendTheBudgetUpTo("16");

        screenWith(bank, "5000");

        assertThat(bank.usage.all().getLast().tier()).isEqualTo(TaskTier.FAST);
    }

    private static ScreeningCase screenWith(Bank bank, String amount) {
        return bank.screening.screen(
                new ScreeningRequest("t-1", pen(amount), "Rosa Quispe", "Ferreteria El Tornillo SAC", 0));
    }
}
