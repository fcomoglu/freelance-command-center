package com.freelancecommandcenter.proposal.adapter.in.web;

import com.freelancecommandcenter.proposal.application.ProposalDraftUseCase;
import com.freelancecommandcenter.proposal.domain.ProposalDraft;
import com.freelancecommandcenter.proposal.domain.SuggestedBid;
import com.freelancecommandcenter.shared.id.JobId;
import com.freelancecommandcenter.shared.security.AuthenticatedUser;
import com.freelancecommandcenter.shared.web.MoneyDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Proposal drafts")
@RestController
class ProposalDraftController {

    private final ProposalDraftUseCase drafts;

    ProposalDraftController(ProposalDraftUseCase drafts) {
        this.drafts = drafts;
    }

    @Operation(
            summary = "Whether proposal drafts can be requested",
            description = "False when the server has no language model configured; clients then hide the feature.",
            security = @SecurityRequirement(name = "bearer"))
    @GetMapping("/api/v1/proposal-drafts/availability")
    AvailabilityResponse availability(AuthenticatedUser caller) {
        return new AvailabilityResponse(drafts.available());
    }

    @Operation(
            summary = "Request a proposal draft for a job",
            description = "Starts writing a new revision of the job's draft and returns at once with status `pending`. "
                    + "Poll the draft until its status is `ready` or `failed`; writing takes up to a few minutes. "
                    + "Nothing is sent to the platform.",
            security = @SecurityRequirement(name = "bearer"))
    @PostMapping("/api/v1/jobs/{jobId}/proposal-draft")
    @ResponseStatus(HttpStatus.ACCEPTED)
    ProposalDraftResponse request(
            AuthenticatedUser caller, @PathVariable UUID jobId, @Valid @RequestBody ProposalDraftRequest request) {
        return toResponse(
                drafts.request(caller.workspaceId(), new JobId(jobId), request.fullDescription(), request.note()));
    }

    @Operation(summary = "The proposal draft of a job", security = @SecurityRequirement(name = "bearer"))
    @GetMapping("/api/v1/jobs/{jobId}/proposal-draft")
    ProposalDraftResponse get(AuthenticatedUser caller, @PathVariable UUID jobId) {
        return toResponse(drafts.get(caller.workspaceId(), new JobId(jobId)));
    }

    @Operation(
            summary = "Replace the text of a proposal draft with the user's edit",
            security = @SecurityRequirement(name = "bearer"))
    @PutMapping("/api/v1/jobs/{jobId}/proposal-draft/text")
    ProposalDraftResponse edit(
            AuthenticatedUser caller, @PathVariable UUID jobId, @Valid @RequestBody DraftTextRequest request) {
        return toResponse(drafts.edit(caller.workspaceId(), new JobId(jobId), request.text()));
    }

    private static ProposalDraftResponse toResponse(ProposalDraft draft) {
        return new ProposalDraftResponse(
                draft.status().name().toLowerCase(Locale.ROOT),
                draft.text(),
                draft.suggestedBid().map(ProposalDraftController::toResponse).orElse(null),
                draft.language().orElse(null),
                draft.failure().orElse(null),
                draft.fullDescription(),
                draft.note(),
                draft.updatedAt());
    }

    private static BidResponse toResponse(SuggestedBid bid) {
        return new BidResponse(bid.type().name().toLowerCase(Locale.ROOT), MoneyDto.from(bid.amount()));
    }

    @Schema(
            name = "ProposalDraftAvailability",
            requiredProperties = {"available"})
    record AvailabilityResponse(boolean available) {}

    @Schema(
            name = "ProposalDraftRequest",
            requiredProperties = {"fullDescription", "note"})
    record ProposalDraftRequest(
            @Schema(description = "The listing's full text pasted from the platform; empty to use the e-mail's text")
            @NotNull
            @Size(max = ProposalDraft.MAX_FULL_DESCRIPTION_LENGTH)
            String fullDescription,

            @Schema(description = "What the draft should stress; may be empty")
            @NotNull
            @Size(max = ProposalDraft.MAX_NOTE_LENGTH)
            String note) {}

    @Schema(
            name = "ProposalDraftTextRequest",
            requiredProperties = {"text"})
    record DraftTextRequest(
            @NotNull @Size(max = ProposalDraft.MAX_TEXT_LENGTH)
            String text) {}

    @Schema(
            name = "ProposalDraft",
            requiredProperties = {"status", "text", "fullDescription", "note", "updatedAt"})
    record ProposalDraftResponse(
            @Schema(
                    allowableValues = {"pending", "ready", "failed"},
                    description = "`pending` while a revision is being written; the previous text stays meanwhile")
            String status,

            @Schema(description = "Empty until the first revision is written")
            String text,

            BidResponse suggestedBid,

            @Schema(description = "ISO 639-1 code of the text's language")
            String language,

            @Schema(description = "Error code of a failed revision, translated like API errors")
            String failure,

            String fullDescription,
            String note,
            Instant updatedAt) {}

    @Schema(
            name = "SuggestedBid",
            requiredProperties = {"type", "amount"})
    record BidResponse(
            @Schema(allowableValues = {"fixed", "hourly"}) String type, MoneyDto amount) {}
}
