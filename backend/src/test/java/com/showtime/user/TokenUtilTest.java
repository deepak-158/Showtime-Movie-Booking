package com.showtime.user;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TokenUtilTest {

    @Test
    void generatesUniqueUrlSafeTokens() {
        String a = TokenUtil.generate();
        String b = TokenUtil.generate();
        assertNotEquals(a, b);
        assertTrue(a.matches("[A-Za-z0-9_-]{43}"));
    }

    @Test
    void hashIsStableAndDoesNotRevealTheToken() {
        String token = "abc";
        assertEquals(TokenUtil.sha256(token), TokenUtil.sha256(token));
        assertEquals(64, TokenUtil.sha256(token).length());
        assertNotEquals(token, TokenUtil.sha256(token));
    }
}
