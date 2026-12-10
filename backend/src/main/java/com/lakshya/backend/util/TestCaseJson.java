package com.lakshya.backend.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lakshya.backend.dto.TestCase;
import java.util.ArrayList;
import java.util.List;

public class TestCaseJson {
    private static final ObjectMapper objectMapper = new ObjectMapper();

    private static class TestCasesList {
        public List<TestCase> testCases;

        public TestCasesList() {}

        public TestCasesList(List<TestCase> testCases) {
            this.testCases = testCases;
        }
    }

    public static List<TestCase> parse(String testCasesJson) {
        if (testCasesJson == null || testCasesJson.isBlank()) {
            return List.of();
        }

        try {
            JsonNode root = objectMapper.readTree(testCasesJson);

            // Accept a bare array (no wrapper object) as well as the canonical
            // {"testCases": [...]} shape — the frontend's own parser already
            // tolerates both (see sampleData.js's parseTestCases).
            if (root.isArray()) {
                List<TestCase> cases = objectMapper.convertValue(root, new TypeReference<List<TestCase>>() {});
                return cases != null ? cases : List.of();
            }

            TestCasesList wrapper = objectMapper.treeToValue(root, TestCasesList.class);
            return wrapper.testCases != null ? wrapper.testCases : List.of();
        } catch (Exception e) {
            return List.of();
        }
    }

    /**
     * Strips hidden test cases out of stored test-case JSON before it's sent to a student's
     * browser. This is a security boundary, so it must fail CLOSED: any input that can't be
     * recognized as the canonical {"testCases": [...]} shape (or a bare array of test cases)
     * results in an empty test-case list rather than the original, possibly-hidden-containing
     * input being passed through unchanged.
     */
    public static String stripHidden(String testCasesJson) {
        if (testCasesJson == null) {
            return null;
        }

        try {
            JsonNode root = objectMapper.readTree(testCasesJson);

            // A bare array (no wrapper object) is a recognized shape — treat it the same as
            // the canonical object shape rather than failing open.
            JsonNode testCasesNode = root.isArray() ? root : root.get("testCases");

            if (testCasesNode == null || !testCasesNode.isArray()) {
                return "{\"testCases\":[]}";
            }

            ArrayNode filteredArray = objectMapper.createArrayNode();

            for (JsonNode testCaseNode : testCasesNode) {
                boolean hidden = testCaseNode.get("hidden") != null && testCaseNode.get("hidden").asBoolean();
                if (!hidden) {
                    filteredArray.add(testCaseNode);
                }
            }

            ObjectNode resultNode = objectMapper.createObjectNode();
            resultNode.set("testCases", filteredArray);

            return objectMapper.writeValueAsString(resultNode);
        } catch (Exception e) {
            return "{\"testCases\":[]}";
        }
    }

    public static String toJson(List<TestCase> testCases) {
        if (testCases == null) {
            testCases = List.of();
        }

        try {
            TestCasesList wrapper = new TestCasesList(testCases);
            return objectMapper.writeValueAsString(wrapper);
        } catch (Exception e) {
            return null;
        }
    }
}
