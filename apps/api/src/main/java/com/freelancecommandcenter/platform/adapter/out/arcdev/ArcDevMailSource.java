package com.freelancecommandcenter.platform.adapter.out.arcdev;

import com.freelancecommandcenter.platform.application.port.out.MailSource;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.net.URI;
import java.util.List;
import org.springframework.stereotype.Component;

/** Arc.dev's notification e-mails: matching jobs. */
@Component
class ArcDevMailSource implements MailSource {

    @Override
    public PlatformCode platform() {
        return PlatformCode.ARC_DEV;
    }

    @Override
    public List<String> senderDomains() {
        return List.of("arc.dev");
    }

    @Override
    public URI site() {
        return URI.create("https://arc.dev");
    }
}
