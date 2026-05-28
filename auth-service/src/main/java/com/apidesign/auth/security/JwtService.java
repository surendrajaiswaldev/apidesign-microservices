package com.apidesign.auth.security;

import com.apidesign.auth.config.AppProperties;
import com.apidesign.auth.entity.Credential;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final AppProperties props;
    private final SecretKey signingKey;
    private final SecureRandom random = new SecureRandom();

    public JwtService(AppProperties props) {
        this.props = props;
        byte[] secretBytes = props.security().jwt().secret().getBytes(StandardCharsets.UTF_8);
        this.signingKey = Keys.hmacShaKeyFor(secretBytes);
    }

    public String generateAccessToken(Credential c) {
        Instant now = Instant.now();
        Instant exp = now.plus(Duration.ofMinutes(props.security().jwt().accessTokenExpiryMinutes()));
        List<String> roles = Arrays.stream(c.getRoles().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        return Jwts.builder()
                .subject(String.valueOf(c.getId()))
                .claim("email", c.getEmail())
                .claim("roles", roles)
                .claim("type", "access")
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public String generateRefreshToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hashToken(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public Jws<Claims> parse(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token);
    }

    public long accessTokenExpirySeconds() {
        return Duration.ofMinutes(props.security().jwt().accessTokenExpiryMinutes()).toSeconds();
    }

    public Duration refreshTokenLifetime() {
        return Duration.ofDays(props.security().jwt().refreshTokenExpiryDays());
    }
}
