package com.freelancecommandcenter.profile.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import org.junit.jupiter.api.Test;

class ProfileTest {

    private final Profile profile = Profile.emptyFor(WorkspaceId.newId());

    @Test
    void aNewProfileIsEmpty() {
        assertThat(profile.isEmpty()).isTrue();
        assertThat(profile.text()).isEmpty();
    }

    @Test
    void theTextIsKeptWithoutSurroundingWhiteSpace() {
        profile.change("  Senior backend developer.\n\nJava, Spring Boot, PHP.\n ");

        assertThat(profile.text()).isEqualTo("Senior backend developer.\n\nJava, Spring Boot, PHP.");
        assertThat(profile.isEmpty()).isFalse();
    }

    @Test
    void blankTextEmptiesTheProfile() {
        profile.change("Backend developer");
        profile.change(" \n ");

        assertThat(profile.isEmpty()).isTrue();
    }

    @Test
    void theTextHasALimit() {
        profile.change("x".repeat(Profile.MAX_LENGTH));

        assertThatThrownBy(() -> profile.change("x".repeat(Profile.MAX_LENGTH + 1)))
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("profile.text_too_long");
    }
}
