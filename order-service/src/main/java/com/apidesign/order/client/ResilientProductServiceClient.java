package com.apidesign.order.client;

import com.apidesign.order.client.dto.ProductDto;
import com.apidesign.order.client.dto.StockChangeRequest;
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
 * Resilient wrapper around {@link ProductServiceClient}.
 *
 * <p>Retries are only applied to the idempotent GET endpoint
 * ({@code getProduct}); stock mutations get a circuit breaker + timeout but
 * NO retry — retrying a half-failed decrement could double-decrement stock.
 */
@Component
public class ResilientProductServiceClient {

    private final ProductServiceClient delegate;
    private final CircuitBreaker circuitBreaker;
    private final Retry readRetry;
    private final Duration timeout;

    public ResilientProductServiceClient(
            ProductServiceClient delegate,
            CircuitBreakerRegistry circuitBreakerRegistry,
            RetryRegistry retryRegistry) {
        this.delegate = delegate;
        this.circuitBreaker = circuitBreakerRegistry.circuitBreaker("product-service");
        this.readRetry = retryRegistry.retry("product-service-read");
        this.timeout = Duration.ofSeconds(3);
    }

    /** Idempotent — circuit breaker + retry. */
    public Mono<ProductDto> getProduct(Long id) {
        return delegate.getProduct(id)
                .timeout(timeout)
                .transformDeferred(CircuitBreakerOperator.of(circuitBreaker))
                .transformDeferred(RetryOperator.of(readRetry));
    }

    /** Mutating — circuit breaker + timeout only. Do NOT retry. */
    public Mono<Void> decrementStock(Long id, StockChangeRequest req) {
        return delegate.decrementStock(id, req)
                .timeout(timeout)
                .transformDeferred(CircuitBreakerOperator.of(circuitBreaker));
    }

    /** Compensation — circuit breaker + timeout only. Do NOT retry. */
    public Mono<Void> restoreStock(Long id, StockChangeRequest req) {
        return delegate.restoreStock(id, req)
                .timeout(timeout)
                .transformDeferred(CircuitBreakerOperator.of(circuitBreaker));
    }
}
