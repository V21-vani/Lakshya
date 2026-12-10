package com.lakshya.backend.service;

import static org.junit.jupiter.api.Assertions.*;

import com.lakshya.backend.dto.TestCase;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ExecutionProxyServiceTest {
    @Test void buildsExecutionRequestWithExpectedOutputKey() {
        List<TestCase> cases = List.of(new TestCase("in", "out", true));
        Map<String, Object> body = ExecutionProxyService.buildRequestBody(1L, 2L, "python", "print(1)", cases);
        assertEquals(1L, body.get("studentId"));
        assertEquals(2L, body.get("problemId"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> tc = (List<Map<String, Object>>) body.get("testCases");
        assertEquals("in", tc.get(0).get("input"));
        assertEquals("out", tc.get(0).get("expectedOutput")); // renamed from "output"
        assertEquals(true, tc.get(0).get("hidden"));
    }

    @Test void toleratesNullInputOrOutputWithoutThrowing() {
        // A mentor-authored test case can be missing "input" or "output" (hand-written raw
        // JSON); Map.of would NPE on a null value here, so buildRequestBody must normalize
        // nulls instead of throwing.
        List<TestCase> cases = List.of(new TestCase(null, null, false));
        Map<String, Object> body = ExecutionProxyService.buildRequestBody(1L, 2L, "python", "print(1)", cases);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> tc = (List<Map<String, Object>>) body.get("testCases");
        assertEquals("", tc.get(0).get("input"));
        assertEquals("", tc.get(0).get("expectedOutput"));
    }
}
