package com.freelancecommandcenter.platform.adapter.out.upwork;

import com.freelancecommandcenter.platform.api.JobListing;
import com.freelancecommandcenter.platform.api.JobListing.Budget;
import com.freelancecommandcenter.platform.api.JobListing.BudgetType;
import com.freelancecommandcenter.platform.application.port.out.PlatformMailParser;
import com.freelancecommandcenter.platform.domain.MailMessage;
import com.freelancecommandcenter.shared.money.Money;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

/**
 * Reads Upwork's job alert ("New job alert: <title>", sent to Freelancer Plus members): the job's title and link, the
 * budget, the start of the description up to "more", and the skills. Upwork's own plain-text part is read first; a
 * mailbox that redirects the mail can replace it with its own rendering (Outlook does), and then the HTML part, which
 * it keeps, is read.
 */
@Component
class UpworkJobAlertParser implements PlatformMailParser {

    private static final String SUBJECT_PREFIX = "New job alert: ";
    private static final Pattern TITLE_LINE =
            Pattern.compile("(.+?): (https://www\\.upwork\\.com/jobs/(~\\w+))\\?link=title\\S*");
    private static final Pattern BUDGET_LINE =
            Pattern.compile("(Hourly|Fixed): \\$([\\d,]+(?:\\.\\d+)?)(?: - \\$([\\d,]+(?:\\.\\d+)?))?(?: ·.*)?");
    /** Upwork cuts the description and links the rest: "... more: https://...". */
    private static final Pattern MORE = Pattern.compile("(.*?)\\.\\.\\. more: https://\\S*");

    private static final Pattern SKILL_LINE = Pattern.compile("(.+?): https://\\S+");
    private static final String TRUNCATED = "...";

    private static final Pattern JOB_LINK = Pattern.compile("(https://www\\.upwork\\.com/jobs/(~\\w+))\\?.*");
    private static final Pattern HTML_BUDGET =
            Pattern.compile("(Hourly|Fixed-price) • \\$([\\d,]+(?:\\.\\d+)?)(?: - \\$([\\d,]+(?:\\.\\d+)?))?");

    @Override
    public PlatformCode platform() {
        return PlatformCode.UPWORK;
    }

    @Override
    public Optional<ParsedMail> parse(MailMessage mail, Instant receivedAt) {
        if (!mail.subject().startsWith(SUBJECT_PREFIX)) {
            return Optional.empty();
        }
        Instant sentAt = mail.sentAt().orElse(receivedAt);
        String subject = mail.subject().substring(SUBJECT_PREFIX.length());
        return mail.text()
                .flatMap(text -> fromText(text, subject, sentAt))
                .or(() -> mail.html().flatMap(html -> fromHtml(html, subject, sentAt)))
                .map(job -> ParsedMail.ofJobs(List.of(job)));
    }

    private static Optional<JobListing> fromText(String text, String subject, Instant sentAt) {
        List<String> lines = Arrays.stream(text.split("\\R")).map(String::strip).toList();
        int titleIndex = -1;
        Matcher title = null;
        for (int i = 0; i < lines.size() && title == null; i++) {
            Matcher candidate = TITLE_LINE.matcher(lines.get(i));
            if (candidate.matches()) {
                title = candidate;
                titleIndex = i;
            }
        }
        if (title == null) {
            return Optional.empty();
        }
        List<String> rest = lines.subList(titleIndex + 1, lines.size());
        Optional<Matcher> budgetLine =
                rest.stream().map(BUDGET_LINE::matcher).filter(Matcher::matches).findFirst();
        int skills = rest.indexOf("Skills:");
        int descriptionStart =
                budgetLine.map(line -> rest.indexOf(line.group()) + 1).orElse(0);
        return Optional.of(new JobListing(
                PlatformCode.UPWORK,
                title.group(3),
                title(title.group(1), subject),
                description(rest.subList(descriptionStart, skills < descriptionStart ? rest.size() : skills)),
                URI.create(title.group(2)),
                budgetLine.flatMap(UpworkJobAlertParser::budget).orElse(null),
                skills < 0 ? List.of() : skills(rest.subList(skills + 1, rest.size())),
                null,
                null,
                sentAt,
                sentAt));
    }

