package com.freelancecommandcenter.platform.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AccountSecurityMailTest {

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Reset your Freelancer.com password",
                "An unknown device or browser has been used to access your account",
                "A security question has been added or changed to your account",
                "Complete your Credit Card Authentication",
                "Your verification code is 123456",
                "New sign-in to your account",
                "Şifre sıfırlama talebiniz",
                "Hesabınıza yeni bir cihazdan giriş yapıldı",
                "Doğrulama kodu: 4821"
            })
    void recognizesAccountSecurityMails(String subject) {
        assertThat(AccountSecurityMail.matches(mail(subject))).isTrue();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Furkan, these PHP and HTML projects might interest you",
                "You have a new message from Sam",
                "Your receipt for deposit on Freelancer #190641746",
                "Congratulations! Your project has been approved.",
                "Yeni alıcı isteği"
            })
    void leavesOtherMailsAlone(String subject) {
        assertThat(AccountSecurityMail.matches(mail(subject))).isFalse();
    }

    @Test
    void readsOnlyTheSubject() {
        MailMessage mail = new MailMessage(
                Optional.empty(),
                "team@arc.dev",
                "Your profile was viewed",
                Optional.empty(),
                Optional.of("Forgot your password? Reset it here."),
                Optional.empty());

        assertThat(AccountSecurityMail.matches(mail)).isFalse();
    }

    private static MailMessage mail(String subject) {
        return new MailMessage(
                Optional.empty(), "noreply@example.com", subject, Optional.empty(), Optional.empty(), Optional.empty());
    }
}
