package com.vtu.placement.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.vtu.placement.config.GroqProperties;
import com.vtu.placement.exception.AiUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Calls the Groq chat-completions API (OpenAI-compatible):
 *   POST {baseUrl}/chat/completions
 *   Header  Authorization: Bearer <GROQ_API_KEY>
 *   Body    {model, messages:[{role,content}...], temperature, max_tokens}
 *   Answer  choices[0].message.content
 *
 * Failure policy: ANY problem (no key, HTTP 401/429/5xx, timeout, empty answer) becomes an
 * AiUnavailableException. The caller decides what to do (GuidanceService uses its fallback).
 * The API key is never logged or returned to the client.
 *
 * It builds its own WebClient instead of declaring a second WebClient bean, so it cannot clash
 * with the "judge0WebClient" bean that Judge0Service injects.
 */
@Service
public class GroqClient implements AiTextClient {

    private static final Logger log = LoggerFactory.getLogger(GroqClient.class);

    private final GroqProperties props;
    private final WebClient client;

    public GroqClient(GroqProperties props) {
        this.props = props;
        this.client = WebClient.builder().baseUrl(props.baseUrl()).build();
    }

    @Override
    public boolean isConfigured() {
        return props.apiKey() != null && !props.apiKey().isBlank();
    }

    @Override
    public String complete(String systemPrompt, String userPrompt) {
        if (!isConfigured()) {
            throw new AiUnavailableException("GROQ_API_KEY is not set");
        }

        Map<String, String> system = new HashMap<>();
        system.put("role", "system");
        system.put("content", systemPrompt);
        Map<String, String> user = new HashMap<>();
        user.put("role", "user");
        user.put("content", userPrompt);

        Map<String, Object> body = new HashMap<>();
        body.put("model", props.model());
        body.put("temperature", 0.4);                 // low = focused, consistent advice
        body.put("max_tokens", props.maxTokens());    // caps the answer length (and cost)
        body.put("messages", List.of(system, user));

        try {
            ChatResponse response = client.post()
                    .uri("/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(ChatResponse.class)
                    .block(Duration.ofSeconds(props.timeoutSeconds()));

            String text = extractText(response);
            if (text == null || text.isBlank()) {
                throw new AiUnavailableException("Groq returned an empty answer");
            }
            return text;
        } catch (WebClientResponseException e) {
            // 401 = wrong key, 429 = rate limit, 5xx = Groq problem. Log the status only (no body, no key).
            log.warn("Groq returned HTTP {}", e.getStatusCode().value());
            throw new AiUnavailableException("Groq returned HTTP " + e.getStatusCode().value(), e);
        } catch (AiUnavailableException e) {
            throw e;
        } catch (Exception e) {
            throw new AiUnavailableException("Groq unreachable or timed out", e);
        }
    }

    private String extractText(ChatResponse response) {
        if (response == null || response.choices() == null || response.choices().isEmpty()) return null;
        Choice first = response.choices().get(0);
        return first == null || first.message() == null ? null : first.message().content();
    }

    // ------------------------------------------------------------------ Groq JSON shape (only what we need)

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ChatResponse(List<Choice> choices) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Choice(Message message) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Message(String content) {}
}
