package com.showtime.security;

import com.showtime.user.Role;

/** The authenticated principal, rebuilt from the JWT on every request (no DB hit). */
public record AuthUser(Long id, String email, Role role) {
}
