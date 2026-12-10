package com.freelancecommandcenter.platform.adapter.out.freelancer;

import static org.assertj.core.api.Assertions.assertThat;

import com.freelancecommandcenter.platform.api.JobListing;
import com.freelancecommandcenter.platform.api.JobListing.Budget;
import com.freelancecommandcenter.platform.api.JobListing.BudgetType;
import com.freelancecommandcenter.platform.application.port.out.PlatformMailParser.ParsedMail;
import com.freelancecommandcenter.platform.domain.MailMessage;
import com.freelancecommandcenter.shared.money.Money;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FreelancerProjectDigestParserTest {

    private static final Instant SENT = Instant.parse("2026-12-08T06:32:56Z");
    private static final Instant RECEIVED = Instant.parse("2026-12-08T06:33:10Z");
    private static final String SUBJECT =
            "Alex, these PHP, Website Design, and HTML projects and contests might interest you";

    /** The shape of a real digest's plain-text part, with made-up projects. */
    private static final String DIGEST = """
            (https://www.freelancer.com/)

            Hi Alex,

            Here are the latest projects and contests matching your skills. Updating your profile and skills can make \
            these recommendations even more relevant for you.

            ========
            Projects
            ========

            Bakery Order Tracking Dashboard
            Budget: $15 - $25 USD/hr
            Skills: Laravel, MySQL, PHP, Web Development
            Description:
            Our bakery takes orders by phone and on paper. We need a small dashboard that lists the day's orders and \
            shows which are ready for ...
            /projects/php/Bakery-Order-Tracking-Dashboard.html?utm_campaign=latest_project_contest&utm_medium=email_notification&utm_source=project_url&utm_content=plain&ttref=Project_LPCNplain

            Migrate Plugin to Symfony 7
            Budget: $1,500 - $1,800 USD
            Skills: PHP, Symfony
            Description:
            Upgrade an internal bundle and its tests.
            /projects/symfony/Migrate-Plugin-Symfony.html?utm_campaign=latest_project_contest&utm_content=plain

            Logo for a Chess Club
            Budget: 300 - 600 XYZ
            Skills: Logo Design
            Description:
            A simple logo.
            /projects/logo-design/Logo-Chess-Club.html

            ========
            Contests
            ========

            Landing Page Design
            Guaranteed
            Prize: $135 USD
            Skills: HTML, Website Design
            Description:
            A one-page design for a launch.
            /contest/Landing-Page-Design-2807593.html?utm_campaign=latest_project_contest&utm_content=plain

            View more jobs matching your skills at:
            /search/projects/?utm_campaign=latest_project_contest&utm_content=plain

            Regards,

            The Freelancer Team
            """;

    /** The shape of the plain text Outlook renders from a real digest's HTML part when it redirects the mail. */
    private static final String REDIRECTED_DIGEST = """
            [https://cdn.f-cdn.com/img/logo.png] <https://www.freelancer.com/?linkid=0>
            Hi Alex,
            Here are the latest projects and contests matching your skills<https://www.freelancer.com/me/?linkid=1>:
            PROJECT DESCRIPTION             BUDGET
            Bakery Order Tracking Dashboard<https://www.freelancer.com/projects/php/Bakery-Order-Tracking-Dashboard/?utm_campaign=latest_project_contest&utm_content=html&linkid=2>     NDA
            Our bakery takes orders by phone and on paper. We need a small dashboard that lists the day's orders and \
            shows which are ready for ... See more<https://www.freelancer.com/projects/php/Bakery-Order-Tracking-Dashboard/?linkid=3>
            Skills:  Laravel | MySQL | PHP | Web Development
            $15 - $25 USD /hr
            Bid now <https://www.freelancer.com/projects/php/Bakery-Order-Tracking-Dashboard/?utm_source=project_cta&linkid=4>
            Migrate Plugin to Symfony 7<https://www.freelancer.com/projects/symfony/Migrate-Plugin-Symfony/?linkid=5>
            Upgrade an internal bundle and its tests.
            Skills:  PHP | Symfony
            $1,500 - $1,800 USD
            Bid now <https://www.freelancer.com/projects/symfony/Migrate-Plugin-Symfony/?linkid=6>
            CONTEST DESCRIPTION             PRIZE
            Landing Page Design<https://www.freelancer.com/contest/Landing-Page-Design-2807593/?linkid=7>     Guaranteed
            A one-page design for a launch.
            Skills:  HTML | Website Design
            USD
            $135
            Enter now <https://www.freelancer.com/contest/Landing-Page-Design-2807593/?linkid=8>
            View more jobs matching your skills! [https://cdn.f-cdn.com/img/arrow.png]  <https://www.freelancer.com/search/projects/?linkid=9>
            Regards,
            The Freelancer Team
            """;

    private final FreelancerProjectDigestParser parser = new FreelancerProjectDigestParser();

    @Test
    void readsEachProjectOfTheDigestAndSkipsContests() {
        ParsedMail parsed = parser.parse(digest(DIGEST), RECEIVED).orElseThrow();

        assertThat(parsed.messages()).isEmpty();
        assertThat(parsed.notifications()).isEmpty();
        assertThat(parsed.jobs())
                .extracting(JobListing::externalId)
                .containsExactly("Bakery-Order-Tracking-Dashboard", "Migrate-Plugin-Symfony", "Logo-Chess-Club");
        assertThat(parsed.jobs().getFirst())
                .isEqualTo(new JobListing(
                        PlatformCode.FREELANCER,
                        "Bakery-Order-Tracking-Dashboard",
                        "Bakery Order Tracking Dashboard",
                        "Our bakery takes orders by phone and on paper. We need a small dashboard that lists the day's"
                                + " orders and shows which are ready for…",
                        URI.create("https://www.freelancer.com/projects/php/Bakery-Order-Tracking-Dashboard.html"),
                        new Budget(BudgetType.HOURLY, Money.of("15", "USD"), Money.of("25", "USD")),
                        List.of("Laravel", "MySQL", "PHP", "Web Development"),
                        null,
                        null,
                        SENT,
                        SENT));
    }

    @Test
    void readsFixedBudgetsWithThousandsSeparatorsAndLeavesOutUnknownCurrencies() {
        List<JobListing> jobs =
                parser.parse(digest(DIGEST), RECEIVED).orElseThrow().jobs();

        assertThat(jobs.get(1).budget())
                .isEqualTo(new Budget(BudgetType.FIXED, Money.of("1500", "USD"), Money.of("1800", "USD")));
        assertThat(jobs.get(1).description()).isEqualTo("Upgrade an internal bundle and its tests.");
        assertThat(jobs.get(2).budget()).isNull();
    }

    @Test
    void aDigestWithoutProjectsIsUnderstoodAndCarriesNoJobs() {
        String contestsOnly = DIGEST.substring(DIGEST.indexOf("========\nContests"));

        assertThat(parser.parse(digest(contestsOnly), RECEIVED))
                .hasValueSatisfying(parsed -> assertThat(parsed.jobs()).isEmpty());
    }

    @Test
    void readsTheDigestOutlookRendersWhenItRedirectsTheMailWithTheSameProjectIds() {
        List<JobListing> jobs = parser.parse(digest(REDIRECTED_DIGEST.replace("\n", "\r\n")), RECEIVED)
                .orElseThrow()
                .jobs();

        assertThat(jobs)
                .extracting(JobListing::externalId)
                .containsExactly("Bakery-Order-Tracking-Dashboard", "Migrate-Plugin-Symfony");
        assertThat(jobs.getFirst())
                .isEqualTo(new JobListing(
                        PlatformCode.FREELANCER,
                        "Bakery-Order-Tracking-Dashboard",
                        "Bakery Order Tracking Dashboard",
                        "Our bakery takes orders by phone and on paper. We need a small dashboard that lists the day's"
                                + " orders and shows which are ready for…",
                        URI.create("https://www.freelancer.com/projects/php/Bakery-Order-Tracking-Dashboard/"),
                        new Budget(BudgetType.HOURLY, Money.of("15", "USD"), Money.of("25", "USD")),
                        List.of("Laravel", "MySQL", "PHP", "Web Development"),
                        null,
                        null,
                        SENT,
                        SENT));
        assertThat(jobs.get(1).budget())
                .isEqualTo(new Budget(BudgetType.FIXED, Money.of("1500", "USD"), Money.of("1800", "USD")));
        assertThat(jobs.get(1).description()).isEqualTo("Upgrade an internal bundle and its tests.");
    }

    @Test
    void aRedirectedDigestWithoutProjectsIsUnderstoodAndCarriesNoJobs() {
        String contestsOnly = REDIRECTED_DIGEST.substring(REDIRECTED_DIGEST.indexOf("CONTEST DESCRIPTION"));

        assertThat(parser.parse(digest(contestsOnly), RECEIVED))
                .hasValueSatisfying(parsed -> assertThat(parsed.jobs()).isEmpty());
    }

    @Test
    void readsMailsWithWindowsLineEndingsAndUsesTheReceiptTimeWithoutADate() {
        MailMessage mail = new MailMessage(
                Optional.of("<1@freelancer.com>"),
                "noreply@notifications.freelancer.com",
                SUBJECT,
                Optional.empty(),
                Optional.of(DIGEST.replace("\n", "\r\n")),
                Optional.empty());

        List<JobListing> jobs = parser.parse(mail, RECEIVED).orElseThrow().jobs();

        assertThat(jobs).hasSize(3);
        assertThat(jobs.getFirst().postedAt()).isEqualTo(RECEIVED);
    }

    @Test
    void otherFreelancerMailsAreLeftToOtherParsers() {
        MailMessage message = new MailMessage(
                Optional.of("<2@freelancer.com>"),
                "noreply@notifications.freelancer.com",
                "You have a new message from Sam",
                Optional.of(SENT),
                Optional.of("Sam: Hello"),
                Optional.empty());
        MailMessage noSections = digest("These projects are no longer available.");

        assertThat(parser.parse(message, RECEIVED)).isEmpty();
        assertThat(parser.parse(noSections, RECEIVED)).isEmpty();
    }

    private static MailMessage digest(String text) {
        return new MailMessage(
                Optional.of("<digest@freelancer.com>"),
                "noreply@notifications.freelancer.com",
                SUBJECT,
                Optional.of(SENT),
                Optional.of(text),
                Optional.of("<p>html</p>"));
    }
}
