package com.showtime.notification;

import com.showtime.config.AppProperties;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Posts {"to": "...", "message": "..."} to the SMS gateway configured in app.sms.url
 * (adapt the body in one place for MSG91, Twilio, Fast2SMS and similar). With no URL it logs instead.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsService {

    private final AppProperties props;
    private final RestClient http = RestClient.create();

    @Async
    public void send(String phone, String message) {
        if (phone == null || phone.isBlank()) {
            return;
        }
        String url = props.sms().url();
        if (url == null || url.isBlank()) {
            log.info("[sms disabled] To: {} Message: {}", phone, message);
            return;
        }
        try {
            http.post().uri(url)
                    .header("Authorization", "Bearer " + props.sms().apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("to", phone, "message", message))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            log.error("Could not send SMS to {}: {}", phone, e.getMessage());
        }
    }
}
