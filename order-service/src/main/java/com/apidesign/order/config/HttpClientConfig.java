package com.apidesign.order.config;

import com.apidesign.order.client.AuthHeaderExchangeFilter;
import com.apidesign.order.client.CorrelationHeaderExchangeFilter;
import com.apidesign.order.client.ProductServiceClient;
import com.apidesign.order.client.UserServiceClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.support.WebClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

@Configuration
public class HttpClientConfig {

    @Bean
    public UserServiceClient userServiceClient(
            WebClient.Builder builder,
            AppProperties props,
            AuthHeaderExchangeFilter authFilter,
            CorrelationHeaderExchangeFilter corrFilter) {
        WebClient client = builder
                .baseUrl(props.clients().userService().baseUrl())
                .filter(authFilter)
                .filter(corrFilter)
                .build();
        return HttpServiceProxyFactory
                .builderFor(WebClientAdapter.create(client))
                .build()
                .createClient(UserServiceClient.class);
    }

    @Bean
    public ProductServiceClient productServiceClient(
            WebClient.Builder builder,
            AppProperties props,
            AuthHeaderExchangeFilter authFilter,
            CorrelationHeaderExchangeFilter corrFilter) {
        WebClient client = builder
                .baseUrl(props.clients().productService().baseUrl())
                .filter(authFilter)
                .filter(corrFilter)
                .build();
        return HttpServiceProxyFactory
                .builderFor(WebClientAdapter.create(client))
                .build()
                .createClient(ProductServiceClient.class);
    }
}
