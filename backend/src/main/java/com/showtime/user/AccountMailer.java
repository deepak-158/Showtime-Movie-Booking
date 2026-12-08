package com.showtime.user;

import com.showtime.notification.MailService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/** Builds the account emails (verification and password reset). */
@Component
@RequiredArgsConstructor
public class AccountMailer {

    private final MailService mail;

    public void sendVerification(User user, String link) {
        send(user, "Confirm your email for Showtime",
                "Thanks for joining Showtime. Confirm your email address to start booking.",
                "Confirm email", link, "This link works for 48 hours.");
    }

    public void sendPasswordReset(User user, String link) {
        send(user, "Reset your Showtime password",
                "We received a request to reset your password.",
                "Choose a new password", link,
                "This link works for 30 minutes. If you did not ask for it, you can ignore this email.");
    }

    private void send(User user, String subject, String lead, String action, String link, String footer) {
        String name = HtmlUtils.htmlEscape(user.getName());
        String text = "Hi " + user.getName() + ",\n\n" + lead + "\n\n" + action + ": " + link + "\n\n" + footer + "\n";
        String html = """
                <div style="font-family:Segoe UI,Arial,sans-serif;max-width:480px;margin:auto;color:#14183a">
                  <h2 style="margin:0 0 12px">Hi %s,</h2>
                  <p>%s</p>
                  <p><a href="%s" style="display:inline-block;background:#ffb81c;color:#3a2700;padding:12px 20px;border-radius:10px;text-decoration:none;font-weight:600">%s</a></p>
                  <p style="color:#6b7094;font-size:14px">%s</p>
                </div>
                """.formatted(name, HtmlUtils.htmlEscape(lead), HtmlUtils.htmlEscape(link), action, HtmlUtils.htmlEscape(footer));
        mail.send(MailService.Message.of(user.getEmail(), subject, text, html));
    }
}
