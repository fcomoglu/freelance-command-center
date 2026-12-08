package com.freelancecommandcenter.platform.application;

import com.freelancecommandcenter.platform.application.port.out.MailInboxRepository;
import com.freelancecommandcenter.platform.domain.MailInbox;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The workspace's inbox address for forwarded platform e-mails, and the platforms read from them. */
@Service
public class MailInboxUseCase {

    private final MailInboxRepository inboxes;
    private final PlatformRegistry platforms;
    private final String domain;

    MailInboxUseCase(MailInboxRepository inboxes, PlatformRegistry platforms, PlatformProperties properties) {
        this.inboxes = inboxes;
        this.platforms = platforms;
        this.domain = properties.mail().inboundDomain();
    }

    /** A platform read from forwarded e-mails, with the domains it sends them from. */
    public record MailPlatform(PlatformCode platform, List<String> senderDomains) {}

    /** The current address; the first call creates it. */
    @Transactional
    public String address(WorkspaceId workspaceId) {
        MailInbox inbox = inboxes.findByWorkspace(workspaceId).orElseGet(() -> {
            MailInbox created = MailInbox.newFor(workspaceId);
            inboxes.save(created);
            return created;
        });
        return inbox.address(domain);
    }

    /** Replaces the address; mail to the old one is no longer accepted. */
    @Transactional
    public String renew(WorkspaceId workspaceId) {
        MailInbox inbox = MailInbox.newFor(workspaceId);
        inboxes.save(inbox);
        return inbox.address(domain);
    }

    /** The platforms whose forwarded e-mails are read, in {@link PlatformCode} order. */
    public List<MailPlatform> platforms() {
        return platforms.mailSources().stream()
                .map(source -> new MailPlatform(source.platform(), List.copyOf(source.senderDomains())))
                .toList();
    }
}
