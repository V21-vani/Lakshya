package com.lakshya.backend.util;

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
            TestCasesList wrapper = objectMapper.readValue(testCasesJson, TestCasesList.class);
            return wrapper.testCases != null ? wrapper.testCases : List.of();
        } catch (Exception e) {
            return List.of();
        }
    }

    public static String stripHidden(String testCasesJson) {
        if (testCasesJson == null) {
            return null;
        }

        try {
            JsonNode root = objectMapper.readTree(testCasesJson);
            JsonNode testCasesNode = root.get("testCases");

            if (testCasesNode == null || !testCasesNode.isArray()) {
                return testCasesJson;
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
            return testCasesJson;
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
