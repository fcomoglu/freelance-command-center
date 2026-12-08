package com.freelancecommandcenter.platform.api;

import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.util.Objects;

/**
 * Published for every listing read from a forwarded e-mail, new or changed. The same listing can be published again, so
 * handlers must be idempotent.
 *
 * @param owner the workspace that forwarded the e-mail, the only one that may see the listing
 */
public record JobDiscovered(JobListing listing, WorkspaceId owner) {

    public JobDiscovered {
        Objects.requireNonNull(listing, "listing");
        Objects.requireNonNull(owner, "owner");
    }
}
