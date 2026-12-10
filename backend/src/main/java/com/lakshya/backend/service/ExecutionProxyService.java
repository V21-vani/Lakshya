package com.lakshya.backend.service;

import com.lakshya.backend.dto.SubmitCodeRequest;
import com.lakshya.backend.dto.TestCase;
import com.lakshya.backend.model.CodingProblem;
import com.lakshya.backend.repository.CodingProblemRepository;
import com.lakshya.backend.util.TestCaseJson;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Proxies graded "Submit" requests to the placement-services module. The backend reads the
 * FULL set of test cases (including hidden ones) from the database and forwards them server-side
 * so the browser never sees hidden test cases.
 */
@Service
@RequiredArgsConstructor
public class ExecutionProxyService {

    private final CodingProblemRepository problemRepository;
    private final RestClient placementServicesRestClient;

    static Map<String, Object> buildRequestBody(
            Long studentId, Long problemId, String language, String sourceCode, List<TestCase> testCases) {
        // Use a mutable map (not Map.of) because Map.of throws NPE on any null value, and a
        // mentor-authored test case can legitimately be missing "input" or "output" if they
        // hand-wrote the raw JSON (see TestCaseJson); normalize those to "" instead of 500ing.
        List<Map<String, Object>> testCasesPayload = testCases.stream()
                .map(tc -> {
                    Map<String, Object> payload = new LinkedHashMap<>();
                    payload.put("input", tc.input() != null ? tc.input() : "");
                    payload.put("expectedOutput", tc.output() != null ? tc.output() : "");
                    payload.put("hidden", tc.hidden());
                    return payload;
                })
                .toList();

        return Map.of(
                "studentId", studentId,
                "problemId", problemId,
                "language", language,
                "sourceCode", sourceCode,
                "testCases", testCasesPayload);
    }

    public Map<String, Object> submit(Long problemId, Long studentId, SubmitCodeRequest request) {
        CodingProblem problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new RuntimeException("Problem not found"));

        List<TestCase> testCases = TestCaseJson.parse(problem.getTestCasesJson());

        Map<String, Object> body = buildRequestBody(
                studentId, problemId, request.language(), request.sourceCode(), testCases);

        try {
            return placementServicesRestClient.post()
                    .uri("/api/execution/submit")
                    .body(body)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});
        } catch (RestClientException e) {
            throw new RuntimeException("Could not reach the code execution service. Please try again.");
        }
    }
}
