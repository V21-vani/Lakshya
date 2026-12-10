package com.lakshya.backend.util;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;

public class QuizQuestionValidation {
    private static final ObjectMapper objectMapper = new ObjectMapper();

    public static void validateCorrectOptionIndex(String optionsJson, Integer correctOptionIndex) {
        // Parse optionsJson into a list of strings, treating any parse failure as empty list
        List<String> options = parseOptionsJson(optionsJson);

        // Validate that correctOptionIndex is within bounds
        if (correctOptionIndex == null || correctOptionIndex < 0 || correctOptionIndex >= options.size()) {
            throw new RuntimeException("correctOptionIndex " + correctOptionIndex
                + " is out of range for " + options.size() + " option(s)");
        }
    }

    private static List<String> parseOptionsJson(String optionsJson) {
        try {
            // Try to parse as a list of strings
            List<String> result = objectMapper.readValue(optionsJson, List.class);
            if (result != null && !result.isEmpty()) {
                return result;
            }
        } catch (Exception e) {
            // Any exception (malformed JSON, wrong type, etc.) is treated as empty list
        }
        return new ArrayList<>();
    }
}
