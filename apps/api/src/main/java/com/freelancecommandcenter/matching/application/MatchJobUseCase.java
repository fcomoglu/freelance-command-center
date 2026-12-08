package com.freelancecommandcenter.matching.application;

import com.freelancecommandcenter.job.api.JobPublished;
import com.freelancecommandcenter.matching.api.JobMatched;
import com.freelancecommandcenter.matching.application.port.out.JobFilterRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Checks a new job against the job filter of its owner, the only workspace that sees it. The filter is evaluated in
 * memory, which is cheap for a keyword list; the event goes out with the outbox in the same transaction.
 */
@Service
public class MatchJobUseCase {

    private final JobFilterRepository filters;
    private final ApplicationEventPublisher events;

    MatchJobUseCase(JobFilterRepository filters, ApplicationEventPublisher events) {
        this.filters = filters;
        this.events = events;
    }

    /** Returns whether the job matched its owner's filter. */
    @Transactional
    public boolean match(JobPublished job) {
        boolean matched = filters.find(job.owner())
                .filter(filter -> filter.matches(job.platform(), job.title(), job.description(), job.skills()))
                .isPresent();
        if (matched) {
            events.publishEvent(
                    new JobMatched(job.owner(), job.jobId(), job.platform(), job.title(), job.url(), job.postedAt()));
        }
        return matched;
    }
}
