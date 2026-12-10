package com.freelancecommandcenter.job.api;

import com.freelancecommandcenter.shared.id.JobId;
import com.freelancecommandcenter.shared.id.WorkspaceId;

/** Reads single jobs for other modules, scoped to the workspace that owns them. */
public interface JobLookup {

    /** @throws com.freelancecommandcenter.shared.error.DomainException {@code job.not_found} for another's job */
    JobDetails get(WorkspaceId viewer, JobId id);
}
