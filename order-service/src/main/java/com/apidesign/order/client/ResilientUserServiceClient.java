package com.apidesign.order.client;

import com.apidesign.order.client.dto.UserProfileDto;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import io.github.resilience4j.reactor.retry.RetryOperator;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import java.time.Duration;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Resilient wrapper around {@link UserServiceClient} that layers a per-call
 * timeout, a circuit breaker, and a retry policy on top of the raw declarative
 * HTTP client. All operations on user-service are GET-style and therefore
 * idempotent, so retries are safe across the board.
 */
@Component
public class ResilientUserServiceClient {

    private final UserServiceClient delegate;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;
    private final Duration timeout;

    public ResilientUserServiceClient(
            UserServiceClient delegate,
            CircuitBreakerRegistry circuitBreakerRegistry,
            RetryRegistry retryRegistry) {
        this.delegate = delegate;
        this.circuitBreaker = circuitBreakerRegistry.circuitBreaker("user-service");
        this.retry = retryRegistry.retry("user-service");
        this.timeout = Duration.ofSeconds(3);
    }

    public Mono<UserProfileDto> getCurrentProfile() {
        return delegate.getCurrentProfile()
                .timeout(timeout)
                .transformDeferred(CircuitBreakerOperator.of(circuitBreaker))
                .transformDeferred(RetryOperator.of(retry));
    }
}
