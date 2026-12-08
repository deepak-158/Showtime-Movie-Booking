package com.showtime.security;

import static org.junit.jupiter.api.Assertions.*;

import com.showtime.config.AppProperties;
import com.showtime.user.Role;
import com.showtime.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class JwtServiceTest {

    private JwtService service(String secret) {
        var props = new AppProperties(new AppProperties.Jwt(secret, 15), null, null, null, "Asia/Kolkata", false,
                "http://localhost:5173", null, null, null, null, null);
        return new JwtService(props);
    }

    @Test
    void roundTripsIdentityAndRole() {
        JwtService jwt = service("a-test-secret-that-is-at-least-32-bytes-long");
        User u = new User("Asha", "asha@example.com", "hash", Role.THEATER_OWNER);
        ReflectionTestUtils.setField(u, "id", 7L);

        AuthUser parsed = jwt.parse(jwt.issue(u)).orElseThrow();

        assertEquals(7L, parsed.id());
        assertEquals("asha@example.com", parsed.email());
        assertEquals(Role.THEATER_OWNER, parsed.role());
    }

    @Test
    void rejectsTokensSignedWithAnotherKey() {
        User u = new User("Asha", "asha@example.com", "hash", Role.USER);
        ReflectionTestUtils.setField(u, "id", 1L);
        String token = service("a-test-secret-that-is-at-least-32-bytes-long").issue(u);

        assertTrue(service("another-secret-that-is-also-32-bytes-or-more").parse(token).isEmpty());
        assertTrue(service("a-test-secret-that-is-at-least-32-bytes-long").parse("garbage").isEmpty());
    }
}
