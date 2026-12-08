package com.showtime.user;

import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Housekeeping: drop tokens a week after they expired. */
@Slf4j
@Component
@RequiredArgsConstructor
public class TokenCleanupJob {

    private final AuthTokenRepository authTokens;
    private final RefreshTokenRepository refreshTokens;

    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public void purge() {
        Instant cutoff = Instant.now().minus(Duration.ofDays(7));
        int a = authTokens.deleteExpired(cutoff);
        int r = refreshTokens.deleteExpired(cutoff);
        if (a + r > 0) {
            log.info("Purged {} email/reset tokens and {} refresh tokens", a, r);
        }
    }
}
