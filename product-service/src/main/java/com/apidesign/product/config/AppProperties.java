package com.apidesign.product.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(Security security, Cors cors) {

    public record Security(Jwt jwt) {}

    public record Jwt(
            String secret,
            int accessTokenExpiryMinutes,
            int refreshTokenExpiryDays) {}

    public record Cors(List<String> allowedOrigins) {}
}
