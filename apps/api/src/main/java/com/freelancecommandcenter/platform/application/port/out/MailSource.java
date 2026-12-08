package com.freelancecommandcenter.platform.application.port.out;

import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.net.URI;
import java.util.List;

/**
 * Capability port: a platform read from the notification e-mails its users forward (ADR 0012, ADR 0017). One strategy
 * per platform, selected through {@link com.freelancecommandcenter.platform.application.PlatformRegistry}; the
 * platform's {@link PlatformMailParser}s read the kinds of mail it sends.
 */
public interface MailSource {

    PlatformCode platform();

    /** The domains the platform sends its notification e-mails from; their subdomains count too. */
    List<String> senderDomains();

    /** The platform's site, where a notice without a better link sends the user. */
    URI site();
}
