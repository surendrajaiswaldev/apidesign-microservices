package com.apidesign.product.security;

import com.apidesign.product.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/**
 * Product-service's JWT validator. Generation methods are included to allow integration tests
 * to mint tokens via a real bean. Production code path uses {@link #parse(String)} only.
 */
@Service
public class JwtService {

    private final AppProperties props;
    private final SecretKey signingKey;

    public JwtService(AppProperties props) {
        this.props = props;
        byte[] secretBytes = props.security().jwt().secret().getBytes(StandardCharsets.UTF_8);
        this.signingKey = Keys.hmacShaKeyFor(secretBytes);
    }

    public Jws<Claims> parse(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token);
    }

    public String generateAccessTokenForTest(Long credentialId, String email, List<String> roles) {
        Instant now = Instant.now();
        Instant exp = now.plus(Duration.ofMinutes(
                Math.max(1, props.security().jwt().accessTokenExpiryMinutes())));
        return Jwts.builder()
                .subject(String.valueOf(credentialId))
                .claim("email", email)
                .claim("roles", roles)
                .claim("type", "access")
                .issuedAt(Date.from(now))
                .expiration(Date.from(exp))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }
}
