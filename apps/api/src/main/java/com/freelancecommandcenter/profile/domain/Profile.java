package com.freelancecommandcenter.profile.domain;

import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.error.ErrorKind;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.util.Objects;

/**
 * What a workspace's freelancer tells about themselves, in their own words. Free text, because the user already keeps
 * this on the platforms and in a CV and only copies it here; an empty text means no profile.
 */
public final class Profile {

    public static final int MAX_LENGTH = 8000;

    private final WorkspaceId workspaceId;
    private String text;

    private Profile(WorkspaceId workspaceId, String text) {
        this.workspaceId = Objects.requireNonNull(workspaceId, "workspaceId");
        change(text);
    }

    /** The profile of a workspace that has not written one. */
    public static Profile emptyFor(WorkspaceId workspaceId) {
        return new Profile(workspaceId, "");
    }

    public static Profile restore(WorkspaceId workspaceId, String text) {
        return new Profile(workspaceId, text);
    }

    /** Replaces the text; surrounding white space is dropped. */
    public void change(String newText) {
        String stripped = Objects.requireNonNull(newText, "text").strip();
        if (stripped.length() > MAX_LENGTH) {
            throw new DomainException(
                    ErrorKind.INVALID, "profile.text_too_long", "At most " + MAX_LENGTH + " characters");
        }
        this.text = stripped;
    }

    public boolean isEmpty() {
        return text.isEmpty();
    }

    public WorkspaceId workspaceId() {
        return workspaceId;
    }

    public String text() {
        return text;
    }
}
