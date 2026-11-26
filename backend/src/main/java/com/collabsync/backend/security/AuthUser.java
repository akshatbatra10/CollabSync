package com.collabsync.backend.security;

/** The authenticated caller, resolved from the JWT. Injected with {@code @AuthenticationPrincipal}. */
public record AuthUser(Long id, String username) {
}
