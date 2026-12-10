package com.freelancecommandcenter.proposal.application.port.out;

import com.freelancecommandcenter.proposal.domain.ProposalDraft;
import com.freelancecommandcenter.shared.id.JobId;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.util.Optional;
import java.util.UUID;

public interface ProposalDraftRepository {

    Optional<ProposalDraft> find(WorkspaceId workspace, JobId job);

    Optional<ProposalDraft> findById(UUID id);

    void save(ProposalDraft draft);
}
