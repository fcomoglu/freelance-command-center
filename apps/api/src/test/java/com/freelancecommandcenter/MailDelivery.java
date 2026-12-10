package com.freelancecommandcenter;

import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/** Delivers forwarded mails to the application's SMTP server, as a user's mailbox does. */
public class MailDelivery {

    private final Session session;

    MailDelivery(int port) {
        Properties settings = new Properties();
        settings.put("mail.smtp.host", "localhost");
        settings.put("mail.smtp.port", String.valueOf(port));
        this.session = Session.getInstance(settings);
    }

    /**
     * Sends the raw message to {@code recipient}, keeping its headers.
     *
     * @return false when the server refuses the recipient
     */
    public boolean deliver(String recipient, String raw) {
        try {
            MimeMessage message =
                    new MimeMessage(session, new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8))) {
                        @Override
                        protected void updateMessageID() {
                            // Keeps the Message-ID of the forwarded mail.
                        }
                    };
            Transport.send(message, new Address[] {new InternetAddress(recipient)});
            return true;
        } catch (SendFailedException refused) {
            return false;
        } catch (MessagingException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
