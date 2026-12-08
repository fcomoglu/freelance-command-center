package com.freelancecommandcenter.platform.adapter.out.fiverr;

import com.freelancecommandcenter.platform.application.port.out.MailSource;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.net.URI;
import java.util.List;
import org.springframework.stereotype.Component;

/** Fiverr's notification e-mails: messages, orders and buyer briefs (Fiverr has no job board). */
@Component
class FiverrMailSource implements MailSource {

    @Override
    public PlatformCode platform() {
        return PlatformCode.FIVERR;
    }

    @Override
    public List<String> senderDomains() {
        return List.of("fiverr.com");
    }

    @Override
    public URI site() {
        return URI.create("https://www.fiverr.com");
    }
}
