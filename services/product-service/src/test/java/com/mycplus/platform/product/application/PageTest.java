package com.mycplus.platform.product.application;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PageTest {

    @Test
    void reportsTotalPagesForAnExactMultiple() {
        Page<String> page = new Page<>(List.of("a", "b"), 1, 2, 4);

        assertThat(page.content()).containsExactly("a", "b");
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(2);
        assertThat(page.totalElements()).isEqualTo(4);
        assertThat(page.totalPages()).isEqualTo(2);
    }

    @Test
    void reportsAShortLastPage() {
        Page<String> last = new Page<>(List.of("e"), 2, 2, 5);

        assertThat(last.totalPages()).isEqualTo(3);
        assertThat(last.content()).containsExactly("e");
    }

    @Test
    void anEmptyResultHasZeroPages() {
        Page<String> empty = new Page<>(List.of(), 0, 20, 0);

        assertThat(empty.totalPages()).isZero();
        assertThat(empty.content()).isEmpty();
    }

    @Test
    void aPageBeyondTheEndIsEmptyWithTheRequestedPageNumber() {
        Page<String> beyond = new Page<>(List.of(), 3, 2, 5);

        assertThat(beyond.page()).isEqualTo(3);
        assertThat(beyond.content()).isEmpty();
        assertThat(beyond.totalElements()).isEqualTo(5);
        assertThat(beyond.totalPages()).isEqualTo(3);
    }

    @Test
    void rejectsMoreContentThanThePageHolds() {
        assertThatThrownBy(() -> new Page<>(List.of("a", "b", "c"), 0, 2, 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("content");
    }

    @Test
    void acceptsAPageThatLostAnItemAfterTheCount() {
        Page<String> page = new Page<>(List.of("a"), 0, 2, 5);

        assertThat(page.content()).containsExactly("a");
        assertThat(page.totalPages()).isEqualTo(3);
    }

    @Test
    void rejectsInvalidBounds() {
        assertThatThrownBy(() -> new Page<>(List.of(), -1, 20, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("page");
        assertThatThrownBy(() -> new Page<>(List.of(), 0, 0, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("size");
        assertThatThrownBy(() -> new Page<>(List.of(), 0, 20, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("totalElements");
        assertThatThrownBy(() -> new Page<>(null, 0, 20, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("content");
    }

    @Test
    void keepsASnapshotOfTheContent() {
        List<String> source = new ArrayList<>(List.of("a", "b"));
        Page<String> page = new Page<>(source, 0, 2, 2);
        source.add("c");

        assertThat(page.content()).containsExactly("a", "b");
        assertThatThrownBy(() -> page.content().add("d"))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
