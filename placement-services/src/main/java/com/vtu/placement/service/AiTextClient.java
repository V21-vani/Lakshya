package com.vtu.placement.service;

/**
 * Tiny abstraction over "an AI that turns a prompt into text" (Strategy pattern).
 *
 * GuidanceService depends on THIS interface, not on Groq. To switch to Gemini later, write a
 * GeminiClient implementing it; no other class changes. It also lets the unit tests use a fake
 * AI, so tests never call the internet.
 */
public interface AiTextClient {

    /** true if an API key is present. When false, complete() must not be called. */
    boolean isConfigured();

    /**
     * @return the AI's text answer (never null or blank)
     * @throws com.vtu.placement.exception.AiUnavailableException on any failure
     */
    String complete(String systemPrompt, String userPrompt);
}
