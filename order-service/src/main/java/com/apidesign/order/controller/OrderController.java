package com.apidesign.order.controller;

import com.apidesign.order.domain.OrderStatus;
import com.apidesign.order.dto.CreateOrderRequest;
import com.apidesign.order.dto.OrderResponse;
import com.apidesign.order.dto.PageResponse;
import com.apidesign.order.dto.UpdateStatusRequest;
import com.apidesign.order.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<OrderResponse> create(
            @AuthenticationPrincipal Long authUserId,
            @RequestBody CreateOrderRequest req) {
        return service.createOrder(authUserId, req);
    }

    @GetMapping("/me")
    public Mono<PageResponse<OrderResponse>> listMine(
            @AuthenticationPrincipal Long authUserId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.listMyOrders(authUserId, page, size);
    }

    @GetMapping("/{id}")
    public Mono<OrderResponse> get(
            @AuthenticationPrincipal Long authUserId,
            @PathVariable Long id,
            Authentication authentication) {
        boolean isAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return service.getOrderById(authUserId, id, isAdmin);
    }

    @PostMapping("/{id}/cancel")
    public Mono<OrderResponse> cancel(
            @AuthenticationPrincipal Long authUserId,
            @PathVariable Long id) {
        return service.cancel(authUserId, id);
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public Mono<OrderResponse> updateStatus(
            @PathVariable Long id,
            @RequestBody UpdateStatusRequest req) {
        if (req == null || req.newStatus() == null) {
            return Mono.error(new IllegalArgumentException("newStatus is required"));
        }
        OrderStatus target;
        try {
            target = OrderStatus.valueOf(req.newStatus());
        } catch (IllegalArgumentException e) {
            return Mono.error(new IllegalArgumentException("Unknown status: " + req.newStatus()));
        }
        return service.updateStatus(id, target);
    }
}
