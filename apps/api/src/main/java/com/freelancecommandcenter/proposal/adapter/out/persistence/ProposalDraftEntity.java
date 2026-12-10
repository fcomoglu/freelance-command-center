package com.freelancecommandcenter.proposal.adapter.out.persistence;

import com.freelancecommandcenter.proposal.domain.ProposalDraft;
import com.freelancecommandcenter.proposal.domain.SuggestedBid;
import com.freelancecommandcenter.shared.id.JobId;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import com.freelancecommandcenter.shared.money.Money;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Currency;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Entity
@Table(schema = "proposal", name = "drafts")
class ProposalDraftEntity {

    @Id
    private UUID id;

    private UUID workspaceId;
    private UUID jobId;
    private String status;
    private int revision;
    private String fullDescription;
    private String note;
    private String text;
    private String bidType;
    private BigDecimal bidAmount;
    private String bidCurrency;
    private String language;
    private String failure;
    private Instant updatedAt;

    @Version
    private long version;

    protected ProposalDraftEntity() {}

    ProposalDraftEntity(UUID id) {
        this.id = id;
    }

    void apply(ProposalDraft draft) {
        workspaceId = draft.workspace().value();
        jobId = draft.job().value();
        status = draft.status().name();
        revision = draft.revision();
        fullDescription = draft.fullDescription();
        note = draft.note();
        text = draft.text();
        bidType = draft.suggestedBid().map(bid -> bid.type().name()).orElse(null);
        bidAmount = draft.suggestedBid().map(bid -> bid.amount().amount()).orElse(null);
        bidCurrency = draft.suggestedBid()
                .map(bid -> bid.amount().currency().getCurrencyCode())
                .orElse(null);
        language = draft.language().orElse(null);
        failure = draft.failure().orElse(null);
        updatedAt = draft.updatedAt();
    }

    ProposalDraft toDomain() {
        Optional<SuggestedBid> bid = Optional.ofNullable(bidType)
                .map(type -> new SuggestedBid(
                        SuggestedBid.Type.valueOf(type.toUpperCase(Locale.ROOT)),
                        new Money(bidAmount, Currency.getInstance(bidCurrency))));
        return ProposalDraft.restore(
                id,
                new WorkspaceId(workspaceId),
                new JobId(jobId),
                ProposalDraft.Status.valueOf(status),
                revision,
                fullDescription,
                note,
                text,
                bid,
                Optional.ofNullable(language),
                Optional.ofNullable(failure),
                updatedAt);
    }
}
