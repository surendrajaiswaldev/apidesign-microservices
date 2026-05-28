package com.apidesign.order.client;

import com.apidesign.order.client.dto.UserProfileDto;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import reactor.core.publisher.Mono;

@HttpExchange("/users")
public interface UserServiceClient {

    @GetExchange("/me")
    Mono<UserProfileDto> getCurrentProfile();
}
