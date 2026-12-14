package com.tripnest.auth;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;

import com.tripnest.security.SecurityConfig;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class LoginController {

    private static final long TOKEN_LIFETIME_SECONDS = 3600;

    private final JdbcTemplate jdbcTemplate;
    private final JwtEncoder jwtEncoder;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final String dummyPasswordHash = passwordEncoder.encode("unused-login-password");

    public LoginController(JdbcTemplate jdbcTemplate, JwtEncoder jwtEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.jwtEncoder = jwtEncoder;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        String email = request.email() == null
                ? "" : request.email().strip().toLowerCase(Locale.ROOT);
        String password = request.password();

        if (email.isBlank() || email.length() > 255
                || password == null || password.isBlank()
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Enter a valid email and password."));
        }

        LoginUser user = jdbcTemplate.query(
                "SELECT id, password_hash FROM users WHERE email = ?",
                (row, rowNumber) -> new LoginUser(
                        row.getLong("id"), row.getString("password_hash")),
                email
        ).stream().findFirst().orElse(null);

        String storedHash = user == null ? dummyPasswordHash : user.passwordHash();
        boolean passwordMatches = passwordEncoder.matches(password, storedHash);

        if (user == null || !passwordMatches) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Invalid email or password."));
        }

        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecurityConfig.TOKEN_ISSUER)
                .subject(Long.toString(user.id()))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(TOKEN_LIFETIME_SECONDS))
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)).getTokenValue();

        return ResponseEntity.ok(
                new LoginResponse(token, "Bearer", TOKEN_LIFETIME_SECONDS));
    }

    @GetMapping("/me")
    public Map<String, Long> me(@AuthenticationPrincipal Jwt jwt) {
        return Map.of("userId", Long.parseLong(jwt.getSubject()));
    }

    public record LoginRequest(String email, String password) {
    }

    public record LoginResponse(String accessToken, String tokenType, long expiresIn) {
    }

    private record LoginUser(long id, String passwordHash) {
    }
}