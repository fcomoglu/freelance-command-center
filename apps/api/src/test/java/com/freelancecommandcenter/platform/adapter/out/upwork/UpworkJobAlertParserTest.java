package com.freelancecommandcenter.platform.adapter.out.upwork;

import static org.assertj.core.api.Assertions.assertThat;

import com.freelancecommandcenter.platform.api.JobListing;
import com.freelancecommandcenter.platform.api.JobListing.Budget;
import com.freelancecommandcenter.platform.api.JobListing.BudgetType;
import com.freelancecommandcenter.platform.domain.MailMessage;
import com.freelancecommandcenter.shared.money.Money;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UpworkJobAlertParserTest {

    private static final Instant SENT = Instant.parse("2026-08-17T04:26:22Z");
    private static final Instant RECEIVED = Instant.parse("2026-08-17T04:26:40Z");

    /** The shape of a real job alert's plain-text part, with a made-up job. */
    private static final String ALERT = """


            New job alert

            Hi Alex,

            This job was just posted and matches your alert settings.

            ----------

            Booking API for a Climbing Gym: https://www.upwork.com/jobs/~021234567890123456789?link=title&n=null&utm_medium=email&utm_source=mailgun&frkscc=Es9AeCv4gf1y

              %s · Est. time: More than 6 months · Posted Mon, Aug 17

            We run two climbing gyms and need a booking API for classes.

            The first phase covers members, classes and waiting lists, and a... more: https://www.upwork.com/jobs/~021234567890123456789?link=more&n=null&frkscc=mBKfpxqcR6nS

            Skills:
            PHP: https://www.upwork.com/s/emails/nx/search/jobs/?utm_medium=email&frkscc=DnoVoEWb2l2t
            Symfony: https://www.upwork.com/s/emails/nx/search/jobs/?utm_medium=email&frkscc=IoToAT6aFEAm
            REST API: https://www.upwork.com/s/emails/nx/search/jobs/?utm_medium=email&frkscc=hiM8r5I4MnQ4
            +4 more

            Payment verified · 5.0 stars · $31K spent · USA

                ----------

            View job details: https://www.upwork.com/jobs/~021234567890123456789?frkscc=evAiPmhNjt1O

            You received this email because Freelancer Plus members have access to job alerts.
            """;

    /** The job card of a real alert's HTML part, with layout attributes left out and a made-up job. */
    private static final String ALERT_HTML = """
            <html><body><table><tr><td>
            <h4>New job alert</h4>
            <div>Hi Alex, This job was just posted and matches your alert settings.</div>
            <h4><a href="https://www.upwork.com/jobs/~021234567890123456789?link=title&amp;n=null&amp;frkscc=Mx7x">Booking API for a Climbing Gym</a></h4>
            <table><tr><td><div><span><span>Hourly</span></span>&nbsp; <span>•</span>&nbsp;<span><span>$10.00 - $60.00</span></span></div></td></tr></table>
            <table><tr><td><div> We run two climbing gyms and need a booking API for classes, members and waiting lists, and a…
            <a href="https://www.upwork.com/jobs/~021234567890123456789?link=more&amp;n=null&amp;frkscc=daqN">more</a></div></td></tr></table>
            <table><tr><td><div>
            <a href="https://www.upwork.com/nx/search/jobs/?frkscc=Hzgf">PHP</a>
            <a href="https://www.upwork.com/nx/search/jobs/?frkscc=ym4h">Symfony</a>
            <a href="https://www.upwork.com/nx/search/jobs/?frkscc=WzoI">+4</a>
            </div></td></tr></table>
            <table><tr><td><div><span>Payment verified</span> &nbsp;<span>•</span>&nbsp; <span>$31K spent</span></div></td></tr></table>
            <a href="https://www.upwork.com/jobs/~021234567890123456789?frkscc=EcZg">View job details</a>
            </td></tr></table></body></html>
            """;

    /** How Outlook renders the HTML part as plain text when a rule redirects the mail. */
    private static final String OUTLOOK_TEXT = """
            New job alert
            Hi Alex, This job was just posted and matches your alert settings.
            Booking API for a Climbing Gym<https://www.upwork.com/jobs/~021234567890123456789?link=title&n=null&frkscc=Mx7x>
            Hourly  •  $10.00 - $60.00
            """;

    private final UpworkJobAlertParser parser = new UpworkJobAlertParser();

    @Test
    void readsTheJobOfAnAlert() {
        List<JobListing> jobs = parse("New job alert: Booking API for a Climbing Gym", "Hourly: $10.00 - $60.00");

        assertThat(jobs)
                .containsExactly(new JobListing(
                        PlatformCode.UPWORK,
                        "~021234567890123456789",
                        "Booking API for a Climbing Gym",
                        "We run two climbing gyms and need a booking API for classes.\n"
                                + "The first phase covers members, classes and waiting lists, and a…",
                        URI.create("https://www.upwork.com/jobs/~021234567890123456789"),
                        new Budget(BudgetType.HOURLY, Money.of("10", "USD"), Money.of("60", "USD")),
                        List.of("PHP", "Symfony", "REST API"),
                        null,
                        null,
                        SENT,
                        SENT));
    }

    @Test
    void readsFixedPricesAndLeavesOutBudgetsUpworkShowsAsZero() {
        assertThat(parse("New job alert: x", "Fixed: $25,000.00").getFirst().budget())
                .isEqualTo(new Budget(BudgetType.FIXED, Money.of("25000", "USD"), null));
        assertThat(parse("New job alert: x", "Hourly: $0.00 - $0.00").getFirst().budget())
                .isNull();
    }

    @Test
    void takesTheLessShortenedTitleAndUnescapesTheSubject() {
        String alert = ALERT.formatted("Fixed: $500.00")
                .replace("Booking API for a Climbing Gym:", "Booking API for a Climbing &...:");

        JobListing job = parser.parse(
                        mail("New job alert: Booking API for a Climbing &amp; Bouldering...", alert), RECEIVED)
                .orElseThrow()
                .jobs()
                .getFirst();

        assertThat(job.title()).isEqualTo("Booking API for a Climbing & Bouldering…");
    }

    @Test
    void readsTheHtmlPartWhenAMailboxReplacedThePlainText() {
        MailMessage redirected = new MailMessage(
                Optional.of("<alert@mg.upwork.com>"),
                "donotreply@upwork.com",
                "New job alert: Booking API for a Climbing Gym",
                Optional.of(SENT),
                Optional.of(OUTLOOK_TEXT),
                Optional.of(ALERT_HTML));

        assertThat(parser.parse(redirected, RECEIVED).orElseThrow().jobs())
                .containsExactly(new JobListing(
                        PlatformCode.UPWORK,
                        "~021234567890123456789",
                        "Booking API for a Climbing Gym",
                        "We run two climbing gyms and need a booking API for classes, members and waiting lists, and a…",
                        URI.create("https://www.upwork.com/jobs/~021234567890123456789"),
                        new Budget(BudgetType.HOURLY, Money.of("10", "USD"), Money.of("60", "USD")),
                        List.of("PHP", "Symfony"),
                        null,
                        null,
                        SENT,
                        SENT));
    }

    @Test
    void readsFixedPricesFromTheHtmlPart() {
        String html = ALERT_HTML
                .replace("<span>Hourly</span>", "<span>Fixed-price</span>")
                .replace("$10.00 - $60.00", "$25,000.00");
        MailMessage redirected = new MailMessage(
                Optional.empty(),
                "donotreply@upwork.com",
                "New job alert: x",
                Optional.of(SENT),
                Optional.of(OUTLOOK_TEXT),
                Optional.of(html));

        assertThat(parser.parse(redirected, RECEIVED)
                        .orElseThrow()
                        .jobs()
                        .getFirst()
                        .budget())
                .isEqualTo(new Budget(BudgetType.FIXED, Money.of("25000", "USD"), null));
    }

    @Test
    void otherUpworkMailsAreLeftToOtherParsers() {
        assertThat(parser.parse(mail("Your membership renewal failed", ALERT.formatted("Fixed: $5.00")), RECEIVED))
                .isEmpty();
        assertThat(parser.parse(mail("New job alert: x", "This job is no longer available."), RECEIVED))
                .isEmpty();
    }

    private List<JobListing> parse(String subject, String budget) {
        return parser.parse(mail(subject, ALERT.formatted(budget)), RECEIVED)
                .orElseThrow()
                .jobs();
    }

    private static MailMessage mail(String subject, String text) {
        return new MailMessage(
                Optional.of("<alert@mg.upwork.com>"),
                "donotreply@upwork.com",
                subject,
                Optional.of(SENT),
                Optional.of(text.replace("\n", "\r\n")),
                Optional.of("<p>html</p>"));
    }
}
