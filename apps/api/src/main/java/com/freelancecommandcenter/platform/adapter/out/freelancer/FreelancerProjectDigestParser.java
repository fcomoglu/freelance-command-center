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
 * interest you") from its plain-text part, which comes in one of two layouts:
 *
 * <ul>
 *   <li>Freelancer's own, kept by mailboxes that forward the mail unchanged: a block of lines per project with the
 *       title, {@code Budget:}, {@code Skills:}, {@code Description:} with the start of the description, and the
 *       project's path.
 *   <li>The one Outlook renders from the HTML part when it redirects the mail: a project is its linked title, the
 *       start of the description, {@code Skills:} separated by {@code |}, the budget and a "Bid now" link.
 * </ul>
 *
 * Contests in the digest are skipped: they are not projects one bids on. A project has the same ID in both layouts.
 */
@Component
class FreelancerProjectDigestParser implements PlatformMailParser {

    private static final Pattern SUBJECT = Pattern.compile("(?i).*\\bmight interest you\\s*");
    private static final URI SITE = URI.create("https://www.freelancer.com");
    private static final String PROJECT_PATH = "/projects/";

    private static final Pattern HEADING_RULE = Pattern.compile("=+");
    private static final String PROJECTS = "Projects";
    private static final Pattern BLANK_LINES = Pattern.compile("\n(?:[ \t]*\n)+");

    private static final Pattern RENDERED_PROJECTS = Pattern.compile("PROJECT DESCRIPTION\\s+BUDGET");
    private static final Pattern RENDERED_CONTESTS = Pattern.compile("CONTEST DESCRIPTION\\s+PRIZE");
    /** A linked title: {@code Title<https://www.freelancer.com/projects/...>}, maybe followed by tags such as NDA. */
    private static final Pattern RENDERED_TITLE =
            Pattern.compile("(.+?)<https?://(?:www\\.)?freelancer\\.com(/projects/[^>]+)>.*");

    private static final Pattern RENDERED_LINK = Pattern.compile("\\s*<https?://[^>]*>");
    private static final String SEE_MORE = " See more";
    private static final String BID_NOW = "Bid now";

    /** {@code $15 - $25 USD/hr}, {@code $250 - $750 USD} or a single amount; the symbol is ignored for the code. */
    private static final Pattern BUDGET = Pattern.compile(
            "[^\\d]*?([\\d,]+(?:\\.\\d+)?)(?:\\s*-\\s*[^\\d]*?([\\d,]+(?:\\.\\d+)?))?\\s+([A-Z]{3})\\s*(/hr)?");

