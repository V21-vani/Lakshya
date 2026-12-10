package com.lakshya.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.placement-services")
public record PlacementServicesProperties(@DefaultValue("http://localhost:8082") String baseUrl) {}
