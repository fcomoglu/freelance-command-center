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
     * @param smtp the SMTP server that receives mail for the inbound domain directly
     */
    public record Mail(
            @DefaultValue("inbound.localhost") String inboundDomain,
            @DefaultValue("") String webhookSecret,
            @DefaultValue("5MB") DataSize maxSize,
            @DefaultValue Smtp smtp) {}

    /**
     * @param enabled whether the server runs
     * @param port the port it listens on; 0 picks a free one
     * @param hostName the name it greets with, the host the inbound domain's MX record points to
     * @param maxConnections connections served at once; more are turned away until one closes
     */
    public record Smtp(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("2525") int port,
            @DefaultValue("localhost") String hostName,
            @DefaultValue("20") int maxConnections) {}
}
