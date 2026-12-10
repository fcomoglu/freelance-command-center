package com.freelancecommandcenter.proposal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.freelancecommandcenter.ApiClient;
import com.freelancecommandcenter.FakeLanguageModel;
import com.freelancecommandcenter.IntegrationTest;
import com.freelancecommandcenter.JobDelivery;
import com.freelancecommandcenter.ai.api.Prompt;
import com.freelancecommandcenter.platform.api.JobListing;
import com.freelancecommandcenter.platform.api.JobListing.Budget;
import com.freelancecommandcenter.platform.api.JobListing.BudgetType;
import com.freelancecommandcenter.shared.money.Money;
import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** From the request through the background writer and the language model to the stored draft. */
@IntegrationTest
class ProposalDraftIT {

    private static final String ANSWER = """
            {"text": "You need a REST API in Spring Boot.", \
            "bid": {"type": "fixed", "amount": 600, "currency": "usd"}, "language": "EN"}""";

    @Autowired
    private ApiClient api;

    @Autowired
    private JobDelivery jobs;

    @Autowired
    private FakeLanguageModel model;

    @BeforeEach
    void answerEveryPrompt() {
        model.answerWith(ANSWER);
    }

    @Test
    void aRequestedDraftIsWrittenFromTheJobTheProfileAndTheNote() {
        HttpHeaders user = api.newSignedInUser();
        api.put("/api/v1/profile", Map.of("text", "Senior Java developer."), user);
        String job = deliverJob(user, "Spring Boot REST API");

        assertThat(api.get("/api/v1/proposal-drafts/availability", user).getBody())
                .containsEntry("available", true);
        ResponseEntity<Map<String, Object>> requested = api.post(
                "/api/v1/jobs/" + job + "/proposal-draft",
                Map.of("fullDescription", "", "note", "Mention my fintech work"),
                user);
        assertThat(requested.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(requested.getBody()).containsEntry("status", "pending").containsEntry("text", "");

        Map<String, Object> draft = awaitStatus(user, job, "ready");
        assertThat(draft)
                .containsEntry("text", "You need a REST API in Spring Boot.")
                .containsEntry("language", "en")
                .containsEntry("note", "Mention my fintech work")
                .containsEntry(
                        "suggestedBid",
                        Map.of("type", "fixed", "amount", Map.of("amount", "600.00", "currency", "USD")));

        Prompt<?> prompt = lastPrompt();
        assertThat(prompt.task()).isEqualTo("proposal-draft");
        assertThat(prompt.context()).contains("Senior Java developer.");
        assertThat(prompt.input())
                .contains("Title: Spring Boot REST API")
                .contains("Budget: Fixed price: 250–750 USD")
                .contains("Skills: Java, Spring Boot")
                .contains("possibly cut short")
                .contains("Mention my fintech work");
    }

    @Test
    void aPastedListingReplacesTheEmailTextAndTheDraftCanBeEdited() {
        HttpHeaders user = api.newSignedInUser();
        String job = deliverJob(user, "Laravel shop");

        api.post(
                "/api/v1/jobs/" + job + "/proposal-draft",
                Map.of("fullDescription", "The whole listing text.", "note", ""),
                user);
        awaitStatus(user, job, "ready");
        assertThat(lastPrompt().input())
                .contains("the full listing, pasted by the freelancer")
                .contains("The whole listing text.")
                .doesNotContain("<freelancer_note>");
        assertThat(lastPrompt().context()).contains("has not written a profile");

        ResponseEntity<Map<String, Object>> edited =
                api.put("/api/v1/jobs/" + job + "/proposal-draft/text", Map.of("text", " My own words. "), user);
        assertThat(edited.getBody()).containsEntry("text", "My own words.").containsEntry("status", "ready");
    }

    @Test
    void aFailedCallIsReportedOnTheDraftAndTheNextRequestStartsOver() {
        HttpHeaders user = api.newSignedInUser();
        String job = deliverJob(user, "Symfony upgrade");
        model.failWith("ai.declined");

        api.post("/api/v1/jobs/" + job + "/proposal-draft", Map.of("fullDescription", "", "note", ""), user);
        assertThat(awaitStatus(user, job, "failed")).containsEntry("failure", "ai.declined");

        model.answerWith(ANSWER);
        api.post("/api/v1/jobs/" + job + "/proposal-draft", Map.of("fullDescription", "", "note", ""), user);
        assertThat(awaitStatus(user, job, "ready")).containsEntry("failure", null);
    }

    @Test
    void draftsBelongToTheJobsWorkspaceAndNeedAModel() {
        HttpHeaders user = api.newSignedInUser();
        HttpHeaders other = api.newSignedInUser();
        String job = deliverJob(user, "Private job");

        assertThat(api.get("/api/v1/jobs/" + job, other).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        ResponseEntity<Map<String, Object>> foreign =
                api.post("/api/v1/jobs/" + job + "/proposal-draft", Map.of("fullDescription", "", "note", ""), other);
        assertThat(foreign.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(foreign.getBody()).containsEntry("code", "job.not_found");
        assertThat(api.get("/api/v1/jobs/" + job + "/proposal-draft", user).getBody())
                .containsEntry("code", "proposal.draft_not_found");

        model.setAvailable(false);
        assertThat(api.get("/api/v1/proposal-drafts/availability", user).getBody())
                .containsEntry("available", false);
        ResponseEntity<Map<String, Object>> unavailable =
                api.post("/api/v1/jobs/" + job + "/proposal-draft", Map.of("fullDescription", "", "note", ""), user);
        assertThat(unavailable.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(unavailable.getBody()).containsEntry("code", "ai.unavailable");
    }

    private String deliverJob(HttpHeaders user, String title) {
        Instant now = Instant.now();
        jobs.deliver(
                api.workspaceOf(user),
                new JobListing(
                        PlatformCode.FREELANCER,
                        UUID.randomUUID().toString(),
                        title,
                        "Build a REST API ...",
                        URI.create("https://www.freelancer.com/projects/" + UUID.randomUUID()),
                        new Budget(BudgetType.FIXED, Money.of("250", "USD"), Money.of("750", "USD")),
                        List.of("Java", "Spring Boot"),
                        null,
                        null,
                        now,
                        now));
        return await().atMost(Duration.ofSeconds(10)).until(() -> firstJobId(user), id -> id != null);
    }

    @SuppressWarnings("unchecked")
    private String firstJobId(HttpHeaders user) {
        List<Map<String, Object>> items = (List<Map<String, Object>>)
                api.get("/api/v1/jobs", user).getBody().get("items");
        return items.isEmpty() ? null : (String) items.getFirst().get("id");
    }

    private Map<String, Object> awaitStatus(HttpHeaders user, String job, String status) {
        return await().atMost(Duration.ofSeconds(10))
                .until(
                        () -> api.get("/api/v1/jobs/" + job + "/proposal-draft", user)
                                .getBody(),
                        draft -> status.equals(draft.get("status")));
    }

    private Prompt<?> lastPrompt() {
        return model.prompts().getLast();
    }
}
