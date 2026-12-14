package com.tripnest.auth;

public record RegisterRequest(
        String fullName,
        String email,
        String password
) {
}