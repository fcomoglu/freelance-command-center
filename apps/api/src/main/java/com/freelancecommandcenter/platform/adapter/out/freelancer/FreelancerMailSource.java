package com.freelancecommandcenter.platform.adapter.out.freelancer;

import com.freelancecommandcenter.platform.application.port.out.MailSource;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.net.URI;
import java.util.List;
import org.springframework.stereotype.Component;

/** Freelancer.com's notification e-mails (ADR 0018), such as the daily digest of projects matching the user's skills. */
@Component
class FreelancerMailSource implements MailSource {

    @Override
    public PlatformCode platform() {
        return PlatformCode.FREELANCER;
    }

    @Override
    public List<String> senderDomains() {
        return List.of("freelancer.com");
    }

    @Override
    public URI site() {
        return URI.create("https://www.freelancer.com");
    }
}
