package com.freelancecommandcenter.platform.domain;

import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Which platform a notification e-mail comes from, by the domain of its sender address. */
public final class MailSenders {

    private final Map<String, PlatformCode> platformsByDomain = new HashMap<>();

    /**
     * @param domains the domains each platform sends from; a domain stands for its subdomains too
     * @throws IllegalArgumentException when a domain is blank or belongs to two platforms
     */
    public MailSenders(Map<PlatformCode, List<String>> domains) {
        domains.forEach((platform, platformDomains) -> {
            for (String domain : platformDomains) {
                String normalized = normalize(domain);
                if (normalized.isEmpty()) {
                    throw new IllegalArgumentException("Blank sender domain of " + platform);
                }
                PlatformCode other = platformsByDomain.putIfAbsent(normalized, platform);
                if (other != null && other != platform) {
                    throw new IllegalArgumentException(
                            normalized + " is a sender domain of both " + other + " and " + platform);
                }
            }
        });
    }

    /** The platform of the most specific domain that the sender's host belongs to. */
    public Optional<PlatformCode> platformOf(String senderAddress) {
        String address = normalize(senderAddress);
        int at = address.lastIndexOf('@');
        if (at < 0) {
            return Optional.empty();
        }
        String domain = address.substring(at + 1);
        while (!domain.isEmpty()) {
            PlatformCode platform = platformsByDomain.get(domain);
            if (platform != null) {
                return Optional.of(platform);
            }
            int dot = domain.indexOf('.');
            domain = dot < 0 ? "" : domain.substring(dot + 1);
        }
        return Optional.empty();
    }

    private static String normalize(String value) {
        return value.strip().toLowerCase(Locale.ROOT);
    }
}
