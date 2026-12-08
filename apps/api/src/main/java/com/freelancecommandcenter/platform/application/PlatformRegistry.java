package com.freelancecommandcenter.platform.application;

import com.freelancecommandcenter.platform.application.port.out.AccountConnector;
import com.freelancecommandcenter.platform.application.port.out.JobSource;
import com.freelancecommandcenter.platform.application.port.out.MailSource;
import com.freelancecommandcenter.platform.application.port.out.MessageSource;
import com.freelancecommandcenter.platform.application.port.out.PlatformMailParser;
import com.freelancecommandcenter.platform.application.port.out.ProposalStatusTracker;
import com.freelancecommandcenter.platform.domain.MailSenders;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/**
 * Selects the adapter (strategy) of a platform for each capability. A platform without a capability, or one that is
 * not configured, simply has no entry, so callers check for presence instead of handling unsupported operations.
 * Adding a platform, or moving one between its API and its e-mails, changes only its adapters.
 */
@Component
public class PlatformRegistry {

    private final Map<PlatformCode, JobSource> jobSources;
    private final Map<PlatformCode, MailSource> mailSources;
    private final MailSenders mailSenders;
    private final Map<PlatformCode, List<PlatformMailParser>> mailParsers = new EnumMap<>(PlatformCode.class);
    private final Map<PlatformCode, AccountConnector> accountConnectors;
    private final Map<PlatformCode, MessageSource> messageSources;
    private final Map<PlatformCode, ProposalStatusTracker> proposalStatusTrackers;

    public PlatformRegistry(
            List<JobSource> jobSources,
            List<MailSource> mailSources,
            List<PlatformMailParser> mailParsers,
            List<AccountConnector> accountConnectors,
            List<MessageSource> messageSources,
            List<ProposalStatusTracker> proposalStatusTrackers) {
        this.jobSources = byPlatform(jobSources, JobSource::platform, "job source");
        this.mailSources = byPlatform(mailSources, MailSource::platform, "mail source");
        Map<PlatformCode, List<String>> senderDomains = new EnumMap<>(PlatformCode.class);
        this.mailSources.forEach((platform, source) -> senderDomains.put(platform, source.senderDomains()));
        this.mailSenders = new MailSenders(senderDomains);
        this.accountConnectors = byPlatform(accountConnectors, AccountConnector::platform, "account connector");
        this.messageSources = byPlatform(messageSources, MessageSource::platform, "message source");
        this.proposalStatusTrackers =
                byPlatform(proposalStatusTrackers, ProposalStatusTracker::platform, "proposal status tracker");
        for (PlatformMailParser parser : mailParsers) {
            if (!this.mailSources.containsKey(parser.platform())) {
                throw new IllegalStateException(parser.getClass().getName() + " reads mails of " + parser.platform()
                        + ", which has no mail source");
            }
            this.mailParsers
                    .computeIfAbsent(parser.platform(), platform -> new ArrayList<>())
                    .add(parser);
        }
    }

    public Optional<JobSource> jobSource(PlatformCode platform) {
        return Optional.ofNullable(jobSources.get(platform));
    }

    public Collection<JobSource> jobSources() {
        return List.copyOf(jobSources.values());
    }

    /** The platforms read from e-mail, in {@link PlatformCode} order. */
    public List<MailSource> mailSources() {
        return List.copyOf(mailSources.values());
    }

    /** The platform read from e-mail whose sender domains include the domain of the address. */
    public Optional<MailSource> mailSourceOf(String senderAddress) {
        return mailSenders.platformOf(senderAddress).map(mailSources::get);
    }

    /** The parsers for the notification e-mails of a platform; each understands its own kinds of mail. */
    public List<PlatformMailParser> mailParsers(PlatformCode platform) {
        return List.copyOf(mailParsers.getOrDefault(platform, List.of()));
    }

    public Optional<AccountConnector> accountConnector(PlatformCode platform) {
        return Optional.ofNullable(accountConnectors.get(platform));
    }

    /** The platforms a user can connect an account of, in {@link PlatformCode} order. */
    public List<PlatformCode> connectablePlatforms() {
        return List.copyOf(accountConnectors.keySet());
    }

    public Optional<MessageSource> messageSource(PlatformCode platform) {
        return Optional.ofNullable(messageSources.get(platform));
    }

    public Optional<ProposalStatusTracker> proposalStatusTracker(PlatformCode platform) {
        return Optional.ofNullable(proposalStatusTrackers.get(platform));
    }

    private static <T> Map<PlatformCode, T> byPlatform(
            List<T> adapters, Function<T, PlatformCode> platformOf, String capability) {
        Map<PlatformCode, T> map = new EnumMap<>(PlatformCode.class);
        for (T adapter : adapters) {
            if (map.putIfAbsent(platformOf.apply(adapter), adapter) != null) {
                throw new IllegalStateException("More than one " + capability + " for " + platformOf.apply(adapter));
            }
        }
        return map;
    }
}
