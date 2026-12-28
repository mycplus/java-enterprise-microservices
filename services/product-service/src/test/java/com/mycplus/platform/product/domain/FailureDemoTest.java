package com.mycplus.platform.product.domain;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Shows the problem the domain model solves. The naive record accepts data that the real
 * value objects reject. This test passes because it asserts the failure, not the fix.
 */
@Tag("failure-demo")
class FailureDemoTest {

    record NaiveProduct(double price, String sku) {
    }

    @Test
    void naivePriceAndSkuAcceptBadData() {
        NaiveProduct negativePrice = new NaiveProduct(-19.99, "desk 01");
        NaiveProduct threeDecimalPrice = new NaiveProduct(19.995, "DESK-001");
        NaiveProduct blankSku = new NaiveProduct(10.00, " ");

        assertThat(negativePrice.price()).isNegative();
        assertThat(negativePrice.sku()).isEqualTo("desk 01");
        assertThat(threeDecimalPrice.price()).isEqualTo(19.995);
        assertThat(blankSku.sku()).isBlank();
    }

    @Test
    void binaryDoubleArithmeticLosesExactness() {
        double total = 0.1 + 0.2;

        assertThat(total).isNotEqualTo(0.3);
    }
}
