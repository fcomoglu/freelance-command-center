package com.freelancecommandcenter.platform.adapter.in.smtp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.freelancecommandcenter.ApiClient;
import com.freelancecommandcenter.IntegrationTest;
import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

/** Forwarded platform e-mails delivered straight to the application's SMTP server. */
@IntegrationTest
class SmtpInboundMailIT {

    @Autowired
    private ApiClient api;

    @Autowired
    private SmtpInboundMailServer server;

    @Test
    void aForwardedMailIsReceivedWhateverTheSendersMailPolicy() throws MessagingException {
        HttpHeaders user = api.newSignedInUser();
        String messageId = "<smtp-" + UUID.randomUUID() + ">";

        send(address(user), upworkMail(messageId));

        List<Map<String, Object>> mails = items(api.get("/api/v1/inbound-mails", user));
        assertThat(mails)
                .singleElement()
                .satisfies(mail -> assertThat(mail)
                        .containsEntry("platform", "upwork")
                        .containsEntry("sender", "upwork@email.upwork.com")
                        .containsEntry("subject", "You have a new message"));
    }

    @Test
    void mailToAnAddressNoWorkspaceHasIsRefusedBeforeItsData() {
        String unknown = "nobody" + UUID.randomUUID().toString().substring(0, 8) + "@inbound.localhost";

        assertThatThrownBy(() -> send(unknown, upworkMail("<smtp-" + UUID.randomUUID() + ">")))
                .isInstanceOf(SendFailedException.class)
                .satisfies(failure -> assertThat(((SendFailedException) failure).getInvalidAddresses())
                        .extracting(Address::toString)
                        .containsExactly(unknown));
    }

    private void send(String recipient, String raw) throws MessagingException {
        Properties settings = new Properties();
        settings.put("mail.smtp.host", "localhost");
        settings.put("mail.smtp.port", String.valueOf(server.port()));
        Session session = Session.getInstance(settings);
        MimeMessage message = new MimeMessage(session, new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8))) {
            @Override
            protected void updateMessageID() {
                // Keeps the Message-ID of the forwarded mail.
            }
        };
        Transport.send(message, new Address[] {new InternetAddress(recipient)});
    }

    /** Upwork publishes a reject DMARC policy, which a forwarded mail cannot pass. */
    private static String upworkMail(String messageId) {
        return "From: Upwork <upwork@email.upwork.com>\r\n"
                + "To: someone@hotmail.com\r\n"
                + "Subject: You have a new message\r\n"
                + "Date: Tue, 08 Dec 2026 19:56:46 +0000\r\n"
                + "Message-ID: " + messageId + "\r\n"
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: text/plain; charset=UTF-8\r\n"
                + "\r\n"
                + "Sam sent you a message.\r\n";
    }

    private String address(HttpHeaders user) {
        return (String) api.get("/api/v1/mail-inbox", user).getBody().get("address");
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> items(ResponseEntity<Map<String, Object>> page) {
        return (List<Map<String, Object>>) page.getBody().get("items");
    }
}
