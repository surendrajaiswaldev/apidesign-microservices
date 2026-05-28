package com.apidesign.order.client;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import reactor.core.publisher.Mono;

/**
 * Pulls the bearer token out of the current Reactor security context (set by
 * {@link com.apidesign.order.security.JwtAuthenticationFilter}) and propagates it as an
 * {@code Authorization: Bearer ...} header on outgoing WebClient calls.
 */
@Component
public class AuthHeaderExchangeFilter implements ExchangeFilterFunction {

    @Override
    public Mono<ClientResponse> filter(ClientRequest request, ExchangeFunction next) {
        return ReactiveSecurityContextHolder.getContext()
                .map(ctx -> ctx.getAuthentication())
                .filter(auth -> auth != null && auth.getCredentials() instanceof String s && !s.isBlank())
                .map(Authentication::getCredentials)
                .cast(String.class)
                .map(token -> ClientRequest.from(request)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .build())
                .defaultIfEmpty(request)
                .flatMap(next::exchange);
    }
}
