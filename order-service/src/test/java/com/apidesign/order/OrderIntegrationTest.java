package com.apidesign.order;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.assertj.core.api.Assertions.assertThat;

import com.apidesign.order.dto.CreateOrderRequest;
import com.apidesign.order.dto.OrderItemRequest;
import com.apidesign.order.dto.OrderResponse;
import com.apidesign.order.security.JwtService;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class OrderIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine").withDatabaseName("order_db");

    @RegisterExtension
    static WireMockExtension userServiceMock = WireMockExtension.newInstance()
            .options(WireMockConfiguration.wireMockConfig().dynamicPort())
            .build();

    @RegisterExtension
    static WireMockExtension productServiceMock = WireMockExtension.newInstance()
            .options(WireMockConfiguration.wireMockConfig().dynamicPort())
            .build();

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry r) {
        String r2dbcUrl = postgres.getJdbcUrl().replace("jdbc:", "r2dbc:");
        r.add("spring.r2dbc.url", () -> r2dbcUrl);
        r.add("spring.r2dbc.username", postgres::getUsername);
        r.add("spring.r2dbc.password", postgres::getPassword);
        r.add("spring.flyway.url", postgres::getJdbcUrl);
        r.add("spring.flyway.user", postgres::getUsername);
        r.add("spring.flyway.password", postgres::getPassword);
        r.add("app.clients.user-service.base-url", () -> userServiceMock.baseUrl());
        r.add("app.clients.product-service.base-url", () -> productServiceMock.baseUrl());
    }

    @Autowired WebTestClient webTestClient;
    @Autowired JwtService jwtService;

    @Test
    void createOrder_happyPath_returns201_andCallsBothServices() {
        long authUserId = 2001L;
        String token = jwtService.generateAccessTokenForTest(authUserId, "u2001@example.com", List.of("USER"));

        userServiceMock.stubFor(get(urlEqualTo("/users/me"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"authUserId\":2001,\"firstName\":\"Alice\",\"lastName\":\"Smith\"}")));

        productServiceMock.stubFor(get(urlEqualTo("/products/10"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":10,\"name\":\"Keyboard\",\"price\":129.99,\"stockQuantity\":50}")));
        productServiceMock.stubFor(get(urlEqualTo("/products/20"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":20,\"name\":\"Mouse\",\"price\":59.99,\"stockQuantity\":80}")));

        productServiceMock.stubFor(post(urlEqualTo("/products/10/decrement-stock"))
                .willReturn(aResponse().withStatus(204)));
        productServiceMock.stubFor(post(urlEqualTo("/products/20/decrement-stock"))
                .willReturn(aResponse().withStatus(204)));

        OrderResponse created = webTestClient.post().uri("/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new CreateOrderRequest(List.of(
                        new OrderItemRequest(10L, 2),
                        new OrderItemRequest(20L, 1))))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(OrderResponse.class)
                .returnResult().getResponseBody();

        assertThat(created).isNotNull();
        assertThat(created.status()).isEqualTo("CONFIRMED");
        assertThat(created.items()).hasSize(2);
        assertThat(created.totalAmount().doubleValue())
                .isEqualTo(129.99 * 2 + 59.99);

        userServiceMock.verify(getRequestedFor(urlEqualTo("/users/me"))
                .withHeader("Authorization", equalTo("Bearer " + token)));
        productServiceMock.verify(postRequestedFor(urlEqualTo("/products/10/decrement-stock")));
        productServiceMock.verify(postRequestedFor(urlEqualTo("/products/20/decrement-stock")));
    }

    @Test
    void createOrder_whenSecondStockFails_rollsBackFirst() {
        long authUserId = 2002L;
        String token = jwtService.generateAccessTokenForTest(authUserId, "u2002@example.com", List.of("USER"));

        userServiceMock.stubFor(get(urlEqualTo("/users/me"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"authUserId\":2002,\"firstName\":\"Bob\",\"lastName\":\"Lee\"}")));

        productServiceMock.stubFor(get(urlEqualTo("/products/30"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":30,\"name\":\"Monitor\",\"price\":349.00,\"stockQuantity\":5}")));
        productServiceMock.stubFor(get(urlEqualTo("/products/40"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"id\":40,\"name\":\"Hub\",\"price\":39.50,\"stockQuantity\":1}")));

        productServiceMock.stubFor(post(urlEqualTo("/products/30/decrement-stock"))
                .willReturn(aResponse().withStatus(204)));
        productServiceMock.stubFor(post(urlEqualTo("/products/40/decrement-stock"))
                .willReturn(aResponse().withStatus(409)
                        .withHeader("Content-Type", "application/problem+json")
                        .withBody("{\"type\":\"about:blank\",\"title\":\"Insufficient stock\",\"status\":409}")));

        productServiceMock.stubFor(post(urlPathMatching("/products/.+/restore-stock"))
                .willReturn(aResponse().withStatus(204)));

        webTestClient.post().uri("/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new CreateOrderRequest(List.of(
                        new OrderItemRequest(30L, 1),
                        new OrderItemRequest(40L, 2))))
                .exchange()
                .expectStatus().isEqualTo(409);

        productServiceMock.verify(postRequestedFor(urlEqualTo("/products/30/decrement-stock")));
        productServiceMock.verify(postRequestedFor(urlEqualTo("/products/40/decrement-stock")));
        productServiceMock.verify(postRequestedFor(urlEqualTo("/products/30/restore-stock")));
    }
}
