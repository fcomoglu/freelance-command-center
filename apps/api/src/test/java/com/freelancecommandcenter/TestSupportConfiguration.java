package com.freelancecommandcenter;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.transaction.PlatformTransactionManager;

/** Test helpers bound to the running application and its containers. */
@TestConfiguration(proxyBeanMethods = false)
class TestSupportConfiguration {

    @Bean
    @Lazy
    ApiClient apiClient(Environment environment) {
        return new ApiClient("http://localhost:" + environment.getRequiredProperty("local.server.port"));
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

    @Bean
    Mailbox mailbox(MailpitContainer mailpit) {
        return new Mailbox(mailpit.apiUrl());
    }
}
