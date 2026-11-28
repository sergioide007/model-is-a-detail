package com.codigosintetico.llmport.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** MNY-*: the money value object is where "no negative amounts" and "no mixed currencies" live. */
class MoneyTest {

    @Test
    void mny1_aNegativeAmountCannotExist() {
        assertThatThrownBy(() -> Money.of("-0.01", "PEN"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("negative");
    }

    @Test
    void mny2_zeroIsAllowedButDoesNotExceedZero() {
        assertThat(Money.of("0", "PEN").exceedsZero()).isFalse();
        assertThat(Money.of("0.01", "PEN").exceedsZero()).isTrue();
    }

    @Test
    void mny3_mixingCurrenciesIsRefusedInEveryOperation() {
        Money soles = Money.of("10", "PEN");
        Money dollars = Money.of("10", "USD");

        assertThatThrownBy(() -> soles.plus(dollars)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("currency mismatch");
        assertThatThrownBy(() -> soles.minus(dollars)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> soles.isAtLeast(dollars)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void mny4_arithmeticKeepsTheCurrencyAndTheScale() {
        Money sum = Money.of("10.50", "PEN").plus(Money.of("2.25", "PEN"));
        Money difference = Money.of("10.50", "PEN").minus(Money.of("2.25", "PEN"));

        assertThat(sum).isEqualTo(new Money(new BigDecimal("12.75"), "PEN"));
        assertThat(difference).isEqualTo(new Money(new BigDecimal("8.25"), "PEN"));
    }

    @Test
    void mny5_subtractingMoreThanYouHaveWouldBeNegativeSoItIsRefused() {
        assertThatThrownBy(() -> Money.of("1", "PEN").minus(Money.of("2", "PEN"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void mny6_comparisonIncludesTheBoundary() {
        assertThat(Money.of("10.00", "PEN").isAtLeast(Money.of("10", "PEN"))).isTrue();
        assertThat(Money.of("9.99", "PEN").isLessThan(Money.of("10", "PEN"))).isTrue();
    }
}
