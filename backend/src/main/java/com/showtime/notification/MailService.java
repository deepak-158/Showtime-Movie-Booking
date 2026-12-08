package com.showtime.notification;

import com.showtime.config.AppProperties;
import jakarta.mail.internet.MimeMessage;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Sends email without ever failing the caller. With app.mail.enabled=false the message is written
 * to the log instead, which is enough to follow verification and reset links in development.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MailService {

    public record Message(String to, String subject, String text, String html, Map<String, byte[]> inlineImages) {
        public static Message of(String to, String subject, String text, String html) {
            return new Message(to, subject, text, html, Map.of());
        }
    }

    private final ObjectProvider<JavaMailSender> senderProvider;
    private final AppProperties props;

    @Async
    public void send(Message m) {
        JavaMailSender sender = senderProvider.getIfAvailable();
        if (!props.mail().enabled() || sender == null) {
            log.info("[email disabled] To: {}\nSubject: {}\n{}", m.to(), m.subject(), m.text());
            return;
        }
        try {
            MimeMessage mime = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
            helper.setFrom(props.mail().from());
            helper.setTo(m.to());
            helper.setSubject(m.subject());
            helper.setText(m.text(), m.html());
            for (var image : m.inlineImages().entrySet()) {
                helper.addInline(image.getKey(), new ByteArrayResource(image.getValue()), "image/png");
            }
            sender.send(mime);
        } catch (Exception e) {
            log.error("Could not send email to {} ({}). Body was:\n{}", m.to(), e.getMessage(), m.text());
        }
    }
}
