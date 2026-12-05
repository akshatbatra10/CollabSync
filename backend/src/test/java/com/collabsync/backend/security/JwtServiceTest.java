package com.collabsync.backend.security;

import com.collabsync.backend.config.AppProperties;
import com.collabsync.backend.domain.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String SECRET = Base64.getEncoder()
            .encodeToString("an-unguessable-test-secret-that-is-32b+".getBytes());
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private static JwtService serviceAt(Instant now, String secret) {
        var props = new AppProperties(new AppProperties.Jwt(secret, Duration.ofHours(1).toMillis()),
                null, null, null);
        return new JwtService(props, Clock.fixed(now, ZoneOffset.UTC));
    }

    private static User user() {
        User user = new User("alice", "alice@example.com", "Alice", "hash");
        ReflectionTestUtils.setField(user, "id", 42L);
        return user;
    }

    @Test
    void issuedTokenVerifiesToTheSameUser() {
        JwtService jwt = serviceAt(NOW, SECRET);
        assertThat(jwt.verify(jwt.issue(user()))).contains(new AuthUser(42L, "alice"));
    }

    @Test
    void expiredTokenIsRejected() {
        String token = serviceAt(NOW, SECRET).issue(user());
        assertThat(serviceAt(NOW.plus(Duration.ofHours(2)), SECRET).verify(token)).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        String otherSecret = Base64.getEncoder().encodeToString("a-completely-different-secret-key-32b".getBytes());
        String token = serviceAt(NOW, otherSecret).issue(user());
        assertThat(serviceAt(NOW, SECRET).verify(token)).isEmpty();
    }

    @Test
    void garbageIsRejected() {
        assertThat(serviceAt(NOW, SECRET).verify("not-a-jwt")).isEmpty();
    }
}
