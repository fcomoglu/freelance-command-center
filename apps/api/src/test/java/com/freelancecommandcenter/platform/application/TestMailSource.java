package com.freelancecommandcenter.platform.application;

import com.freelancecommandcenter.platform.application.port.out.MailSource;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.net.URI;
import java.util.List;

record TestMailSource(PlatformCode platform, List<String> senderDomains, URI site) implements MailSource {

    static final TestMailSource ARC_DEV =
            new TestMailSource(PlatformCode.ARC_DEV, List.of("arc.dev"), URI.create("https://arc.dev"));
}
