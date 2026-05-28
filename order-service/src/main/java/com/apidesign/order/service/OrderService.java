package com.apidesign.order.service;

import com.apidesign.order.client.ResilientProductServiceClient;
import com.apidesign.order.client.ResilientUserServiceClient;
import com.apidesign.order.client.dto.ProductDto;
import com.apidesign.order.client.dto.UserProfileDto;
import com.apidesign.order.domain.OrderStatus;
import com.apidesign.order.dto.CreateOrderRequest;
import com.apidesign.order.dto.OrderItemRequest;
import com.apidesign.order.dto.OrderItemResponse;
import com.apidesign.order.dto.OrderResponse;
import com.apidesign.order.dto.PageResponse;
import com.apidesign.order.entity.Order;
import com.apidesign.order.entity.OrderItem;
import com.apidesign.order.error.BusinessException;
import com.apidesign.order.error.InvalidStatusTransition;
import com.apidesign.order.error.OrderNotFound;
import com.apidesign.order.error.ProductNotFound;
import com.apidesign.order.repository.OrderItemRepository;
import com.apidesign.order.repository.OrderRepository;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ResilientUserServiceClient userClient;
    private final ResilientProductServiceClient productClient;

    public OrderService(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            ResilientUserServiceClient userClient,
            ResilientProductServiceClient productClient) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.userClient = userClient;
        this.productClient = productClient;
    }

    public Mono<OrderResponse> createOrder(Long authUserId, CreateOrderRequest req) {
        if (authUserId == null) {
            return Mono.error(new IllegalArgumentException("authUserId is required"));
        }
        if (req == null || req.items() == null || req.items().isEmpty()) {
            return Mono.error(new IllegalArgumentException("order must have at least one item"));
        }
        for (OrderItemRequest item : req.items()) {
            if (item == null || item.productId() == null) {
                return Mono.error(new IllegalArgumentException("each item must have a productId"));
            }
            if (item.quantity() == null || item.quantity() <= 0) {
                return Mono.error(new IllegalArgumentException("each item must have quantity > 0"));
            }
        }

        // 1. Parallel: fetch current user profile + fetch all product details.
        Mono<UserProfileDto> userMono = userClient.getCurrentProfile();
        Mono<List<ProductDto>> productsMono = Flux.fromIterable(req.items())
                .flatMap(item -> productClient.getProduct(item.productId()))
                .collectList();

        return Mono.zip(userMono, productsMono)
                .flatMap(tuple -> {
                    List<ProductDto> products = tuple.getT2();
                    Map<Long, ProductDto> productById = products.stream()
                            .collect(Collectors.toMap(ProductDto::id, p -> p));

                    List<OrderItem> items = new ArrayList<>();
                    for (OrderItemRequest reqItem : req.items()) {
                        ProductDto p = productById.get(reqItem.productId());
                        if (p == null) {
                            throw new ProductNotFound(reqItem.productId());
                        }
                        BigDecimal unitPrice = p.price() == null ? BigDecimal.ZERO : p.price();
                        BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(reqItem.quantity()));
                        items.add(OrderItem.builder()
                                .productId(p.id())
                                .productName(p.name())
                                .quantity(reqItem.quantity())
                                .unitPrice(unitPrice)
                                .lineTotal(lineTotal)
                                .build());
                    }

                    BigDecimal total = items.stream()
                            .map(OrderItem::getLineTotal)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    Instant now = Instant.now();
                    Order order = Order.builder()
                            .orderNumber(generateOrderNumber())
                            .authUserId(authUserId)
                            .status(OrderStatus.PENDING.name())
                            .totalAmount(total)
                            .createdAt(now)
                            .updatedAt(now)
                            .build();

                    return orderRepository.save(order)
                            .flatMap(saved -> {
                                items.forEach(i -> i.setOrderId(saved.getId()));
                                return orderItemRepository.saveAll(items).collectList()
                                        .flatMap(savedItems -> attemptStockDecrement(saved, savedItems));
                            });
                });
    }

    private Mono<OrderResponse> attemptStockDecrement(Order order, List<OrderItem> items) {
        List<OrderItem> succeeded = new ArrayList<>();
        return Flux.fromIterable(items)
                .concatMap(item -> productClient
                        .decrementStock(item.getProductId(),
                                new com.apidesign.order.client.dto.StockChangeRequest(item.getQuantity()))
                        .doOnSuccess(v -> succeeded.add(item)))
                .then(Mono.defer(() -> {
                    order.setStatus(OrderStatus.CONFIRMED.name());
                    order.setUpdatedAt(Instant.now());
                    return orderRepository.save(order)
                            .map(saved -> mapToResponse(saved, items));
                }))
                .onErrorResume(err -> {
                    log.warn("Stock decrement failed for order {}: {}",
                            order.getOrderNumber(), err.getMessage());
                    return Flux.fromIterable(succeeded)
                            .flatMap(item -> productClient.restoreStock(
                                            item.getProductId(),
                                            new com.apidesign.order.client.dto.StockChangeRequest(item.getQuantity()))
                                    .onErrorResume(e -> {
                                        log.error("Compensation restoreStock failed for product {}",
                                                item.getProductId(), e);
                                        return Mono.empty();
                                    }))
                            .then(Mono.defer(() -> {
                                order.setStatus(OrderStatus.CANCELLED.name());
                                order.setUpdatedAt(Instant.now());
                                return orderRepository.save(order);
                            }))
                            .then(Mono.error(new BusinessException(
                                    "Order failed: " + err.getMessage(), HttpStatus.CONFLICT)));
                });
    }

    public Mono<PageResponse<OrderResponse>> listMyOrders(Long authUserId, int page, int size) {
        if (authUserId == null) {
            return Mono.error(new IllegalArgumentException("authUserId is required"));
        }
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageRequest = PageRequest.of(safePage, safeSize);

        return orderRepository
                .findByAuthUserIdOrderByCreatedAtDesc(authUserId, pageRequest)
                .collectList()
                .flatMap(orders -> {
                    if (orders.isEmpty()) {
                        return orderRepository.countByAuthUserId(authUserId)
                                .map(total -> new PageResponse<OrderResponse>(
                                        List.of(), safePage, safeSize, total));
                    }
                    List<Long> ids = orders.stream().map(Order::getId).toList();
                    return orderItemRepository.findByOrderIdIn(ids)
                            .collectList()
                            .zipWith(orderRepository.countByAuthUserId(authUserId))
                            .map(tuple -> {
                                Map<Long, List<OrderItem>> byOrder = tuple.getT1().stream()
                                        .collect(Collectors.groupingBy(OrderItem::getOrderId));
                                List<OrderResponse> content = orders.stream()
                                        .map(o -> mapToResponse(o, byOrder.getOrDefault(o.getId(), List.of())))
                                        .toList();
                                return new PageResponse<>(content, safePage, safeSize, tuple.getT2());
                            });
                });
    }

    public Mono<OrderResponse> getOrderById(Long authUserId, Long id, boolean isAdmin) {
        if (id == null) {
            return Mono.error(new IllegalArgumentException("id is required"));
        }
        return orderRepository.findById(id)
                .switchIfEmpty(Mono.error(new OrderNotFound(id)))
                .flatMap(order -> {
                    if (!isAdmin && (authUserId == null || !authUserId.equals(order.getAuthUserId()))) {
                        return Mono.error(new BusinessException(
                                "Order does not belong to current user", HttpStatus.FORBIDDEN));
                    }
                    return orderItemRepository.findByOrderId(order.getId())
                            .collectList()
                            .map(items -> mapToResponse(order, items));
                });
    }

    public Mono<OrderResponse> updateStatus(Long id, OrderStatus newStatus) {
        if (id == null) {
            return Mono.error(new IllegalArgumentException("id is required"));
        }
        if (newStatus == null) {
            return Mono.error(new IllegalArgumentException("newStatus is required"));
        }
        return orderRepository.findById(id)
                .switchIfEmpty(Mono.error(new OrderNotFound(id)))
                .flatMap(order -> {
                    OrderStatus current = parseStatus(order.getStatus());
                    if (!OrderStatus.isValidTransition(current, newStatus)) {
                        return Mono.error(new InvalidStatusTransition(
                                current == null ? "null" : current.name(), newStatus.name()));
                    }
                    order.setStatus(newStatus.name());
                    order.setUpdatedAt(Instant.now());
                    return orderRepository.save(order)
                            .flatMap(saved -> orderItemRepository.findByOrderId(saved.getId())
                                    .collectList()
                                    .map(items -> mapToResponse(saved, items)));
                });
    }

    public Mono<OrderResponse> cancel(Long authUserId, Long id) {
        if (id == null) {
            return Mono.error(new IllegalArgumentException("id is required"));
        }
        return orderRepository.findById(id)
                .switchIfEmpty(Mono.error(new OrderNotFound(id)))
                .flatMap(order -> {
                    if (authUserId == null || !authUserId.equals(order.getAuthUserId())) {
                        return Mono.error(new BusinessException(
                                "Order does not belong to current user", HttpStatus.FORBIDDEN));
                    }
                    OrderStatus current = parseStatus(order.getStatus());
                    if (current != OrderStatus.PENDING && current != OrderStatus.CONFIRMED) {
                        return Mono.error(new InvalidStatusTransition(
                                current == null ? "null" : current.name(), OrderStatus.CANCELLED.name()));
                    }
                    return orderItemRepository.findByOrderId(order.getId())
                            .collectList()
                            .flatMap(items -> {
                                Mono<Void> restoreAll;
                                if (current == OrderStatus.CONFIRMED) {
                                    restoreAll = Flux.fromIterable(items)
                                            .flatMap(item -> productClient.restoreStock(
                                                            item.getProductId(),
                                                            new com.apidesign.order.client.dto.StockChangeRequest(
                                                                    item.getQuantity()))
                                                    .onErrorResume(e -> {
                                                        log.error("restoreStock failed for product {}",
                                                                item.getProductId(), e);
                                                        return Mono.empty();
                                                    }))
                                            .then();
                                } else {
                                    restoreAll = Mono.empty();
                                }
                                return restoreAll.then(Mono.defer(() -> {
                                    order.setStatus(OrderStatus.CANCELLED.name());
                                    order.setUpdatedAt(Instant.now());
                                    return orderRepository.save(order);
                                })).map(saved -> mapToResponse(saved, items));
                            });
                });
    }

    private static OrderStatus parseStatus(String value) {
        if (value == null) return null;
        try {
            return OrderStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String generateOrderNumber() {
        byte[] suffix = new byte[3];
        RANDOM.nextBytes(suffix);
        return "ORD-" + Instant.now().toEpochMilli() + "-" + HexFormat.of().formatHex(suffix);
    }

    private static OrderResponse mapToResponse(Order order, List<OrderItem> items) {
        List<OrderItemResponse> itemResponses = items.stream()
                .map(i -> new OrderItemResponse(
                        i.getProductId(),
                        i.getProductName(),
                        i.getQuantity(),
                        i.getUnitPrice(),
                        i.getLineTotal()))
                .toList();
        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getAuthUserId(),
                order.getStatus(),
                order.getTotalAmount(),
                itemResponses,
                order.getCreatedAt());
    }
}
