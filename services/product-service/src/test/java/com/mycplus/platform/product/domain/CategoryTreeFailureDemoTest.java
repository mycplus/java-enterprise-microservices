package com.mycplus.platform.product.domain;

import com.mycplus.platform.product.CatalogFixtures;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Shows why a parent chain that contains a cycle cannot be walked without a visited set. The
 * walk is bounded so the test finishes; the fixed tree rejects the cycle instead of looping.
 */
@Tag("failure-demo")
class CategoryTreeFailureDemoTest {

    @Test
    void aParentWalkInsideACycleRepeatsAndNeverReachesARoot() {
        UUID desksId = CatalogFixtures.DESKS;
        UUID standingId = CatalogFixtures.STANDING_DESKS;
        Category desks = new Category(desksId, "Desks", standingId);
        Category standing = new Category(standingId, "Standing Desks", desksId);
        Map<UUID, Category> byId = Map.of(desksId, desks, standingId, standing);

        List<UUID> visited = new ArrayList<>();
        Category current = desks;
        for (int step = 0; step < 6; step++) {
            visited.add(current.id());
            current = byId.get(current.parentId());
        }

        assertThat(current).isNotNull();
        assertThat(visited).containsExactly(
                desksId, standingId, desksId, standingId, desksId, standingId);
        assertThatThrownBy(() -> new CategoryTree(List.of(desks, standing)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cycle");
    }
}
