package com.freelancecommandcenter.proposal.adapter.out.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ProposalDraftJpaRepository extends JpaRepository<ProposalDraftEntity, UUID> {

    Optional<ProposalDraftEntity> findByWorkspaceIdAndJobId(UUID workspaceId, UUID jobId);
}
