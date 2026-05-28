package com.apidesign.product.repository;

import com.apidesign.product.entity.Product;
import org.springframework.data.domain.Pageable;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.data.repository.query.Param;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ProductRepository extends R2dbcRepository<Product, Long> {

    Flux<Product> findAllBy(Pageable pageable);

    Mono<Product> findBySku(String sku);

    @Modifying
    @Query("UPDATE products SET stock_quantity = stock_quantity - :qty, updated_at = NOW() "
            + "WHERE id = :id AND stock_quantity >= :qty")
    Mono<Integer> decrementStock(@Param("id") Long id, @Param("qty") Integer qty);

    @Modifying
    @Query("UPDATE products SET stock_quantity = stock_quantity + :qty, updated_at = NOW() WHERE id = :id")
    Mono<Integer> incrementStock(@Param("id") Long id, @Param("qty") Integer qty);
}
