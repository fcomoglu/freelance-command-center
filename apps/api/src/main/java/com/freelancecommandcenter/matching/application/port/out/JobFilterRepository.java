package com.freelancecommandcenter.matching.application.port.out;

import com.freelancecommandcenter.matching.domain.JobFilter;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.util.Optional;

public interface JobFilterRepository {

    Optional<JobFilter> find(WorkspaceId workspaceId);

    void save(JobFilter filter);
}
