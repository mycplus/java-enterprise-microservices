package com.mycplus.platform.product.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;

/**
 * An exact USD amount with two decimal places.
 *
 * <p>The scale is normalized with {@link RoundingMode#UNNECESSARY}. Trailing zeros are
 * accepted, but a value with a non-zero digit beyond the second decimal place is rejected
 * instead of rounded.
 */
public record Money(BigDecimal amount, Currency currency) {

    public static final Currency USD = Currency.getInstance("USD");
    private static final int SCALE = 2;
    private static final int MAX_INTEGER_DIGITS = 17;

    public Money {
        if (amount == null) {
            throw new IllegalArgumentException("amount must not be null");
        }
        if (currency == null) {
            throw new IllegalArgumentException("currency must not be null");
        }
        if (!USD.equals(currency)) {
            throw new IllegalArgumentException("Only USD is supported");
        }
        // Runs before setScale, which would write out every zero of a value such as 1e200000000.
        if ((long) amount.precision() - amount.scale() > MAX_INTEGER_DIGITS) {
            throw new IllegalArgumentException("amount must fit DECIMAL(19,2)");
        }
        try {
            amount = amount.setScale(SCALE, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("amount must not have more than two decimal places", ex);
        }
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("amount must not be negative");
        }
    }

    public static Money usd(String value) {
        if (value == null) {
            throw new IllegalArgumentException("amount must not be null");
        }
        try {
            return new Money(new BigDecimal(value), USD);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("amount must be a decimal number", ex);
        }
    }

    public static Money usd(BigDecimal amount) {
        return new Money(amount, USD);
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    @Override
    public String toString() {
        return amount.toPlainString() + " " + currency.getCurrencyCode();
    }
}
