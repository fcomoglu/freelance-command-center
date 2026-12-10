package com.freelancecommandcenter.profile.api;

import com.freelancecommandcenter.shared.id.WorkspaceId;

/** Reads a workspace's profile for other modules. */
public interface ProfileLookup {

    /** The profile text; empty when the user has not written one. */
    String textOf(WorkspaceId workspace);
}
