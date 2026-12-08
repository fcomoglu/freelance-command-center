package com.freelancecommandcenter.platform.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MailSendersTest {

    private final MailSenders senders = new MailSenders(Map.of(
            PlatformCode.BIONLUK, List.of("bionluk.com"),
            PlatformCode.FIVERR, List.of("Fiverr.com"),
            PlatformCode.ARC_DEV, List.of("arc.dev")));

    @Test
    void theSenderDomainNamesThePlatformIgnoringCaseAndSubdomains() {
        assertThat(senders.platformOf("noreply@bionluk.com")).contains(PlatformCode.BIONLUK);
        assertThat(senders.platformOf(" Briefs@e.FIVERR.com ")).contains(PlatformCode.FIVERR);
        assertThat(senders.platformOf("team@arc.dev")).contains(PlatformCode.ARC_DEV);
    }

    @Test
    void otherSendersBelongToNoPlatform() {
        assertThat(senders.platformOf("someone@notfiverr.com")).isEmpty();
        assertThat(senders.platformOf("fiverr.com")).isEmpty();
        assertThat(senders.platformOf("someone@")).isEmpty();
        assertThat(senders.platformOf("")).isEmpty();
    }

    @Test
    void theMostSpecificDomainWins() {
        MailSenders nested = new MailSenders(Map.of(
                PlatformCode.UPWORK, List.of("example.com"),
                PlatformCode.FIVERR, List.of("jobs.example.com")));

        assertThat(nested.platformOf("alerts@mail.jobs.example.com")).contains(PlatformCode.FIVERR);
        assertThat(nested.platformOf("alerts@mail.example.com")).contains(PlatformCode.UPWORK);
    }

    @Test
    void aDomainBelongsToOnePlatform() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MailSenders(Map.of(
                        PlatformCode.UPWORK, List.of("example.com"),
                        PlatformCode.FIVERR, List.of("EXAMPLE.com"))));
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MailSenders(Map.of(PlatformCode.UPWORK, List.of(" "))));
    }
}
