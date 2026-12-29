package com.mycplus.platform.product.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PagingPropertiesTest {

    @Test
    void acceptsAValidConfiguration() {
        PagingProperties properties = new PagingProperties(0, 20, 100);

        assertThat(properties.defaultPage()).isZero();
        assertThat(properties.defaultSize()).isEqualTo(20);
        assertThat(properties.maxSize()).isEqualTo(100);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidConfigurations")
    void rejectsAContradictoryConfiguration(
            String name, int defaultPage, int defaultSize, int maxSize, String message) {
        assertThatThrownBy(() -> new PagingProperties(defaultPage, defaultSize, maxSize))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(message);
    }

    static Stream<Arguments> invalidConfigurations() {
        return Stream.of(
                Arguments.of("negative default page", -1, 20, 100, "default-page"),
                Arguments.of("zero maximum", 0, 20, 0, "max-size"),
                Arguments.of("zero default size", 0, 0, 100, "default-size"),
                Arguments.of("default larger than maximum", 0, 101, 100, "default-size"));
    }
}
