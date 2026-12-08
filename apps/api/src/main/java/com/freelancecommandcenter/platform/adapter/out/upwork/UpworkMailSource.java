package com.freelancecommandcenter.platform.adapter.out.upwork;

import com.freelancecommandcenter.platform.application.port.out.MailSource;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.net.URI;
import java.util.List;
import org.springframework.stereotype.Component;

/** Upwork's notification e-mails (ADR 0017): job alerts (for Freelancer Plus members), messages, proposal
 * and contract updates. */
@Component
class UpworkMailSource implements MailSource {

    @Override
    public PlatformCode platform() {
        return PlatformCode.UPWORK;
    }

    @Override
    public List<String> senderDomains() {
        return List.of("upwork.com");
    }

    @Override
    public URI site() {
        return URI.create("https://www.upwork.com");
    }
}
