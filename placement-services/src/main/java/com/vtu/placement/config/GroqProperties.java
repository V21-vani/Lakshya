package com.vtu.placement.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings for the Groq AI API ("groq.*").
 *
 * The API key is NEVER written in a file. Set the environment variable GROQ_API_KEY and Spring's
 * relaxed binding maps it to groq.api-key automatically. If it is not set, apiKey is null and the
 * guidance feature simply uses its rule-based fallback.
 *
 * Optional overrides (environment variables): GROQ_MODEL, GROQ_TIMEOUT_SECONDS, GROQ_MAX_TOKENS.
 * Model names change over time; check https://console.groq.com/docs/models if the default stops working.
 */
@ConfigurationProperties(prefix = "groq")
public record GroqProperties(
        String apiKey,
        @DefaultValue("https://api.groq.com/openai/v1") String baseUrl,
        @DefaultValue("llama-3.3-70b-versatile") String model,
        @DefaultValue("20") int timeoutSeconds,
        @DefaultValue("600") int maxTokens) {
}
