package com.freelancecommandcenter.platform.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * Settings of the platform module ({@code fcc.platform.*}).
 *
 * @param mail the inbound mail: the notification e-mails users forward
 */
@ConfigurationProperties("fcc.platform")
public record PlatformProperties(@DefaultValue Mail mail) {

    /**
     * @param inboundDomain the domain of the workspace inbox addresses
     * @param webhookSecret bearer token of the mail routing service that posts inbound mail; the webhook rejects
     *     every request while it is empty
     * @param maxSize larger mails are rejected
     */
    public record Mail(
            @DefaultValue("inbound.localhost") String inboundDomain,
            @DefaultValue("") String webhookSecret,
            @DefaultValue("5MB") DataSize maxSize) {}
}
