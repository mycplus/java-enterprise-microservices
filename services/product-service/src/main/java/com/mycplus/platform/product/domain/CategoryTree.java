package com.mycplus.platform.product.domain;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A validated forest of product categories.
 *
 * <p>Roots and siblings are ordered by name, ignoring case, then by id. Construction rejects a
 * category id that appears twice, a parent that is missing from the input, and any parent chain
 * that forms a cycle. Once the tree is built, breadth-first and depth-first traversal can visit
 * each category once without carrying a visited set.
 */
public final class CategoryTree {

    private static final Comparator<Category> CATEGORY_ORDER =
            Comparator.comparing((Category category) -> category.name(), String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Category::id);

    private final Map<UUID, Category> byId;
    private final List<Category> roots;
    private final Map<UUID, List<Category>> childrenByParent;

    public CategoryTree(Collection<Category> categories) {
        if (categories == null) {
            throw new IllegalArgumentException("categories must not be null");
        }

        Map<UUID, Category> found = new HashMap<>();
        for (Category category : categories) {
            if (category == null) {
                throw new IllegalArgumentException("category must not be null");
            }
            if (found.putIfAbsent(category.id(), category) != null) {
                throw new IllegalArgumentException("duplicate category id: " + category.id());
            }
        }

        for (Category category : found.values()) {
            UUID parentId = category.parentId();
            if (parentId != null && !found.containsKey(parentId)) {
                throw new IllegalArgumentException(
                        "category " + category.name() + " has missing parent " + parentId);
            }
        }

        rejectCycles(found);

        Map<UUID, List<Category>> children = new HashMap<>();
        for (Category category : found.values()) {
            if (category.parentId() != null) {
                children.computeIfAbsent(category.parentId(), key -> new ArrayList<>()).add(category);
            }
        }
        children.replaceAll((parentId, list) -> List.copyOf(sorted(list)));

        this.byId = Map.copyOf(found);
        this.roots = sorted(found.values().stream()
                .filter(category -> category.parentId() == null)
                .toList());
        this.childrenByParent = Map.copyOf(children);
    }

    private static void rejectCycles(Map<UUID, Category> byId) {
        Set<UUID> complete = new HashSet<>();
        for (Category start : byId.values()) {
            if (complete.contains(start.id())) {
                continue;
            }
            Set<UUID> onPath = new HashSet<>();
            List<UUID> path = new ArrayList<>();
            Category current = start;
            while (current != null && !complete.contains(current.id())) {
                if (!onPath.add(current.id())) {
                    throw new IllegalArgumentException(
                            "category tree contains a cycle at "
                                    + current.name() + " (" + current.id() + ")");
                }
                path.add(current.id());
                current = current.parentId() == null ? null : byId.get(current.parentId());
            }
            complete.addAll(path);
        }
    }

    private static List<Category> sorted(Collection<Category> categories) {
        List<Category> result = new ArrayList<>(categories);
        result.sort(CATEGORY_ORDER);
        return List.copyOf(result);
    }

    public Optional<Category> findById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("category id must not be null");
        }
        return Optional.ofNullable(byId.get(id));
    }

    public List<Category> roots() {
        return roots;
    }

    public List<Category> childrenOf(UUID parentId) {
        if (parentId == null) {
            throw new IllegalArgumentException("parent id must not be null");
        }
        return childrenByParent.getOrDefault(parentId, List.of());
    }

    /**
     * Returns the category and every category below it.
     */
    public Set<UUID> subtreeIds(UUID categoryId) {
        if (categoryId == null) {
            throw new IllegalArgumentException("category id must not be null");
        }
        if (!byId.containsKey(categoryId)) {
            return Set.of();
        }
        Set<UUID> ids = new HashSet<>();
        ArrayDeque<Category> pending = new ArrayDeque<>();
        pending.add(byId.get(categoryId));
        while (!pending.isEmpty()) {
            Category current = pending.removeFirst();
            if (ids.add(current.id())) {
                pending.addAll(childrenOf(current.id()));
            }
        }
        return Set.copyOf(ids);
    }

    /**
     * Visits roots first, then each level from left to right.
     */
    public List<Category> breadthFirst() {
        List<Category> order = new ArrayList<>();
        ArrayDeque<Category> queue = new ArrayDeque<>(roots);
        while (!queue.isEmpty()) {
            Category current = queue.removeFirst();
            order.add(current);
            queue.addAll(childrenOf(current.id()));
        }
        return List.copyOf(order);
    }

    /**
     * Visits a parent before its children, following each branch to the end first.
     */
    public List<Category> depthFirst() {
        List<Category> order = new ArrayList<>();
        ArrayDeque<Category> stack = new ArrayDeque<>();
        for (int index = roots.size() - 1; index >= 0; index--) {
            stack.push(roots.get(index));
        }
        while (!stack.isEmpty()) {
            Category current = stack.pop();
            order.add(current);
            List<Category> children = childrenOf(current.id());
            for (int index = children.size() - 1; index >= 0; index--) {
                stack.push(children.get(index));
            }
        }
        return List.copyOf(order);
    }
}
