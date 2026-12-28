package com.mycplus.platform.product.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SkuTest {

    @Test
    void acceptsCanonicalSkusAtBothLengthBoundaries() {
        assertThat(new Sku("A01").value()).isEqualTo("A01");
        assertThat(new Sku("DESK-001").value()).isEqualTo("DESK-001");
        assertThat(new Sku("A".repeat(24)).value()).hasSize(24);
    }

    @ParameterizedTest
    @MethodSource("invalidSkus")
    void rejectsInvalidSkusWithoutRepairingThem(String value) {
        assertThatThrownBy(() -> new Sku(value))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SKU");
    }

    @Test
    void rejectsNull() {
        assertThatThrownBy(() -> new Sku(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SKU");
    }

    @Test
    void equalityUsesTheValue() {
        Sku sku = new Sku("DESK-001");

        assertThat(sku).isEqualTo(new Sku("DESK-001"));
        assertThat(sku.hashCode()).isEqualTo(new Sku("DESK-001").hashCode());
        assertThat(sku).isNotEqualTo(new Sku("DESK-002"));
        assertThat(sku).hasToString("DESK-001");
    }

    static Stream<String> invalidSkus() {
        return Stream.of(
                "",
                " ",
                "AB",
                "a01",
                "Desk-001",
                " DESK-001",
                "DESK-001 ",
                "DESK 001",
                "-DESK",
                "DESK-",
                "DESK--001",
                "DESK_001",
                "DESK.001",
                "DESK-001\n",
                "é01",
                "A".repeat(25));
    }
}