    /** Freelancer cuts the description and marks the cut with " ...". */
    private static final String CUT = " ...";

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
        List<String> lines = Arrays.stream(mail.text()
                        .get()
                        .replace("\r\n", "\n")
                        .replace('\r', '\n')
                        .split("\n"))
                .map(String::strip)
                .toList();
        return ownLayout(lines, sentAt).or(() -> renderedLayout(lines, sentAt)).map(ParsedMail::ofJobs);
    }

    /** Sections are headings between rules of {@code =}; blank lines separate the projects. */
    private static Optional<List<JobListing>> ownLayout(List<String> lines, Instant sentAt) {
        List<JobListing> jobs = new ArrayList<>();
        boolean digest = false;
        String section = "";
        for (String block : BLANK_LINES.split(String.join("\n", lines))) {
            List<String> blockLines = block.strip().lines().toList();
            if (isHeading(blockLines)) {
                section = blockLines.get(1);
                digest = true;
            } else if (section.equals(PROJECTS)) {
                ownProject(blockLines, sentAt).ifPresent(jobs::add);
            }
        }
        return digest ? Optional.of(jobs) : Optional.empty();
    }

    private static boolean isHeading(List<String> lines) {
        return lines.size() == 3
                && HEADING_RULE.matcher(lines.get(0)).matches()
                && HEADING_RULE.matcher(lines.get(2)).matches();
    }

    /** A block that is not a whole project, such as the closing link to more jobs, is skipped. */
    private static Optional<JobListing> ownProject(List<String> lines, Instant sentAt) {
        String link = lines.getLast();
        int description = lines.indexOf("Description:");
        if (lines.size() < 3 || !link.startsWith(PROJECT_PATH) || description < 1) {
            return Optional.empty();
        }
        return job(
                link,
                lines.getFirst(),
                description(lines.subList(description + 1, lines.size() - 1)),
                field(lines, "Budget:").flatMap(FreelancerProjectDigestParser::budget),
                field(lines, "Skills:").map(value -> skills(value, ",")).orElse(List.of()),
                sentAt);
    }

    /** Sections start at their column headings; each project runs from its linked title to its "Bid now" link. */
    private static Optional<List<JobListing>> renderedLayout(List<String> lines, Instant sentAt) {
        int start = indexOf(lines, RENDERED_PROJECTS);
        int contests = indexOf(lines, RENDERED_CONTESTS);
        if (start < 0 && contests < 0) {
            return Optional.empty();
        }
        List<JobListing> jobs = new ArrayList<>();
        int end = contests < 0 ? lines.size() : contests;
        List<String> project = new ArrayList<>();
        for (String line : lines.subList(start < 0 ? end : start + 1, Math.max(end, start + 1))) {
            if (isRenderedTitle(line)) {
                project.clear();
            }
            project.add(line);
            if (line.startsWith(BID_NOW)) {
                renderedProject(project, sentAt).ifPresent(jobs::add);
                project.clear();
            }
        }
        return Optional.of(jobs);
    }

    /** The "See more" link at the end of a description and the "Bid now" link point to the project as well. */
    private static boolean isRenderedTitle(String line) {
        Matcher title = RENDERED_TITLE.matcher(line);
        return title.matches() && !line.startsWith(BID_NOW) && !title.group(1).endsWith(SEE_MORE);
    }

    private static Optional<JobListing> renderedProject(List<String> lines, Instant sentAt) {
        Matcher title = RENDERED_TITLE.matcher(lines.getFirst());
        int skills = indexOf(lines, Pattern.compile("Skills:.*"));
        if (!isRenderedTitle(lines.getFirst()) || !title.matches() || skills < 1) {
            return Optional.empty();
        }
        List<String> description = lines.subList(1, skills).stream()
                .map(line -> RENDERED_LINK.matcher(line).replaceAll(""))
                .map(line -> line.endsWith(SEE_MORE) ? line.substring(0, line.length() - SEE_MORE.length()) : line)
                .toList();
        Optional<Budget> budget = lines.subList(skills + 1, lines.size()).stream()
                .map(FreelancerProjectDigestParser::budget)
                .flatMap(Optional::stream)
                .findFirst();
        return job(
                title.group(2),
                title.group(1).strip(),
                description(description),
                budget,
                skills(lines.get(skills).substring("Skills:".length()), "\\|"),
                sentAt);
    }

    /** The project's ID is the last segment of its path, which both layouts share. */
    private static Optional<JobListing> job(
            String link, String title, String description, Optional<Budget> budget, List<String> skills, Instant at) {
        String path = link.split("[?#]", 2)[0];
        String slug = path.replaceFirst("/+$", "");
        slug = slug.substring(slug.lastIndexOf('/') + 1).replaceFirst("\\.html$", "");
        if (slug.isEmpty() || title.isEmpty()) {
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
                title,
                description,
                url,
                budget.orElse(null),
                skills,
                null,
                null,
                at,
                at));
    }

    private static int indexOf(List<String> lines, Pattern pattern) {
        for (int i = 0; i < lines.size(); i++) {
            if (pattern.matcher(lines.get(i)).matches()) {
                return i;
            }
        }
        return -1;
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

    private static List<String> skills(String value, String separator) {
        return Arrays.stream(value.split(separator))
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
