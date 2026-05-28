package com.apidesign.order.repository;

import com.apidesign.order.entity.OrderItem;
import java.util.Collection;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import reactor.core.publisher.Flux;

public interface OrderItemRepository extends R2dbcRepository<OrderItem, Long> {

    Flux<OrderItem> findByOrderId(Long orderId);

    Flux<OrderItem> findByOrderIdIn(Collection<Long> orderIds);
}
