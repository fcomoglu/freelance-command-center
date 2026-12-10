package com.freelancecommandcenter.proposal.domain;

import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.error.ErrorKind;
import com.freelancecommandcenter.shared.id.JobId;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The proposal draft of one job in a workspace. Each request starts a new revision that is written in the background;
 * an answer is taken only for the revision it was asked for, so a slow answer never replaces a newer request.
 */
public final class ProposalDraft {

    public static final int MAX_FULL_DESCRIPTION_LENGTH = 20_000;
    public static final int MAX_NOTE_LENGTH = 1_000;
    public static final int MAX_TEXT_LENGTH = 10_000;

    public enum Status {
        /** The model is writing the current revision. */
        PENDING,
        READY,
        FAILED
    }

    private final UUID id;
    private final WorkspaceId workspace;
    private final JobId job;
    private Status status;
    private int revision;
    private String fullDescription;
    private String note;
    private String text;
    private Optional<SuggestedBid> suggestedBid;
    private Optional<String> language;
    private Optional<String> failure;
    private Instant updatedAt;

    private ProposalDraft(
            UUID id,
            WorkspaceId workspace,
            JobId job,
            Status status,
            int revision,
            String fullDescription,
            String note,
            String text,
            Optional<SuggestedBid> suggestedBid,
            Optional<String> language,
            Optional<String> failure,
            Instant updatedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.workspace = Objects.requireNonNull(workspace, "workspace");
        this.job = Objects.requireNonNull(job, "job");
        this.status = Objects.requireNonNull(status, "status");
        this.revision = revision;
        this.fullDescription = Objects.requireNonNull(fullDescription, "fullDescription");
        this.note = Objects.requireNonNull(note, "note");
        this.text = Objects.requireNonNull(text, "text");
        this.suggestedBid = Objects.requireNonNull(suggestedBid, "suggestedBid");
        this.language = Objects.requireNonNull(language, "language");
        this.failure = Objects.requireNonNull(failure, "failure");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
    }

    /** The first request for a job's draft. */
    public static ProposalDraft request(
            UUID id, WorkspaceId workspace, JobId job, String fullDescription, String note, Instant now) {
        ProposalDraft draft = new ProposalDraft(
                id,
                workspace,
                job,
                Status.PENDING,
                0,
                "",
                "",
                "",
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                now);
        draft.requestAgain(fullDescription, note, now);
        return draft;
    }

    public static ProposalDraft restore(
            UUID id,
            WorkspaceId workspace,
            JobId job,
            Status status,
            int revision,
            String fullDescription,
            String note,
            String text,
            Optional<SuggestedBid> suggestedBid,
            Optional<String> language,
            Optional<String> failure,
            Instant updatedAt) {
        return new ProposalDraft(
                id,
                workspace,
                job,
                status,
                revision,
                fullDescription,
                note,
                text,
                suggestedBid,
                language,
                failure,
                updatedAt);
    }

    /**
     * Starts a new revision with the given inputs; the previous text stays visible until the new one is written.
     *
     * @param fullDescription the listing's text pasted from the platform; empty to use the text from the e-mail
     * @param note what the user wants the draft to stress
     */
    public void requestAgain(String fullDescription, String note, Instant now) {
        this.fullDescription =
                limited(fullDescription, MAX_FULL_DESCRIPTION_LENGTH, "proposal.full_description_too_long");
        this.note = limited(note, MAX_NOTE_LENGTH, "proposal.note_too_long");
        this.status = Status.PENDING;
        this.failure = Optional.empty();
        this.revision++;
        this.updatedAt = now;
    }

    /** Takes the model's answer if it belongs to the current revision; returns whether it was taken. */
    public boolean complete(int answeredRevision, String newText, SuggestedBid bid, String newLanguage, Instant now) {
        if (!awaits(answeredRevision)) {
            return false;
        }
        this.text = limited(newText, MAX_TEXT_LENGTH, "proposal.text_too_long");
        this.suggestedBid = Optional.of(bid);
        this.language = Optional.of(newLanguage);
        this.status = Status.READY;
        this.updatedAt = now;
        return true;
    }

    /** Records why the current revision could not be written, as an error code clients translate. */
    public boolean fail(int answeredRevision, String errorCode, Instant now) {
        if (!awaits(answeredRevision)) {
            return false;
        }
        this.failure = Optional.of(errorCode);
        this.status = Status.FAILED;
        this.updatedAt = now;
        return true;
    }

    /** Replaces the text with the user's edit; not while a new revision is being written. */
    public void edit(String newText, Instant now) {
        if (status == Status.PENDING) {
            throw new DomainException(
                    ErrorKind.CONFLICT, "proposal.draft_pending", "The draft is being written; edit it afterwards");
        }
        this.text = limited(newText, MAX_TEXT_LENGTH, "proposal.text_too_long");
        this.updatedAt = now;
    }

    public boolean awaits(int answeredRevision) {
        return status == Status.PENDING && revision == answeredRevision;
    }

    private static String limited(String value, int max, String code) {
        String stripped = Objects.requireNonNull(value, "value").strip();
        if (stripped.length() > max) {
            throw new DomainException(ErrorKind.INVALID, code, "At most " + max + " characters");
        }
        return stripped;
    }

    public UUID id() {
        return id;
    }

    public WorkspaceId workspace() {
        return workspace;
    }

    public JobId job() {
        return job;
    }

    public Status status() {
        return status;
    }

    public int revision() {
        return revision;
    }

    public String fullDescription() {
        return fullDescription;
    }

    public String note() {
        return note;
    }

    /** Empty until the first revision is written. */
    public String text() {
        return text;
    }

    public Optional<SuggestedBid> suggestedBid() {
        return suggestedBid;
    }

    /** ISO 639-1 code of the text's language. */
    public Optional<String> language() {
        return language;
    }

    /** The error code of a failed revision. */
    public Optional<String> failure() {
        return failure;
    }

    public Instant updatedAt() {
        return updatedAt;
    }
}
