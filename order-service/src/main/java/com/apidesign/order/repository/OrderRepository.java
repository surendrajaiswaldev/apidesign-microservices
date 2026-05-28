package com.apidesign.order.repository;

import com.apidesign.order.entity.Order;
import org.springframework.data.domain.Pageable;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface OrderRepository extends R2dbcRepository<Order, Long> {

    Flux<Order> findByAuthUserIdOrderByCreatedAtDesc(Long authUserId, Pageable pageable);

    Mono<Long> countByAuthUserId(Long authUserId);

    Mono<Order> findByOrderNumber(String orderNumber);
}
