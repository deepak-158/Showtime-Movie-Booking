package com.showtime.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 150) String email,
            @Pattern(regexp = "^$|^\\+?[0-9]{10,15}$", message = "Enter 10 to 15 digits, with an optional + prefix") String phone,
            @NotBlank @Size(min = 8, max = 72, message = "Use 8 to 72 characters") String password,
            @NotNull Role role) {}

    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}

    public record ForgotPasswordRequest(@NotBlank @Email String email) {}

    public record ResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 8, max = 72, message = "Use 8 to 72 characters") String password) {}

    public record VerifyEmailRequest(@NotBlank String token) {}

    /** What the browser receives. The refresh token never appears here; it travels as an httpOnly cookie. */
    public record AuthResponse(String token, UserDto user) {}

    /** What the service returns to the controller. */
    public record AuthResult(AuthResponse body, String refreshToken) {}
}
