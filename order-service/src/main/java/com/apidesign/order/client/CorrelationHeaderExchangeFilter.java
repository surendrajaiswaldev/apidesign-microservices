package com.apidesign.order.client;

import com.apidesign.order.observability.CorrelationIdWebFilter;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import reactor.core.publisher.Mono;

/**
 * Propagates the current request's correlation id (placed into Reactor context by
 * {@link CorrelationIdWebFilter}) to downstream services on every outbound WebClient call.
 */
@Component
public class CorrelationHeaderExchangeFilter implements ExchangeFilterFunction {

    @Override
    public Mono<ClientResponse> filter(ClientRequest request, ExchangeFunction next) {
        return Mono.deferContextual(ctx -> {
            ClientRequest outgoing = request;
            if (ctx.hasKey(CorrelationIdWebFilter.KEY)) {
                String correlationId = ctx.get(CorrelationIdWebFilter.KEY);
                outgoing = ClientRequest.from(request)
                        .header(CorrelationIdWebFilter.HEADER, correlationId)
                        .build();
            }
            return next.exchange(outgoing);
        });
    }
}
