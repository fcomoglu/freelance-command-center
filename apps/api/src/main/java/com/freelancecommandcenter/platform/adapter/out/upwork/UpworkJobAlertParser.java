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
import org.springframework.stereotype.Component;

/**
 * Reads Upwork's job alert ("New job alert: <title>", sent to Freelancer Plus members) from its plain-text part: the
 * title line with the job's link, the budget line ({@code Hourly: $10.00 - $60.00 · ...} or {@code Fixed: $500.00 ·
 * ...}), the start of the description up to "... more", and the skills.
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

    @Override
    public PlatformCode platform() {
        return PlatformCode.UPWORK;
    }

    @Override
    public Optional<ParsedMail> parse(MailMessage mail, Instant receivedAt) {
        if (!mail.subject().startsWith(SUBJECT_PREFIX) || mail.text().isEmpty()) {
            return Optional.empty();
        }
        List<String> lines =
                Arrays.stream(mail.text().get().split("\\R")).map(String::strip).toList();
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
        Instant sentAt = mail.sentAt().orElse(receivedAt);
        List<String> rest = lines.subList(titleIndex + 1, lines.size());
        Optional<Matcher> budgetLine =
                rest.stream().map(BUDGET_LINE::matcher).filter(Matcher::matches).findFirst();
        int skills = rest.indexOf("Skills:");
        int descriptionStart =
                budgetLine.map(line -> rest.indexOf(line.group()) + 1).orElse(0);
        return Optional.of(ParsedMail.ofJobs(List.of(new JobListing(
                PlatformCode.UPWORK,
                title.group(3),
                title(title.group(1), mail.subject().substring(SUBJECT_PREFIX.length())),
                description(rest.subList(descriptionStart, skills < descriptionStart ? rest.size() : skills)),
                URI.create(title.group(2)),
                budgetLine.flatMap(UpworkJobAlertParser::budget).orElse(null),
                skills < 0 ? List.of() : skills(rest.subList(skills + 1, rest.size())),
                null,
                null,
                sentAt,
                sentAt))));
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
