package com.showtime.config;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed view of the "app.*" settings. */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Booking booking, Cors cors, Admin admin, String timezone, boolean seedDemoData,
                            String frontendUrl, Auth auth, Mail mail, Sms sms, Storage storage, Review review) {

    public record Jwt(String secret, long ttlMinutes) {}

    public record Booking(int holdMinutes, int maxSeats, int cancelCutoffHours, BigDecimal premiumMultiplier) {}

    public record Cors(List<String> allowedOrigins) {}

    public record Admin(String name, String email, String password) {}

    public record Auth(long refreshTtlDays, boolean cookieSecure, boolean requireVerifiedEmail,
                       long verifyTtlHours, long resetTtlMinutes) {}

    public record Mail(boolean enabled, String from) {}

    public record Sms(String url, String apiKey) {}

    public record Storage(String dir) {}

    public record Review(boolean requireWatched) {}
}
