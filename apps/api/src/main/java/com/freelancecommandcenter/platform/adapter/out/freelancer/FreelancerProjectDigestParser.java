package com.freelancecommandcenter.platform.adapter.out.freelancer;

import com.freelancecommandcenter.platform.api.JobListing;
import com.freelancecommandcenter.platform.api.JobListing.Budget;
import com.freelancecommandcenter.platform.api.JobListing.BudgetType;
import com.freelancecommandcenter.platform.application.port.out.PlatformMailParser;
import com.freelancecommandcenter.platform.domain.MailMessage;
import com.freelancecommandcenter.shared.error.DomainException;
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
 * Reads Freelancer.com's digest of projects matching the user's skills ("..., these PHP and HTML projects might
 * interest you") from its plain-text part. Each project is a block of lines: title, {@code Budget:}, {@code Skills:},
 * {@code Description:} with the start of the description, and the project's path. Contests in the digest are skipped:
 * they are not projects one bids on.
 */
@Component
class FreelancerProjectDigestParser implements PlatformMailParser {

    private static final Pattern SUBJECT = Pattern.compile("(?i).*\\bmight interest you\\s*");
    private static final Pattern HEADING_RULE = Pattern.compile("=+");
    private static final String PROJECTS = "Projects";
    private static final String PROJECT_PATH = "/projects/";
    private static final Pattern BLANK_LINES = Pattern.compile("\n(?:[ \t]*\n)+");

    /** {@code $15 - $25 USD/hr}, {@code $250 - $750 USD} or a single amount; the symbol is ignored for the code. */
    private static final Pattern BUDGET = Pattern.compile(
            "[^\\d]*?([\\d,]+(?:\\.\\d+)?)(?:\\s*-\\s*[^\\d]*?([\\d,]+(?:\\.\\d+)?))?\\s+([A-Z]{3})\\s*(/hr)?");

    /** Freelancer cuts the description and marks the cut with " ...". */
    private static final String CUT = " ...";

    private static final URI SITE = URI.create("https://www.freelancer.com");

    @Override
    public PlatformCode platform() {
        return PlatformCode.FREELANCER;
    }

    @Override
    public Optional<ParsedMail> parse(MailMessage mail, Instant receivedAt) {
        if (!SUBJECT.matcher(mail.subject()).matches() || mail.text().isEmpty()) {
            return Optional.empty();
        }
        Instant sentAt = mail.sentAt().orElse(receivedAt);
        List<JobListing> jobs = new ArrayList<>();
        boolean digest = false;
        String section = "";
        String text = mail.text().get().replace("\r\n", "\n").replace('\r', '\n');
        for (String block : BLANK_LINES.split(text)) {
            List<String> lines =
                    Arrays.stream(block.strip().split("\n")).map(String::strip).toList();
            if (isHeading(lines)) {
                section = lines.get(1);
                digest = true;
            } else if (section.equals(PROJECTS)) {
                project(lines, sentAt).ifPresent(jobs::add);
            }
        }
        return digest ? Optional.of(ParsedMail.ofJobs(jobs)) : Optional.empty();
    }

    private static boolean isHeading(List<String> lines) {
        return lines.size() == 3
                && HEADING_RULE.matcher(lines.get(0)).matches()
                && HEADING_RULE.matcher(lines.get(2)).matches();
    }

    /** A block that is not a whole project, such as the closing link to more jobs, is skipped. */
    private static Optional<JobListing> project(List<String> lines, Instant sentAt) {
        String link = lines.getLast();
        int description = lines.indexOf("Description:");
        if (lines.size() < 3 || !link.startsWith(PROJECT_PATH) || description < 1) {
            return Optional.empty();
        }
        String path = link.split("[?#]", 2)[0];
        String slug = path.substring(path.lastIndexOf('/') + 1).replaceFirst("\\.html$", "");
        if (slug.isEmpty()) {
            return Optional.empty();
        }
        URI url;
        try {
            url = SITE.resolve(path);
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
        return Optional.of(new JobListing(
                PlatformCode.FREELANCER,
                slug,
                lines.getFirst(),
                description(lines.subList(description + 1, lines.size() - 1)),
                url,
                field(lines, "Budget:")
                        .flatMap(FreelancerProjectDigestParser::budget)
                        .orElse(null),
                field(lines, "Skills:")
                        .map(FreelancerProjectDigestParser::skills)
                        .orElse(List.of()),
                null,
                null,
                sentAt,
                sentAt));
    }

    private static Optional<String> field(List<String> lines, String label) {
        return lines.stream()
                .filter(line -> line.startsWith(label))
                .findFirst()
                .map(line -> line.substring(label.length()).strip());
    }

    private static String description(List<String> lines) {
        String text = String.join(" ", lines).strip();
        return text.endsWith(CUT)
                ? text.substring(0, text.length() - CUT.length()).strip() + "…"
                : text;
    }

    private static List<String> skills(String value) {
        return Arrays.stream(value.split(","))
                .map(String::strip)
                .filter(skill -> !skill.isEmpty())
                .toList();
    }

    /** A budget in a currency the application does not know, or an inverted range, is left out rather than guessed. */
    private static Optional<Budget> budget(String value) {
        Matcher matcher = BUDGET.matcher(value);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        try {
            String currency = matcher.group(3);
            Money minimum = Money.of(matcher.group(1).replace(",", ""), currency);
            Money maximum =
                    matcher.group(2) == null ? null : Money.of(matcher.group(2).replace(",", ""), currency);
            if (maximum != null && maximum.compareAmount(minimum) < 0) {
                return Optional.empty();
            }
            BudgetType type = matcher.group(4) == null ? BudgetType.FIXED : BudgetType.HOURLY;
            return Optional.of(new Budget(type, minimum, maximum));
        } catch (DomainException unknown) {
            return Optional.empty();
        }
    }
}
