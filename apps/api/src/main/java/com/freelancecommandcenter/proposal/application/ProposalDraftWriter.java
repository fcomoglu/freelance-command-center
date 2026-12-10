package com.freelancecommandcenter.proposal.application;

import com.freelancecommandcenter.ai.api.LanguageModel;
import com.freelancecommandcenter.ai.api.Prompt;
import com.freelancecommandcenter.job.api.JobDetails;
import com.freelancecommandcenter.job.api.JobLookup;
import com.freelancecommandcenter.profile.api.ProfileLookup;
import com.freelancecommandcenter.proposal.application.port.out.ProposalDraftRepository;
import com.freelancecommandcenter.proposal.domain.ProposalDraft;
import com.freelancecommandcenter.proposal.domain.SuggestedBid;
import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.money.Money;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Currency;
import java.util.Locale;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Writes requested drafts in the background. The model call takes up to minutes, so it runs outside any transaction;
 * only reading the request and storing the answer are transactions. The request event stays in the outbox until this
 * handler returns, so a restart writes interrupted drafts again.
 */
@Component
class ProposalDraftWriter {

    static final String TASK = "proposal-draft";

    private static final Logger log = LoggerFactory.getLogger(ProposalDraftWriter.class);

    private final ProposalDraftRepository drafts;
    private final JobLookup jobs;
    private final ProfileLookup profiles;
    private final LanguageModel model;
    private final TransactionTemplate transactions;
    private final Clock clock;
    private final String instructions;

    ProposalDraftWriter(
            ProposalDraftRepository drafts,
            JobLookup jobs,
            ProfileLookup profiles,
            LanguageModel model,
            PlatformTransactionManager transactions,
            Clock clock) {
        this.drafts = drafts;
        this.jobs = jobs;
        this.profiles = profiles;
        this.model = model;
        this.transactions = new TransactionTemplate(transactions);
        this.clock = clock;
        this.instructions = read("prompts/proposal-draft.md");
    }

    @Async
    @TransactionalEventListener
    void on(ProposalDraftRequested event) {
        ProposalDraft draft = transactions.execute(status -> drafts.findById(event.draftId())
                .filter(found -> found.awaits(event.revision()))
                .orElse(null));
        if (draft == null) {
            return;
        }
        try {
            DraftAnswer answer = model.answer(prompt(draft));
            SuggestedBid bid = bid(answer.bid());
            store(
                    event,
                    current -> current.complete(
                            event.revision(),
                            answer.text(),
                            bid,
                            answer.language().toLowerCase(Locale.ROOT),
                            clock.instant()));
        } catch (DomainException e) {
            store(event, current -> current.fail(event.revision(), e.code(), clock.instant()));
        } catch (RuntimeException e) {
            log.warn("Writing proposal draft {} failed", event.draftId(), e);
            store(event, current -> current.fail(event.revision(), "ai.failed", clock.instant()));
        }
    }

    /** The model's bid, rounded to the currency's minor unit. */
    private static SuggestedBid bid(DraftAnswer.Bid bid) {
        Currency currency = Currency.getInstance(bid.currency().toUpperCase(Locale.ROOT));
        BigDecimal amount = BigDecimal.valueOf(bid.amount())
                .setScale(Math.max(0, currency.getDefaultFractionDigits()), RoundingMode.HALF_UP);
        return new SuggestedBid(
                SuggestedBid.Type.valueOf(bid.type().name().toUpperCase(Locale.ROOT)), new Money(amount, currency));
    }

    private Prompt<DraftAnswer> prompt(ProposalDraft draft) {
        JobDetails job = jobs.get(draft.workspace(), draft.job());
        String profile = profiles.textOf(draft.workspace());
        return new Prompt<>(
                draft.workspace(),
                TASK,
                instructions,
                profile.isEmpty()
                        ? "The freelancer has not written a profile."
                        : "<profile>\n" + profile + "\n</profile>",
                input(job, draft),
                DraftAnswer.class);
    }

    private static String input(JobDetails job, ProposalDraft draft) {
        StringBuilder input = new StringBuilder("<job>\n")
                .append("Platform: ")
                .append(job.platform().value())
                .append('\n')
                .append("Title: ")
                .append(job.title())
                .append('\n');
        job.budget().ifPresent(budget -> input.append("Budget: ").append(budget).append('\n'));
        if (!job.skills().isEmpty()) {
            input.append("Skills: ").append(String.join(", ", job.skills())).append('\n');
        }
        if (draft.fullDescription().isEmpty()) {
            input.append("Description (from the platform's notification e-mail, possibly cut short):\n")
                    .append(job.description());
        } else {
            input.append("Description (the full listing, pasted by the freelancer):\n")
                    .append(draft.fullDescription());
        }
        input.append("\n</job>");
        if (!draft.note().isEmpty()) {
            input.append("\n\n<freelancer_note>\n").append(draft.note()).append("\n</freelancer_note>");
        }
        return input.toString();
    }

    private void store(ProposalDraftRequested event, Consumer<ProposalDraft> change) {
        transactions.executeWithoutResult(status -> drafts.findById(event.draftId())
                .ifPresent(current -> {
                    try {
                        change.accept(current);
                    } catch (DomainException e) {
                        current.fail(event.revision(), e.code(), clock.instant());
                    }
                    drafts.save(current);
                }));
    }

    private static String read(String resource) {
        try {
            return new ClassPathResource(resource).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