    /**
     * The job card of the HTML part: the title link ({@code link=title}), the budget ("Hourly • $10.00 - $60.00",
     * "Fixed-price • $500.00"), the description ending in the {@code link=more} link, and the skills as search links.
     */
    private static Optional<JobListing> fromHtml(String html, String subject, Instant sentAt) {
        Document document = Jsoup.parse(html);
        Element titleLink = document.selectFirst("a[href*=/jobs/~][href*=link=title]");
        Matcher link = titleLink == null ? null : JOB_LINK.matcher(titleLink.attr("href"));
        if (link == null || !link.matches()) {
            return Optional.empty();
        }
        Optional<Matcher> budget = document.select("div").stream()
                .map(element -> HTML_BUDGET.matcher(visibleText(element)))
                .filter(Matcher::matches)
                .findFirst();
        Element moreLink = document.selectFirst("a[href*=/jobs/~][href*=link=more]");
        String description = moreLink == null || moreLink.parent() == null
                ? ""
                : visibleText(moreLink.parent()).replaceFirst("\\s*more$", "");
        List<String> skills = document.select("a[href*=/search/jobs/]").stream()
                .map(UpworkJobAlertParser::visibleText)
                .filter(skill -> !skill.isEmpty() && !skill.startsWith("+"))
                .toList();
        return Optional.of(new JobListing(
                PlatformCode.UPWORK,
                link.group(2),
                title(visibleText(titleLink), subject),
                description,
                URI.create(link.group(1)),
                budget.flatMap(UpworkJobAlertParser::budget).orElse(null),
                skills,
                null,
                null,
                sentAt,
                sentAt));
    }

    private static String visibleText(Element element) {
        return element.text().replace('\u00a0', ' ').replaceAll("\\s+", " ").strip();
    }

    /**
     * The title line and the subject are each cut at a different length; the longer one shows more of the title. The
     * subject carries the title HTML-escaped ("Payload CMS &amp;amp; AI").
     */
    private static String title(String line, String escapedSubject) {
        String subject = escapedSubject
                .strip()
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&amp;", "&");
        String longer = subject.length() > line.length() ? subject : line;
        return longer.endsWith(TRUNCATED)
                ? longer.substring(0, longer.length() - TRUNCATED.length()).strip() + "…"
                : longer;
    }

    /** One line per line of the mail without blank lines, as the clients show the first few lines of a description. */
    private static String description(List<String> lines) {
        List<String> kept = new ArrayList<>();
        for (String line : lines) {
            Matcher more = MORE.matcher(line);
            if (more.matches()) {
                kept.add(more.group(1).strip() + "…");
                break;
            }
            if (!line.isEmpty()) {
                kept.add(line);
            }
        }
        return String.join("\n", kept);
    }

    /** Skills are listed one per line as links, until the first line that is not a skill ("+16 more"). */
    private static List<String> skills(List<String> lines) {
        List<String> skills = new ArrayList<>();
        for (String line : lines) {
            Matcher skill = SKILL_LINE.matcher(line);
            if (!skill.matches()) {
                break;
            }
            skills.add(skill.group(1).strip());
        }
        return skills;
    }

    /** Upwork shows an unset budget as $0.00, which is left out rather than shown as free work. */
    private static Optional<Budget> budget(Matcher line) {
        Money minimum = Money.of(line.group(2).replace(",", ""), "USD");
        Money maximum = line.group(3) == null ? null : Money.of(line.group(3).replace(",", ""), "USD");
        if (!minimum.isPositive() && (maximum == null || !maximum.isPositive())) {
            return Optional.empty();
        }
        if (maximum != null && (!maximum.isPositive() || maximum.compareAmount(minimum) < 0)) {
            maximum = null;
        }
        BudgetType type = line.group(1).equals("Hourly") ? BudgetType.HOURLY : BudgetType.FIXED;
        return Optional.of(new Budget(type, minimum, maximum));
    }
}
