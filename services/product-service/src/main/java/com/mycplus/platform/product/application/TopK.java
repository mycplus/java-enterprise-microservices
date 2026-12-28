package com.mycplus.platform.product.application;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Selects a bounded number of items from a larger collection.
 */
public final class TopK {

    private TopK() {
    }

    /**
     * Returns the best {@code limit} items in ranking order.
     *
     * <p>The ranking comparator puts the best item first. Ties keep the order in which items
     * appear in the input, so a list gives a stable result. The input is not changed. A limit of
     * zero returns an empty list; a limit at or above the input size returns all items.
     *
     * @param items items to choose from; must not be null or contain null
     * @param ranking best-first order; must not be null
     * @param limit maximum number of items to return; must not be negative
     * @param <T> item type
     * @return unmodifiable list of at most {@code limit} items in ranking order
     */
    public static <T> List<T> best(
            Collection<? extends T> items, Comparator<? super T> ranking, int limit) {
        if (items == null) {
            throw new IllegalArgumentException("items must not be null");
        }
        if (ranking == null) {
            throw new IllegalArgumentException("ranking must not be null");
        }
        if (limit < 0) {
            throw new IllegalArgumentException("limit must not be negative");
        }

        Comparator<Ranked<T>> bestFirst = (left, right) -> {
            int compared = ranking.compare(left.value(), right.value());
            return compared != 0 ? compared : Integer.compare(left.position(), right.position());
        };
        PriorityQueue<Ranked<T>> heap = new PriorityQueue<>(bestFirst.reversed());
        int position = 0;
        for (T item : items) {
            if (item == null) {
                throw new IllegalArgumentException("items must not contain null");
            }
            if (limit == 0) {
                continue;
            }
            Ranked<T> candidate = new Ranked<>(item, position);
            if (heap.size() < limit) {
                heap.offer(candidate);
            } else if (bestFirst.compare(candidate, heap.peek()) < 0) {
                heap.poll();
                heap.offer(candidate);
            }
            position++;
        }
        if (limit == 0) {
            return List.of();
        }
        List<Ranked<T>> selected = new ArrayList<>(heap);
        selected.sort(bestFirst);
        return selected.stream().map(Ranked::value).toList();
    }

    private record Ranked<T>(T value, int position) {
    }
}
