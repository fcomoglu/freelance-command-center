package com.freelancecommandcenter.job.application;

import com.freelancecommandcenter.job.api.JobDetails;
import com.freelancecommandcenter.job.api.JobLookup;
import com.freelancecommandcenter.job.application.port.out.JobRepository;
import com.freelancecommandcenter.job.domain.Job;
import com.freelancecommandcenter.job.domain.JobBudget;
import com.freelancecommandcenter.job.domain.JobContent;
import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.error.ErrorKind;
import com.freelancecommandcenter.shared.id.JobId;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import com.freelancecommandcenter.shared.money.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Single jobs of a workspace; another workspace's job reads as not found. */
@Service
public class JobQuery implements JobLookup {

    private final JobRepository jobs;

    JobQuery(JobRepository jobs) {
        this.jobs = jobs;
    }

    @Transactional(readOnly = true)
    public Job find(WorkspaceId viewer, JobId id) {
        return jobs.findById(id)
                .filter(job -> job.owner().equals(viewer))
                .orElseThrow(() -> new DomainException(ErrorKind.NOT_FOUND, "job.not_found", "No such job"));
    }

    @Override
    public JobDetails get(WorkspaceId viewer, JobId id) {
        Job job = find(viewer, id);
        JobContent content = job.content();
        return new JobDetails(
                job.id(),
                job.platform(),
                content.title(),
                content.description(),
                content.budget().map(JobQuery::describe),
                content.skills(),
                content.url());
    }

    private static String describe(JobBudget budget) {
        String amount = amount(budget.minimum())
                + budget.maximum().map(max -> "–" + amount(max)).orElse("") + " "
                + budget.minimum().currency().getCurrencyCode();
        return switch (budget.type()) {
            case FIXED -> "Fixed price: " + amount;
            case HOURLY -> "Hourly: " + amount + " per hour";
        };
    }

    private static String amount(Money money) {
        return money.amount().stripTrailingZeros().toPlainString();
    }
}
