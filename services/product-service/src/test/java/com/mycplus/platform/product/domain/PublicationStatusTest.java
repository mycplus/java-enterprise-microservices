package com.mycplus.platform.product.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PublicationStatusTest {

    @Test
    void draftCanBePublishedOrArchived() {
        assertThat(PublicationStatus.DRAFT.canTransitionTo(PublicationStatus.ACTIVE)).isTrue();
        assertThat(PublicationStatus.DRAFT.canTransitionTo(PublicationStatus.ARCHIVED)).isTrue();
        assertThat(PublicationStatus.DRAFT.canTransitionTo(PublicationStatus.DRAFT)).isFalse();
    }

    @Test
    void activeCanBeUnpublishedOrArchived() {
        assertThat(PublicationStatus.ACTIVE.canTransitionTo(PublicationStatus.DRAFT)).isTrue();
        assertThat(PublicationStatus.ACTIVE.canTransitionTo(PublicationStatus.ARCHIVED)).isTrue();
        assertThat(PublicationStatus.ACTIVE.canTransitionTo(PublicationStatus.ACTIVE)).isFalse();
    }

    @Test
    void archivedIsTerminal() {
        assertThat(PublicationStatus.ARCHIVED.canTransitionTo(PublicationStatus.DRAFT)).isFalse();
        assertThat(PublicationStatus.ARCHIVED.canTransitionTo(PublicationStatus.ACTIVE)).isFalse();
        assertThat(PublicationStatus.ARCHIVED.canTransitionTo(PublicationStatus.ARCHIVED)).isFalse();
    }

    @Test
    void rejectsANullTarget() {
        assertThatThrownBy(() -> PublicationStatus.DRAFT.canTransitionTo(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("target status");
    }
}
