package com.freelancecommandcenter.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.freelancecommandcenter.ApiClient;
import com.freelancecommandcenter.FakeMailParser;
import com.freelancecommandcenter.FakePushSender;
import com.freelancecommandcenter.IntegrationTest;
import com.freelancecommandcenter.MailDelivery;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

/**
 * Forwarded platform e-mails: the inbox address, delivery over SMTP, the mail list and the private jobs read from the
 * mails.
 */
@IntegrationTest
class InboundMailIT {

    @Autowired
    private ApiClient api;

    @Autowired
    private FakePushSender push;

    @Autowired
    private MailDelivery mails;

    @Test
    void mailsForwardedToTheInboxAreListedNewestFirstOnceEach() {
        HttpHeaders user = api.newSignedInUser();
        String address = address(user);
        assertThat(address).matches("[a-z2-7]{20}@inbound\\.localhost");

        String bionluk = mail("Bionluk <noreply@bionluk.com>", "Yeni alıcı isteği", "<a-" + UUID.randomUUID() + ">");
        assertThat(deliver(address, bionluk)).isTrue();
        assertThat(deliver(address, bionluk)).isTrue();
        deliver(
                address.replace("@", "+tag@"),
                mail("Friend <friend@example.com>", "Hello", "<b-" + UUID.randomUUID() + ">"));

        List<Map<String, Object>> mails = items(api.get("/api/v1/inbound-mails", user));

        assertThat(mails).hasSize(2);
        assertThat(mails.get(0))
                .containsEntry("sender", "friend@example.com")
                .containsEntry("status", "unknown_sender")
                .containsEntry("platform", null);
        assertThat(mails.get(1))
                .containsEntry("platform", "bionluk")
                .containsEntry("sender", "noreply@bionluk.com")
                .containsEntry("subject", "Yeni alıcı isteği")
                .containsEntry("status", "unrecognized");
    }

    @Test
    void theInboxNamesThePlatformsItReadsAndTheDomainsTheySendFrom() {
        HttpHeaders user = api.newSignedInUser();

        Map<String, Object> inbox = api.get("/api/v1/mail-inbox", user).getBody();

        assertThat(inbox)
                .containsEntry(
                        "platforms",
                        List.of(
                                Map.of("platform", "freelancer", "senderDomains", List.of("freelancer.com")),
                                Map.of("platform", "upwork", "senderDomains", List.of("upwork.com")),
                                Map.of("platform", "fiverr", "senderDomains", List.of("fiverr.com")),
                                Map.of("platform", "bionluk", "senderDomains", List.of("bionluk.com")),
                                Map.of("platform", "arc_dev", "senderDomains", List.of("arc.dev"))));

        deliver(
                (String) inbox.get("address"),
                mail(
                        "Freelancer <noreply@freelancer.com>",
                        "These projects might interest you",
                        "<f-" + UUID.randomUUID() + ">"));

        List<Map<String, Object>> mails = items(api.get("/api/v1/inbound-mails", user));
        assertThat(mails).hasSize(1);
        assertThat(mails.getFirst()).containsEntry("platform", "freelancer").containsEntry("status", "unrecognized");
    }

    @Test
    void aJobInAForwardedMailReachesOnlyTheFeedAndPhonesOfTheWorkspaceThatForwardedIt() {
        HttpHeaders owner = api.newSignedInUser();
        HttpHeaders bystander = api.newSignedInUser();
        // A keyword no other test uses, so the job is told apart from everything else in the shared database.
        String keyword = "kw" + UUID.randomUUID().toString().replace("-", "");
        String title = "Need a " + keyword + " developer";
        String ownerPhone = alertOn(owner, keyword);
        String bystanderPhone = alertOn(bystander, keyword);
        String alert = alternativeMail(
                "Arc <jobs@arc.dev>",
                FakeMailParser.PREFIX + title,
                "<f-" + UUID.randomUUID() + ">",
                "Remote, 40 hours a week",
                "<p>Remote, 40 hours a week</p>");

        deliver(address(owner), alert);

        await().atMost(Duration.ofSeconds(10))
                .until(() -> push.sentTo(ownerPhone).size() == 1);
        assertThat(push.sentTo(ownerPhone).getFirst().body()).isEqualTo(title);
        assertThat(items(api.get("/api/v1/inbound-mails", owner)).getFirst()).containsEntry("status", "processed");
        assertThat(items(api.get("/api/v1/jobs?platform=arc_dev", owner)))
                .filteredOn(job -> title.equals(job.get("title")))
                .singleElement()
                .satisfies(job -> assertThat(job)
                        .containsEntry("description", "Remote, 40 hours a week")
                        .containsEntry("postedAt", "2026-11-20T09:00:00Z"));
        assertThat(titles(api.get("/api/v1/jobs?platform=arc_dev", bystander))).doesNotContain(title);
        assertThat(push.sentTo(bystanderPhone)).isEmpty();

        deliver(address(bystander), alert);

        await().atMost(Duration.ofSeconds(10))
                .until(() -> push.sentTo(bystanderPhone).size() == 1);
        assertThat(titles(api.get("/api/v1/jobs?platform=arc_dev", bystander))).containsOnlyOnce(title);
        assertThat(titles(api.get("/api/v1/jobs?platform=arc_dev", owner))).containsOnlyOnce(title);
        assertThat(push.sentTo(ownerPhone)).hasSize(1);
    }

