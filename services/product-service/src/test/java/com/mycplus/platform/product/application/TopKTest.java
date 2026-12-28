package com.mycplus.platform.product.application;

import com.mycplus.platform.product.CatalogFixtures;
import com.mycplus.platform.product.domain.Product;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TopKTest {

    @Test
    void aZeroLimitReturnsAnEmptyList() {
        assertThat(TopK.best(List.of("b", "a"), Comparator.naturalOrder(), 0)).isEmpty();
        assertThat(TopK.best(List.<String>of(), Comparator.<String>naturalOrder(), 0)).isEmpty();
    }

    @Test
    void aLimitLargerThanTheInputReturnsEveryItemInRankingOrder() {
        assertThat(TopK.best(List.of("b", "a"), Comparator.naturalOrder(), 5))
                .containsExactly("a", "b");
    }

    @Test
    void aLimitEqualToTheInputSizeReturnsEveryItem() {
        assertThat(TopK.best(List.of(3, 1, 2), Comparator.naturalOrder(), 3))
                .containsExactly(1, 2, 3);
    }

    @Test
    void selectsTheBestItemsFromProducts() {
        List<Product> products = CatalogFixtures.topKProducts(5);
        Comparator<Product> ranking = ProductSort.PRICE_DESC.comparator();

        assertThat(TopK.best(products, ranking, 2))
                .containsExactlyElementsOf(
                        products.stream().sorted(ranking).limit(2).toList());
        assertThat(TopK.best(products, ranking, 2))
                .extracting(product -> product.price().toString())
                .containsExactly("5.00 USD", "4.00 USD");
        assertThat(TopK.best(products, ranking, 1))
                .extracting(product -> product.price().toString())
                .containsExactly("5.00 USD");
    }

    @Test
    void tiesKeepTheInputOrder() {
        List<String> tied = List.of("b", "a", "d", "c");
        Comparator<String> sameLength = Comparator.comparingInt(String::length);

        assertThat(TopK.best(tied, sameLength, 2)).containsExactly("b", "a");
        assertThat(TopK.best(tied, sameLength, 4)).containsExactlyElementsOf(tied);
    }

    @Test
    void matchesTheStableFullSortForEveryLimit() {
        List<String> items = List.of("bb", "a", "ccc", "dd", "e");
        Comparator<String> byLength = Comparator.comparingInt(String::length);

        for (int limit = 0; limit <= items.size(); limit++) {
            List<String> expected = items.stream().sorted(byLength).limit(limit).toList();
            assertThat(TopK.best(items, byLength, limit)).containsExactlyElementsOf(expected);
        }
    }

    @Test
    void rejectsANegativeLimit() {
        assertThatThrownBy(() -> TopK.best(List.of("a"), Comparator.naturalOrder(), -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("limit");
    }

    @Test
    void rejectsNullArgumentsAndNullElementsEvenWhenTheLimitIsZero() {
        assertThatThrownBy(() -> TopK.best(null, Comparator.naturalOrder(), 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("items");
        assertThatThrownBy(() -> TopK.best(List.of("a"), null, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ranking");
        assertThatThrownBy(() -> TopK.best(Arrays.asList("a", null), Comparator.naturalOrder(), 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("null");
    }

    @Test
    void leavesTheInputUnchangedAndReturnsAnUnmodifiableList() {
        List<String> input = new ArrayList<>(List.of("c", "a", "b"));
        List<String> copy = List.copyOf(input);
        List<String> result = TopK.best(input, Comparator.naturalOrder(), 2);

        assertThat(input).containsExactlyElementsOf(copy);
        assertThat(result).containsExactly("a", "b");
        assertThatThrownBy(() -> result.add("d"))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
