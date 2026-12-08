package com.showtime.user;

public record UserDto(Long id, String name, String email, String phone, Role role, boolean enabled,
                      boolean emailVerified) {
    public static UserDto from(User u) {
        return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getPhone(), u.getRole(), u.isEnabled(),
                u.isEmailVerified());
    }
}
