package com.codigosintetico.llmport.account.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codigosintetico.llmport.shared.domain.Money;
import org.junit.jupiter.api.Test;

/** ACC-*: the balance rules. A debit never goes below zero and never mutates the account it came from. */
class AccountTest {

    private final Account rosa = Account.open("PE-001", "Rosa Medina", "rosa", Money.of("100.00", "PEN"));

    @Test
    void acc1_aDebitReducesTheBalance() {
        assertThat(rosa.debit(Money.of("30.00", "PEN")).balance()).isEqualTo(Money.of("70.00", "PEN"));
    }

    @Test
    void acc2_debitingTheExactBalanceLeavesZero() {
        assertThat(rosa.debit(Money.of("100.00", "PEN")).balance().exceedsZero()).isFalse();
    }

    @Test
    void acc3_debitingMoreThanTheBalanceIsRefusedAndNamesTheAccount() {
        assertThatThrownBy(() -> rosa.debit(Money.of("100.01", "PEN")))
                .isInstanceOf(InsufficientFunds.class)
                .hasMessageContaining("PE-001");
    }

    @Test
    void acc4_aRefusedDebitLeavesTheOriginalAccountUntouched() {
        try {
            rosa.debit(Money.of("500.00", "PEN"));
        } catch (InsufficientFunds expected) {
            // the original is an immutable record: nothing to roll back
        }
        assertThat(rosa.balance()).isEqualTo(Money.of("100.00", "PEN"));
    }

    @Test
    void acc5_aCreditIncreasesTheBalance() {
        assertThat(rosa.credit(Money.of("25.50", "PEN")).balance()).isEqualTo(Money.of("125.50", "PEN"));
    }

    @Test
    void acc6_aDebitInAnotherCurrencyIsRefused() {
        assertThatThrownBy(() -> rosa.debit(Money.of("1", "USD")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("currency mismatch");
    }

    @Test
    void acc7_onlyTheOwnerOwnsTheAccount() {
        assertThat(rosa.isOwnedBy("rosa")).isTrue();
        assertThat(rosa.isOwnedBy("luis")).isFalse();
    }
}
