package com.freelancecommandcenter.platform.adapter.out.bionluk;

import com.freelancecommandcenter.platform.application.port.out.MailSource;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.net.URI;
import java.util.List;
import org.springframework.stereotype.Component;

/** Bionluk's notification e-mails: messages, notices and the buyer requests it e-mails. */
@Component
class BionlukMailSource implements MailSource {

    @Override
    public PlatformCode platform() {
        return PlatformCode.BIONLUK;
    }

    @Override
    public List<String> senderDomains() {
        return List.of("bionluk.com");
    }

    @Override
    public URI site() {
        return URI.create("https://bionluk.com");
    }
}
