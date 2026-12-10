package com.freelancecommandcenter.proposal.adapter.out.persistence;

import com.freelancecommandcenter.proposal.application.port.out.ProposalDraftRepository;
import com.freelancecommandcenter.proposal.domain.ProposalDraft;
import com.freelancecommandcenter.shared.id.JobId;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Stores drafts. Updates load the entity first so optimistic locking stays effective. */
@Component
class ProposalDraftPersistenceAdapter implements ProposalDraftRepository {

    private final ProposalDraftJpaRepository drafts;

    ProposalDraftPersistenceAdapter(ProposalDraftJpaRepository drafts) {
        this.drafts = drafts;
    }

    @Override
    public Optional<ProposalDraft> find(WorkspaceId workspace, JobId job) {
        return drafts.findByWorkspaceIdAndJobId(workspace.value(), job.value()).map(ProposalDraftEntity::toDomain);
    }

    @Override
    public Optional<ProposalDraft> findById(UUID id) {
        return drafts.findById(id).map(ProposalDraftEntity::toDomain);
    }

    @Override
    public void save(ProposalDraft draft) {
        ProposalDraftEntity entity = drafts.findById(draft.id()).orElseGet(() -> new ProposalDraftEntity(draft.id()));
        entity.apply(draft);
        drafts.save(entity);
    }
}
