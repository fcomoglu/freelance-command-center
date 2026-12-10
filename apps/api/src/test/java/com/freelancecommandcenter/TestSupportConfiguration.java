package com.freelancecommandcenter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.springframework.transaction.PlatformTransactionManager;

/** Test helpers bound to the running application and its containers. */
@TestConfiguration(proxyBeanMethods = false)
class TestSupportConfiguration {

    @Bean
    @Lazy
    ApiClient apiClient(Environment environment) {
        return new ApiClient("http://localhost:" + environment.getRequiredProperty("local.server.port"));
    }

    /** A free port for the SMTP server, chosen before the context starts, so tests know where to deliver. */
    @Bean
    static DynamicPropertyRegistrar smtpPort() {
        int port = freePort();
        return registry -> registry.add("fcc.platform.mail.smtp.port", () -> port);
    }

    @Bean
    @Lazy
    MailDelivery mailDelivery(Environment environment) {
        return new MailDelivery(environment.getRequiredProperty("fcc.platform.mail.smtp.port", Integer.class));
    }

    @Bean
    JobDelivery jobDelivery(ApplicationEventPublisher events, PlatformTransactionManager transactions) {
        return new JobDelivery(events, transactions);
    }

    @Bean
    FakeMailParser fakeMailParser() {
        return new FakeMailParser();
    }

    /** Replaces the Expo Push Service client. */
    @Bean
    @Primary
    FakePushSender fakePushSender() {
        return new FakePushSender();
    }

    /** Replaces Claude. */
    @Bean
    @Primary
    FakeLanguageModel fakeLanguageModel() {
        return new FakeLanguageModel();
    }

    /** Replaces the key check with Anthropic. */
    @Bean
    @Primary
    FakeKeyVerifier fakeKeyVerifier() {
        return new FakeKeyVerifier();
    }

    @Bean
    Mailbox mailbox(MailpitContainer mailpit) {
        return new Mailbox(mailpit.apiUrl());
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
