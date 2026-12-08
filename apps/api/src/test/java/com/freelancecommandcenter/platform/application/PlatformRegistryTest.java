package com.freelancecommandcenter.platform.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.freelancecommandcenter.platform.application.port.out.MailSource;
import com.freelancecommandcenter.platform.application.port.out.PlatformMailParser;
import com.freelancecommandcenter.platform.domain.MailMessage;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PlatformRegistryTest {

    @Test
    void aMailBelongsToThePlatformThatSendsFromItsDomain() {
        PlatformRegistry registry = registry(List.of(TestMailSource.ARC_DEV), List.of());

        assertThat(registry.mailSourceOf("jobs@mail.arc.dev")).contains(TestMailSource.ARC_DEV);
        assertThat(registry.mailSourceOf("friend@example.com")).isEmpty();
    }

    @Test
    void theMailSourcesComeInPlatformOrder() {
        TestMailSource upwork =
                new TestMailSource(PlatformCode.UPWORK, List.of("upwork.com"), URI.create("https://www.upwork.com"));

        PlatformRegistry registry = registry(List.of(TestMailSource.ARC_DEV, upwork), List.of());

        assertThat(registry.mailSources()).containsExactly(upwork, TestMailSource.ARC_DEV);
    }

    @Test
    void aMailParserNeedsTheMailSourceOfItsPlatform() {
        PlatformMailParser fiverrParser = parser(PlatformCode.FIVERR);

        assertThatIllegalStateException()
                .isThrownBy(() -> registry(List.of(TestMailSource.ARC_DEV), List.of(fiverrParser)))
                .withMessageContaining("FIVERR");
    }

    @Test
    void aPlatformHasOneMailSource() {
        assertThatIllegalStateException()
                .isThrownBy(() -> registry(List.of(TestMailSource.ARC_DEV, TestMailSource.ARC_DEV), List.of()));
    }

    private static PlatformRegistry registry(List<MailSource> sources, List<PlatformMailParser> parsers) {
        return new PlatformRegistry(List.of(), sources, parsers, List.of(), List.of(), List.of());
    }

    private static PlatformMailParser parser(PlatformCode platform) {
        return new PlatformMailParser() {
            @Override
            public PlatformCode platform() {
                return platform;
            }

            @Override
            public Optional<ParsedMail> parse(MailMessage mail, Instant receivedAt) {
                return Optional.empty();
            }
        };
    }
}
