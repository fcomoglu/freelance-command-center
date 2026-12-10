package com.freelancecommandcenter.proposal.application;

import com.freelancecommandcenter.ai.api.LanguageModel;
import com.freelancecommandcenter.job.api.JobLookup;
import com.freelancecommandcenter.proposal.application.port.out.ProposalDraftRepository;
import com.freelancecommandcenter.proposal.domain.ProposalDraft;
import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.error.ErrorKind;
import com.freelancecommandcenter.shared.id.JobId;
import com.freelancecommandcenter.shared.id.Uuids;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.time.Clock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Requests, reads and edits the proposal draft of a job; the draft itself is written by {@link ProposalDraftWriter}. */
@Service
public class ProposalDraftUseCase {

    private final ProposalDraftRepository drafts;
    private final JobLookup jobs;
    private final LanguageModel model;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    ProposalDraftUseCase(
            ProposalDraftRepository drafts,
            JobLookup jobs,
            LanguageModel model,
            ApplicationEventPublisher events,
            Clock clock) {
        this.drafts = drafts;
        this.jobs = jobs;
        this.model = model;
        this.events = events;
        this.clock = clock;
    }

    /** Whether drafts can be requested at all: false when no language model is configured. */
    public boolean available() {
        return model.available();
    }

    @Transactional
    public ProposalDraft request(WorkspaceId workspace, JobId job, String fullDescription, String note) {
        jobs.get(workspace, job);
        if (!model.available()) {
            throw new DomainException(ErrorKind.UNAVAILABLE, "ai.unavailable", "No language model is configured");
        }
        ProposalDraft draft = drafts.find(workspace, job)
                .map(existing -> {
                    existing.requestAgain(fullDescription, note, clock.instant());
                    return existing;
                })
                .orElseGet(() ->
                        ProposalDraft.request(Uuids.v7(), workspace, job, fullDescription, note, clock.instant()));
        drafts.save(draft);
        events.publishEvent(new ProposalDraftRequested(draft.id(), draft.revision()));
        return draft;
    }

    @Transactional(readOnly = true)
    public ProposalDraft get(WorkspaceId workspace, JobId job) {
        jobs.get(workspace, job);
        return drafts.find(workspace, job)
                .orElseThrow(() -> new DomainException(
                        ErrorKind.NOT_FOUND, "proposal.draft_not_found", "The job has no proposal draft"));
    }

    @Transactional
    public ProposalDraft edit(WorkspaceId workspace, JobId job, String text) {
        ProposalDraft draft = get(workspace, job);
        draft.edit(text, clock.instant());
        drafts.save(draft);
        return draft;
    }
}
