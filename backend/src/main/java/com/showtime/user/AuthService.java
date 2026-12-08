package com.showtime.user;

import com.showtime.common.ApiException;
import com.showtime.config.AppProperties;
import com.showtime.security.JwtService;
import com.showtime.user.AuthDtos.AuthResponse;
import com.showtime.user.AuthDtos.AuthResult;
import com.showtime.user.AuthDtos.LoginRequest;
import com.showtime.user.AuthDtos.RegisterRequest;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    /** A just-rotated refresh token reused within this window is a race between tabs, not theft. */
    private static final Duration ROTATION_GRACE = Duration.ofSeconds(10);

    private final UserRepository users;
    private final AuthTokenRepository authTokens;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final AccountMailer mailer;
    private final AppProperties props;

    // ---------- sign up and sign in ----------

    @Transactional
    public AuthResult register(RegisterRequest r) {
        // Admins are never self-registered; they are bootstrapped from configuration.
        if (r.role() == Role.ADMIN) {
            throw ApiException.badRequest("Choose either a customer or a theater owner account");
        }
        String email = r.email().trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        User user = new User(r.name().trim(), email, encoder.encode(r.password()), r.role());
        user.setPhone(r.phone() == null || r.phone().isBlank() ? null : r.phone().trim());
        users.save(user);
        sendVerification(user);
        return issue(user);
    }

    @Transactional
    public AuthResult login(LoginRequest r) {
        User user = users.findByEmail(r.email().trim().toLowerCase())
                .filter(u -> encoder.matches(r.password(), u.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("Email or password is incorrect"));
        if (!user.isEnabled()) {
            throw ApiException.forbidden("This account has been disabled");
        }
        return issue(user);
    }

    @Transactional(readOnly = true)
    public UserDto me(Long userId) {
        return users.findById(userId).map(UserDto::from)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    // ---------- sessions: short access token + rotating refresh token ----------

    /**
     * Each refresh token works once. Presenting an already-used one means it was copied, so every session
     * of that user is revoked. noRollbackFor keeps that revocation even though we then throw.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResult refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw ApiException.unauthorized("Please log in");
        }
        RefreshToken token = refreshTokens.findByTokenHash(TokenUtil.sha256(rawToken))
                .orElseThrow(() -> ApiException.unauthorized("Please log in again"));
        Instant now = Instant.now();
        if (token.getRevokedAt() != null) {
            if (token.getRevokedAt().plus(ROTATION_GRACE).isBefore(now)) {
                refreshTokens.revokeAllForUser(token.getUser().getId(), now);
            }
            throw ApiException.unauthorized("Please log in again");
        }
        if (!token.getExpiresAt().isAfter(now)) {
            throw ApiException.unauthorized("Your session expired. Please log in again.");
        }
        User user = token.getUser();
        if (!user.isEnabled()) {
            throw ApiException.forbidden("This account has been disabled");
        }
        token.setRevokedAt(now);
        return issue(user);
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokens.findByTokenHash(TokenUtil.sha256(rawToken)).ifPresent(t -> {
            if (t.getRevokedAt() == null) {
                t.setRevokedAt(Instant.now());
            }
        });
    }

    // ---------- email verification ----------

    @Transactional
    public void verifyEmail(String rawToken) {
        AuthToken token = usableToken(rawToken, TokenType.EMAIL_VERIFY);
        token.setUsedAt(Instant.now());
        token.getUser().setEmailVerified(true);
    }

    @Transactional
    public void resendVerification(Long userId) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found"));
        if (user.isEmailVerified()) {
            throw ApiException.conflict("Your email is already verified");
        }
        sendVerification(user);
    }

    // ---------- password reset ----------

    /** Always succeeds from the caller's point of view, so it cannot be used to discover which emails exist. */
    @Transactional
    public void forgotPassword(String email) {
        users.findByEmail(email.trim().toLowerCase()).filter(User::isEnabled).ifPresent(user -> {
            Instant now = Instant.now();
            authTokens.invalidateOpen(user.getId(), TokenType.PASSWORD_RESET, now);
            String raw = TokenUtil.generate();
            authTokens.save(new AuthToken(user, TokenType.PASSWORD_RESET, TokenUtil.sha256(raw),
                    now.plus(Duration.ofMinutes(props.auth().resetTtlMinutes()))));
            mailer.sendPasswordReset(user, props.frontendUrl() + "/reset-password?token=" + raw);
        });
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        AuthToken token = usableToken(rawToken, TokenType.PASSWORD_RESET);
        Instant now = Instant.now();
        User user = token.getUser();
        token.setUsedAt(now);
        user.setPasswordHash(encoder.encode(newPassword));
        user.setEmailVerified(true);                       // they just proved they control the inbox
        refreshTokens.revokeAllForUser(user.getId(), now); // sign out every device
    }

    // ---------- helpers ----------

    private AuthToken usableToken(String rawToken, TokenType type) {
        AuthToken token = authTokens.findByTokenHashAndType(TokenUtil.sha256(rawToken == null ? "" : rawToken), type)
                .orElseThrow(() -> ApiException.badRequest("This link is not valid. Request a new one."));
        if (token.getUsedAt() != null || !token.getExpiresAt().isAfter(Instant.now())) {
            throw ApiException.badRequest("This link has expired or was already used. Request a new one.");
        }
        return token;
    }

    private void sendVerification(User user) {
        Instant now = Instant.now();
        authTokens.invalidateOpen(user.getId(), TokenType.EMAIL_VERIFY, now);
        String raw = TokenUtil.generate();
        authTokens.save(new AuthToken(user, TokenType.EMAIL_VERIFY, TokenUtil.sha256(raw),
                now.plus(Duration.ofHours(props.auth().verifyTtlHours()))));
        mailer.sendVerification(user, props.frontendUrl() + "/verify-email?token=" + raw);
    }

    private AuthResult issue(User user) {
        String raw = TokenUtil.generate();
        refreshTokens.save(new RefreshToken(user, TokenUtil.sha256(raw),
                Instant.now().plus(Duration.ofDays(props.auth().refreshTtlDays()))));
        return new AuthResult(new AuthResponse(jwt.issue(user), UserDto.from(user)), raw);
    }
}
