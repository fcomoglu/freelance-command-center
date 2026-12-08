package com.freelancecommandcenter;

import com.freelancecommandcenter.platform.api.JobDiscovered;
import com.freelancecommandcenter.platform.api.JobListing;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Hands listings to the job module the way the platform module does after reading a forwarded e-mail: as
 * {@link JobDiscovered} events, published in a transaction so that the event publication registry delivers them.
 */
public class JobDelivery {

    private final ApplicationEventPublisher events;
    private final TransactionTemplate transactions;

    JobDelivery(ApplicationEventPublisher events, PlatformTransactionManager transactions) {
        this.events = events;
        this.transactions = new TransactionTemplate(transactions);
    }

    public void deliver(WorkspaceId owner, JobListing... listings) {
        transactions.executeWithoutResult(status -> {
            for (JobListing listing : listings) {
                events.publishEvent(new JobDiscovered(listing, owner));
            }
        });
    }
}
