package com.freelancecommandcenter.proposal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.id.JobId;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import com.freelancecommandcenter.shared.money.Money;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProposalDraftTest {

    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");
    private static final SuggestedBid BID = new SuggestedBid(SuggestedBid.Type.FIXED, Money.of("600", "USD"));

    private final ProposalDraft draft =
            ProposalDraft.request(UUID.randomUUID(), WorkspaceId.newId(), JobId.newId(), " pasted ", " note ", NOW);

    @Test
    void aRequestStartsTheFirstRevision() {
        assertThat(draft.status()).isEqualTo(ProposalDraft.Status.PENDING);
        assertThat(draft.revision()).isEqualTo(1);
        assertThat(draft.fullDescription()).isEqualTo("pasted");
        assertThat(draft.note()).isEqualTo("note");
        assertThat(draft.text()).isEmpty();
    }

    @Test
    void theAnswerOfTheCurrentRevisionMakesTheDraftReady() {
        assertThat(draft.complete(1, "Hello", BID, "en", NOW)).isTrue();

        assertThat(draft.status()).isEqualTo(ProposalDraft.Status.READY);
        assertThat(draft.text()).isEqualTo("Hello");
        assertThat(draft.suggestedBid()).contains(BID);
        assertThat(draft.language()).contains("en");
    }

    @Test
    void anAnswerToAnOlderRevisionIsIgnored() {
        draft.requestAgain("", "shorter", NOW);

        assertThat(draft.complete(1, "Old answer", BID, "en", NOW)).isFalse();
        assertThat(draft.fail(1, "ai.failed", NOW)).isFalse();
        assertThat(draft.status()).isEqualTo(ProposalDraft.Status.PENDING);
        assertThat(draft.complete(2, "New answer", BID, "en", NOW)).isTrue();
        assertThat(draft.text()).isEqualTo("New answer");
    }

    @Test
    void aFailureIsKeptUntilTheNextRequest() {
        draft.fail(1, "ai.declined", NOW);
        assertThat(draft.status()).isEqualTo(ProposalDraft.Status.FAILED);
        assertThat(draft.failure()).contains("ai.declined");

        draft.requestAgain("", "", NOW);
        assertThat(draft.failure()).isEmpty();
        assertThat(draft.status()).isEqualTo(ProposalDraft.Status.PENDING);
    }

    @Test
    void theTextCanBeEditedOnlyWhileNoRevisionIsBeingWritten() {
        assertThatThrownBy(() -> draft.edit("Mine", NOW))
                .isInstanceOf(DomainException.class)
                .extracting("code")
                .isEqualTo("proposal.draft_pending");

        draft.complete(1, "Hello", BID, "en", NOW);
        draft.edit(" Mine ", NOW);
        assertThat(draft.text()).isEqualTo("Mine");
    }

    @Test
    void inputsHaveLimits() {
        assertThatThrownBy(() -> draft.requestAgain("x".repeat(ProposalDraft.MAX_FULL_DESCRIPTION_LENGTH + 1), "", NOW))
                .extracting("code")
                .isEqualTo("proposal.full_description_too_long");
        assertThatThrownBy(() -> draft.requestAgain("", "x".repeat(ProposalDraft.MAX_NOTE_LENGTH + 1), NOW))
                .extracting("code")
                .isEqualTo("proposal.note_too_long");
    }
}
