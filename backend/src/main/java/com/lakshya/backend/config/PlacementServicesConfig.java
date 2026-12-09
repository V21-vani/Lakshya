package com.lakshya.backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class PlacementServicesConfig {

    @Bean
    public RestClient placementServicesRestClient(RestClient.Builder builder, PlacementServicesProperties props) {
        return builder.baseUrl(props.baseUrl()).build();
    }
}
