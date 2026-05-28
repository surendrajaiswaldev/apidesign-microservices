package com.apidesign.order.client;

import com.apidesign.order.client.dto.ProductDto;
import com.apidesign.order.client.dto.StockChangeRequest;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import reactor.core.publisher.Mono;

@HttpExchange("/products")
public interface ProductServiceClient {

    @GetExchange("/{id}")
    Mono<ProductDto> getProduct(@PathVariable Long id);

    @PostExchange("/{id}/decrement-stock")
    Mono<Void> decrementStock(@PathVariable Long id, @RequestBody StockChangeRequest req);

    @PostExchange("/{id}/restore-stock")
    Mono<Void> restoreStock(@PathVariable Long id, @RequestBody StockChangeRequest req);
}
