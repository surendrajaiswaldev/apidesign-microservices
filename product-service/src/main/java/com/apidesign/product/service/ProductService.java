package com.apidesign.product.service;

import com.apidesign.product.dto.CreateProductRequest;
import com.apidesign.product.dto.PageResponse;
import com.apidesign.product.dto.ProductResponse;
import com.apidesign.product.dto.UpdateProductRequest;
import com.apidesign.product.entity.Product;
import com.apidesign.product.error.InsufficientStock;
import com.apidesign.product.error.ProductNotFound;
import com.apidesign.product.error.SkuAlreadyExists;
import com.apidesign.product.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class ProductService {

    private final ProductRepository repo;

    public ProductService(ProductRepository repo) {
        this.repo = repo;
    }

    public Mono<PageResponse<ProductResponse>> list(int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageRequest = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "id"));
        return repo.findAllBy(pageRequest)
                .map(ProductService::toResponse)
                .collectList()
                .zipWith(repo.count())
                .map(tuple -> new PageResponse<>(tuple.getT1(), safePage, safeSize, tuple.getT2()));
    }

    public Mono<ProductResponse> get(Long id) {
        if (id == null) {
            return Mono.error(new IllegalArgumentException("id is required"));
        }
        return repo.findById(id)
                .switchIfEmpty(Mono.error(new ProductNotFound(id)))
                .map(ProductService::toResponse);
    }

    public Mono<ProductResponse> create(CreateProductRequest req) {
        if (req == null) {
            return Mono.error(new IllegalArgumentException("request body is required"));
        }
        if (req.name() == null || req.name().isBlank()) {
            return Mono.error(new IllegalArgumentException("name is required"));
        }
        if (req.sku() == null || req.sku().isBlank()) {
            return Mono.error(new IllegalArgumentException("sku is required"));
        }
        if (req.price() == null || req.price().signum() < 0) {
            return Mono.error(new IllegalArgumentException("price must be non-negative"));
        }
        int stock = req.stockQuantity() == null ? 0 : req.stockQuantity();
        if (stock < 0) {
            return Mono.error(new IllegalArgumentException("stockQuantity must be non-negative"));
        }
        Instant now = Instant.now();
        Product product = Product.builder()
                .name(req.name())
                .description(req.description())
                .sku(req.sku())
                .price(req.price())
                .stockQuantity(stock)
                .category(req.category())
                .createdAt(now)
                .updatedAt(now)
                .build();
        return repo.save(product)
                .map(ProductService::toResponse)
                .onErrorMap(DuplicateKeyException.class, e -> new SkuAlreadyExists(req.sku()))
                .onErrorMap(DataIntegrityViolationException.class,
                        e -> e.getMessage() != null && e.getMessage().toLowerCase().contains("sku")
                                ? new SkuAlreadyExists(req.sku())
                                : e);
    }

    public Mono<ProductResponse> update(Long id, UpdateProductRequest req) {
        if (id == null) {
            return Mono.error(new IllegalArgumentException("id is required"));
        }
        if (req == null) {
            return Mono.error(new IllegalArgumentException("request body is required"));
        }
        return repo.findById(id)
                .switchIfEmpty(Mono.error(new ProductNotFound(id)))
                .flatMap(existing -> {
                    applyNonNull(existing, req);
                    existing.setUpdatedAt(Instant.now());
                    return repo.save(existing);
                })
                .map(ProductService::toResponse);
    }

    public Mono<Void> delete(Long id) {
        if (id == null) {
            return Mono.error(new IllegalArgumentException("id is required"));
        }
        return repo.findById(id)
                .switchIfEmpty(Mono.error(new ProductNotFound(id)))
                .flatMap(repo::delete);
    }

    public Mono<Void> decrementStock(Long id, Integer qty) {
        if (id == null) {
            return Mono.error(new IllegalArgumentException("id is required"));
        }
        if (qty == null || qty <= 0) {
            return Mono.error(new IllegalArgumentException("quantity must be positive"));
        }
        return repo.findById(id)
                .switchIfEmpty(Mono.error(new ProductNotFound(id)))
                .then(repo.decrementStock(id, qty))
                .flatMap(rows -> rows == null || rows == 0
                        ? Mono.error(new InsufficientStock(id, qty))
                        : Mono.<Void>empty());
    }

    public Mono<Void> restoreStock(Long id, Integer qty) {
        if (id == null) {
            return Mono.error(new IllegalArgumentException("id is required"));
        }
        if (qty == null || qty <= 0) {
            return Mono.error(new IllegalArgumentException("quantity must be positive"));
        }
        return repo.findById(id)
                .switchIfEmpty(Mono.error(new ProductNotFound(id)))
                .then(repo.incrementStock(id, qty))
                .then();
    }

    private static void applyNonNull(Product existing, UpdateProductRequest req) {
        if (req.name() != null) existing.setName(req.name());
        if (req.description() != null) existing.setDescription(req.description());
        if (req.price() != null) {
            if (req.price().signum() < 0) {
                throw new IllegalArgumentException("price must be non-negative");
            }
            existing.setPrice(req.price());
        }
        if (req.stockQuantity() != null) {
            if (req.stockQuantity() < 0) {
                throw new IllegalArgumentException("stockQuantity must be non-negative");
            }
            existing.setStockQuantity(req.stockQuantity());
        }
        if (req.category() != null) existing.setCategory(req.category());
    }

    private static ProductResponse toResponse(Product p) {
        return new ProductResponse(
                p.getId(),
                p.getName(),
                p.getDescription(),
                p.getSku(),
                p.getPrice() == null ? BigDecimal.ZERO : p.getPrice(),
                p.getStockQuantity() == null ? 0 : p.getStockQuantity(),
                p.getCategory());
    }
}
