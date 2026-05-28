package com.apidesign.order.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(Security security, Cors cors, Clients clients) {

    public record Security(Jwt jwt) {}

    public record Jwt(
            String secret,
            int accessTokenExpiryMinutes,
            int refreshTokenExpiryDays) {}

    public record Cors(List<String> allowedOrigins) {}

    public record Clients(ClientCfg userService, ClientCfg productService) {}

    public record ClientCfg(String baseUrl) {}
}
