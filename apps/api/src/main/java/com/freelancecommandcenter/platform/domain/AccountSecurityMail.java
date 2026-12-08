package com.freelancecommandcenter.platform.domain;

import java.util.regex.Pattern;

/**
 * Recognizes account security mails by their subject: password resets, sign-ins from a new device, verification
 * codes, card authentication. Such a mail can carry a link or code that gives access to the user's account, so it is
 * never stored or shown, even when it arrives with the platform mails the user forwards.
 */
public final class AccountSecurityMail {

    private static final Pattern SUBJECT = Pattern.compile(
            "(?iU)\\b(password|passcode|security (question|code|alert)|verification code|one[- ]time (code|password)"
                    + "|two[- ]factor|2fa|sign[- ]?in|signed in|log[- ]?in|logged in|new device|unknown device"
                    + "|unfamiliar (device|location)|authenticat\\w*|şifre\\w*|parola\\w*|doğrulama kodu"
                    + "|giriş yapıldı|oturum açıldı|güvenlik)\\b");

    private AccountSecurityMail() {}

    /** Whether the mail looks like an account security mail; meant for mails no platform parser understands. */
    public static boolean matches(MailMessage mail) {
        return SUBJECT.matcher(mail.subject()).find();
    }
}
