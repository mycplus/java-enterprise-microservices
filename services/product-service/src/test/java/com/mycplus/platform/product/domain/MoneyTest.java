package com.mycplus.platform.product.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Currency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class MoneyTest {

    @Test
    void normalizesTrailingZerosToTwoDecimalPlaces() {
        Money money = Money.usd("19.900");

        assertThat(money.amount()).isEqualTo(new BigDecimal("19.90"));
        assertThat(money.amount().scale()).isEqualTo(2);
    }

    @Test
    void acceptsZeroButNotANegativeAmount() {
        Money zero = Money.usd("0.00");

        assertThat(zero.isPositive()).isFalse();
        assertThat(Money.usd("0.01").isPositive()).isTrue();
        assertThatThrownBy(() -> Money.usd("-0.01"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("negative");
    }

    @Test
    void rejectsDigitsBeyondTwoDecimalPlacesInsteadOfRounding() {
        assertThatThrownBy(() -> Money.usd("19.995"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("two decimal places");
        assertThatThrownBy(() -> Money.usd("19.999"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("two decimal places");
        assertThatThrownBy(() -> Money.usd("0.001"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("two decimal places");
    }

    @Test
    void enforcesTheDecimal19And2Bound() {
        Money maximum = Money.usd("99999999999999999.99");

        assertThat(maximum.amount()).isEqualTo(new BigDecimal("99999999999999999.99"));
        assertThat(maximum.amount().precision()).isEqualTo(19);
        assertThatThrownBy(() -> Money.usd("100000000000000000.00"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("DECIMAL(19,2)");
    }

    @Test
    void rejectsAHugeExponentWithoutExpandingIt() {
        assertTimeoutPreemptively(Duration.ofSeconds(2), () ->
                assertThatThrownBy(() -> Money.usd("1e200000000"))
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("DECIMAL(19,2)"));
        assertThat(Money.usd("1e2")).isEqualTo(Money.usd("100.00"));
    }

    @Test
    void acceptsOnlyTheUsdCurrency() {
        assertThat(Money.usd("1.00").currency()).isEqualTo(Money.USD);
        assertThatThrownBy(() -> new Money(new BigDecimal("1.00"), Currency.getInstance("EUR")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Only USD");
    }

    @Test
    void rejectsNullAndMalformedAmounts() {
        assertThatThrownBy(() -> Money.usd((String) null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("amount");
        assertThatThrownBy(() -> Money.usd("19.9x"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("decimal number");
        assertThatThrownBy(() -> new Money(null, Money.USD))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("amount");
        assertThatThrownBy(() -> new Money(BigDecimal.ONE, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("currency");
    }

    @Test
    void equalityUsesTheNormalizedAmountAndCurrency() {
        Money ten = Money.usd("10.0");
        Money tenWithScale = Money.usd("10.00");

        assertThat(ten).isEqualTo(tenWithScale);
        assertThat(ten.hashCode()).isEqualTo(tenWithScale.hashCode());
        assertThat(ten).isNotEqualTo(Money.usd("10.01"));
        assertThat(ten).hasToString("10.00 USD");
    }
}
