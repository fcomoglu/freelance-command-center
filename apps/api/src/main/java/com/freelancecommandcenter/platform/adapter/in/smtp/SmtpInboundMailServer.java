package com.freelancecommandcenter.platform.adapter.in.smtp;

import com.freelancecommandcenter.platform.application.PlatformProperties;
import com.freelancecommandcenter.platform.application.ReceiveMailUseCase;
import com.freelancecommandcenter.platform.application.ReceiveMailUseCase.Outcome;
import com.freelancecommandcenter.platform.application.port.out.MailReader.UnreadableMailException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import org.subethamail.smtp.MessageContext;
import org.subethamail.smtp.MessageHandler;
import org.subethamail.smtp.RejectException;
import org.subethamail.smtp.server.SMTPServer;

/**
 * Receives forwarded platform e-mails for the inbound domain over SMTP, without a mail routing service in between
 * (ADR 0019). It applies no SPF, DKIM or DMARC policy: a forwarded mail fails them by nature, and the secret inbox
 * address already decides who may deliver. Mail to an address no workspace has is refused at RCPT, before its data
 * is sent.
 */
@Component
@ConditionalOnBooleanProperty("fcc.platform.mail.smtp.enabled")
class SmtpInboundMailServer implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(SmtpInboundMailServer.class);

    /** A forwarding rule sends a mail to one inbox; more recipients are not worth reading the data for. */
    private static final int MAX_RECIPIENTS = 5;

    private static final int CONNECTION_TIMEOUT_SECONDS = 60;

    private final ReceiveMailUseCase receiver;
    private final SMTPServer server;
    private final int maxSize;
    private volatile boolean running;

    SmtpInboundMailServer(ReceiveMailUseCase receiver, PlatformProperties properties) {
        this.receiver = receiver;
        PlatformProperties.Mail mail = properties.mail();
        this.maxSize = Math.toIntExact(mail.maxSize().toBytes());
        this.server = SMTPServer.port(mail.smtp().port())
                .hostName(mail.smtp().hostName())
                .softwareName("Freelance Command Center")
                .maxConnections(mail.smtp().maxConnections())
                .maxRecipients(MAX_RECIPIENTS)
                .maxMessageSize(maxSize)
                .connectionTimeout(CONNECTION_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .messageHandlerFactory(this::delivery)
                .build();
    }

    /** The port the server listens on, also when the settings let it pick one. */
    int port() {
        return server.getPortAllocated();
    }

    @Override
    public void start() {
        server.start();
        running = true;
        log.info("Receiving inbound mail over SMTP on port {}", port());
    }

    @Override
    public void stop() {
        server.stop();
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private MessageHandler delivery(MessageContext context) {
        return new Delivery();
    }

    /** One SMTP transaction: the accepted recipients, then the data. */
    private final class Delivery implements MessageHandler {

        private final List<String> recipients = new ArrayList<>();

        @Override
        public void from(String sender) {
            // The envelope sender is the forwarding mailbox; the platform is read from the message's From header.
        }

        @Override
        public void recipient(String recipient) throws RejectException {
            if (!receiver.accepts(recipient)) {
                throw new RejectException(550, "5.1.1 No such mailbox");
            }
            recipients.add(recipient);
        }

        /**
         * A mail that cannot be stored now is answered with a temporary failure, so the forwarding server tries
         * again later instead of dropping it.
         */
        @Override
        public String data(InputStream data) throws RejectException, IOException {
            byte[] raw = data.readNBytes(maxSize + 1);
            if (raw.length > maxSize) {
                throw new RejectException(552, "5.3.4 Message too big");
            }
            for (String recipient : recipients) {
                try {
                    Outcome outcome = receiver.receive(recipient, raw);
                    log.info("Received a mail over SMTP: {}", outcome);
                } catch (UnreadableMailException unreadable) {
                    throw new RejectException(554, "5.6.0 Not a MIME message");
                } catch (RuntimeException failure) {
                    log.warn("Could not receive a mail over SMTP", failure);
                    throw new RejectException(451, "4.3.0 Try again later");
                }
            }
            return null;
        }

        @Override
        public void done() {
            // Nothing is held between transactions.
        }
    }
}
