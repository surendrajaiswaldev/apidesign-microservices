package com.apidesign.product.controller;

import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
public class InfoController {
    @Value("${spring.application.name}")
    private String name;

    @GetMapping("/")
    public Mono<Map<String, Object>> info() {
        return Mono.just(Map.of(
            "service", name,
            "stack", "WebFlux + R2DBC",
            "timestamp", Instant.now().toString()
        ));
    }
}
