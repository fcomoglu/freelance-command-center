package com.freelancecommandcenter.platform.application;

import com.freelancecommandcenter.platform.application.port.out.MailSource;
import com.freelancecommandcenter.platform.application.port.out.PlatformMailParser;
import com.freelancecommandcenter.platform.domain.MailSenders;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Selects the adapters (strategies) of a platform: its mail source and its mail parsers. A platform without them simply
 * has no entry, so callers check for presence instead of handling unsupported operations. Adding a platform changes
 * only its adapters.
 */
@Component
public class PlatformRegistry {

    private final Map<PlatformCode, MailSource> mailSources = new EnumMap<>(PlatformCode.class);
    private final MailSenders mailSenders;
    private final Map<PlatformCode, List<PlatformMailParser>> mailParsers = new EnumMap<>(PlatformCode.class);

    public PlatformRegistry(List<MailSource> mailSources, List<PlatformMailParser> mailParsers) {
        Map<PlatformCode, List<String>> senderDomains = new EnumMap<>(PlatformCode.class);
        for (MailSource source : mailSources) {
            if (this.mailSources.putIfAbsent(source.platform(), source) != null) {
                throw new IllegalStateException("More than one mail source for " + source.platform());
            }
            senderDomains.put(source.platform(), source.senderDomains());
        }
        this.mailSenders = new MailSenders(senderDomains);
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
}