    @Test
    void aRenewedAddressReplacesTheOldOne() {
        HttpHeaders user = api.newSignedInUser();
        String old = address(user);

        String renewed = (String)
                api.post("/api/v1/mail-inbox/renewal", Map.of(), user).getBody().get("address");

        assertThat(renewed).isNotEqualTo(old);
        assertThat(address(user)).isEqualTo(renewed);
        assertThat(deliver(old, mail("noreply@bionluk.com", "Lost", "<c-" + UUID.randomUUID() + ">")))
                .isFalse();
        assertThat(items(api.get("/api/v1/inbound-mails", user))).isEmpty();
    }

    @Test
    void aForwardedMailIsReceivedWhateverTheSendersMailPolicy() {
        HttpHeaders user = api.newSignedInUser();
        // Upwork publishes a reject DMARC policy, which a forwarded mail cannot pass.
        String upwork =
                mail("Upwork <upwork@email.upwork.com>", "You have a new message", "<u-" + UUID.randomUUID() + ">");

        assertThat(deliver(address(user), upwork)).isTrue();

        assertThat(items(api.get("/api/v1/inbound-mails", user)))
                .singleElement()
                .satisfies(mail -> assertThat(mail)
                        .containsEntry("platform", "upwork")
                        .containsEntry("sender", "upwork@email.upwork.com"));
    }

    @Test
    void mailToAnAddressNoWorkspaceHasIsRefused() {
        String unknown = "nobody" + UUID.randomUUID().toString().substring(0, 8) + "@inbound.localhost";

        assertThat(deliver(unknown, mail("noreply@bionluk.com", "Lost", "<n-" + UUID.randomUUID() + ">")))
                .isFalse();
    }

    /** Sets the user's job filter to {@code keyword} on Arc.dev and registers a phone; returns its push token. */
    private String alertOn(HttpHeaders user, String keyword) {
        api.put("/api/v1/job-filter", Map.of("keywords", List.of(keyword), "platforms", List.of("arc_dev")), user);
        String pushToken = "ExponentPushToken[" + UUID.randomUUID() + "]";
        api.post("/api/v1/devices", Map.of("pushToken", pushToken, "language", "en"), user);
        return pushToken;
    }

    private String address(HttpHeaders user) {
        return (String) api.get("/api/v1/mail-inbox", user).getBody().get("address");
    }

    private boolean deliver(String recipient, String mail) {
        return mails.deliver(recipient, mail);
    }

    private static String mail(String from, String subject, String messageId) {
        String encodedSubject =
                "=?UTF-8?B?" + Base64.getEncoder().encodeToString(subject.getBytes(StandardCharsets.UTF_8)) + "?=";
        return "From: " + from + "\r\n"
                + "To: someone@hotmail.com\r\n"
                + "Subject: " + encodedSubject + "\r\n"
                + "Date: Fri, 20 Nov 2026 12:00:00 +0300\r\n"
                + "Message-ID: " + messageId + "\r\n"
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: text/plain; charset=UTF-8\r\n"
                + "\r\n"
                + "Body\r\n";
    }

    private static String alternativeMail(String from, String subject, String messageId, String text, String html) {
        return "From: " + from + "\r\n"
                + "To: someone@hotmail.com\r\n"
                + "Subject: " + subject + "\r\n"
                + "Date: Fri, 20 Nov 2026 12:00:00 +0300\r\n"
                + "Message-ID: " + messageId + "\r\n"
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: multipart/alternative; boundary=\"b1\"\r\n"
                + "\r\n"
                + "--b1\r\n"
                + "Content-Type: text/plain; charset=UTF-8\r\n"
                + "\r\n"
                + text + "\r\n"
                + "--b1\r\n"
                + "Content-Type: text/html; charset=UTF-8\r\n"
                + "\r\n"
                + html + "\r\n"
                + "--b1--\r\n";
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> items(ResponseEntity<Map<String, Object>> response) {
        return (List<Map<String, Object>>) response.getBody().get("items");
    }

    private static List<Object> titles(ResponseEntity<Map<String, Object>> response) {
        return items(response).stream().map(item -> item.get("title")).toList();
    }
}
