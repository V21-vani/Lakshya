# Real question banks, real judging, HR prep — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace hardcoded/toy practice content with real DB-backed coding problems, MCQ quiz questions, and a new HR-questionnaire bank; wire the code editor to the existing-but-unused Judge0 execution service; give mentors CRUD over all three content types.

**Architecture:** Three phases, each independently shippable but sharing `SecurityConfig.java`, `SeedDataLoader.java`, and `MentorContentPage.jsx`, so tasks run **sequentially**, not in parallel, to avoid conflicting edits to those files. Phase A (coding problems + execution) is the biggest and most load-bearing; Phases B (quiz) and C (HR) are additive and don't depend on A's execution-wiring changes, but still touch the same shared files.

**Tech Stack:** Spring Boot 3.2 (backend, Java 17, H2/MySQL, Spring Security + JWT), Spring Boot (placement-services, Judge0 via WebClient), React + Vite (frontend, no existing test framework — frontend verification is manual/browser-based). Backend has no existing test infrastructure beyond plain JUnit for pure logic (mirrored from `placement-services`'s convention: pure logic gets a unit test, thin Spring MVC wiring gets manual curl/browser verification).

**Spec:** `docs/superpowers/specs/2026-12-09-real-content-and-db-design.md`

## Global Constraints

- Judging stays stdin/stdout based — no per-language function-signature harness.
- No new authentication added to `placement-services`; `studentId` stays trusted for the direct "Run" call.
- `placement-services` is not deployed anywhere, and the GitHub Pages demo build (`VITE_DEMO`) keeps working exactly as today (client-side JS only) — both explicitly out of scope.
- MCQ scoring stays client-computed; only the question *source* moves from hardcoded JS to the DB.
- Hidden test cases must never reach the browser: stripped from `GET /api/problems`/`GET /api/problems/{id}`, and "Submit" is proxied through the main backend instead of the browser calling `placement-services` directly.
- `placement-services` persists to a real file-backed DB by default (not in-memory H2).
- HR question `category` is one of exactly: `INTRODUCTION`, `STRENGTHS_WEAKNESSES`, `BEHAVIORAL`, `SITUATIONAL`, `COMPANY_FIT`, `CAREER_GOALS`, `HR_POLICY`, `SALARY_EXPECTATIONS`, `CLOSING`.

## Review Focus

- Malformed/missing `testCasesJson` (null, blank, invalid JSON) must not 500 the problem GET endpoints or the submit proxy — Task 1.
- Hidden test cases must never appear in `GET /api/problems` / `GET /api/problems/{id}` responses — Tasks 1 and 2.
- A mentor-entered `correctOptionIndex` outside the bounds of that question's own options must be rejected, not silently stored — Task 13.
- `placement-services` being unreachable/down when a student hits "Submit" must surface a clean error, not a raw 500/stack trace — Task 3.
- Deleting a quiz down to zero questions must not leave `totalQuestions` stale or break `attemptPercent()`'s existing `if (!total) return 0` guard in the frontend — Task 13.

---

## Phase A — Real coding problems & Judge0 execution

### Task 1: Test-case JSON parsing, sanitizing, and serializing

**Files:**
- Create: `backend/src/main/java/com/lakshya/backend/dto/TestCase.java`
- Create: `backend/src/main/java/com/lakshya/backend/util/TestCaseJson.java`
- Test: `backend/src/test/java/com/lakshya/backend/util/TestCaseJsonTest.java`

**Interfaces:**
- Produces: `public record TestCase(String input, String output, boolean hidden) {}`; `TestCaseJson.parse(String testCasesJson) -> List<TestCase>`; `TestCaseJson.stripHidden(String testCasesJson) -> String`; `TestCaseJson.toJson(List<TestCase> testCases) -> String`. All three static methods are null/blank-safe (never throw on bad input).
- Consumed by: Task 2 (`stripHidden`), Task 3 (`parse`), Task 9 (`toJson`).

The stored JSON shape (both before and after `stripHidden`) is `{"testCases": [{"input": "...", "output": "...", "hidden": false}, ...]}`.

- [ ] **Step 1: Write the failing tests**

```java
class TestCaseJsonTest {
    static final String RAW = """
        {"testCases": [
          {"input": "5\\n2 7 11 15\\n9", "output": "0 1", "hidden": false},
          {"input": "3\\n1 2 3\\n10", "output": "-1 -1", "hidden": true}
        ]}""";

    @Test void parseReturnsAllTestCasesInOrder() {
        List<TestCase> cases = TestCaseJson.parse(RAW);
        assertEquals(2, cases.size());
        assertEquals("0 1", cases.get(0).output());
        assertTrue(cases.get(1).hidden());
    }

    @Test void parseIsNullAndBlankSafe() {
        assertEquals(List.of(), TestCaseJson.parse(null));
        assertEquals(List.of(), TestCaseJson.parse("  "));
        assertEquals(List.of(), TestCaseJson.parse("not json"));
    }

    @Test void stripHiddenRemovesOnlyHiddenCases() {
        List<TestCase> remaining = TestCaseJson.parse(TestCaseJson.stripHidden(RAW));
        assertEquals(1, remaining.size());
        assertFalse(remaining.get(0).hidden());
    }

    @Test void stripHiddenIsNullSafe() {
        assertNull(TestCaseJson.stripHidden(null));
    }

    @Test void toJsonRoundTrips() {
        List<TestCase> cases = TestCaseJson.parse(RAW);
        assertEquals(cases, TestCaseJson.parse(TestCaseJson.toJson(cases)));
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `cd backend && mvnw.cmd test -Dtest=TestCaseJsonTest`
Expected: FAIL — `TestCase`/`TestCaseJson` don't exist yet.

- [ ] **Step 3: Implement `TestCase` and `TestCaseJson`**

Use a shared `ObjectMapper` instance. `parse`/`stripHidden` both wrap the input in a try/catch and return `List.of()` / the original (possibly null) input on any parse failure — never throw.

- [ ] **Step 4: Run tests to verify they pass**

Run: `cd backend && mvnw.cmd test -Dtest=TestCaseJsonTest`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/lakshya/backend/dto/TestCase.java backend/src/main/java/com/lakshya/backend/util/TestCaseJson.java backend/src/test/java/com/lakshya/backend/util/TestCaseJsonTest.java
git commit -m "feat: add stdin/stdout test-case parsing and hidden-case stripping"
```

### Task 2: Strip hidden test cases from the public problem GET endpoints

**Files:**
- Modify: `backend/src/main/java/com/lakshya/backend/controller/ProblemController.java`

**Interfaces:**
- Consumes: `TestCaseJson.stripHidden(String)` from Task 1.

- [ ] **Step 1: Update `getAllProblems` and `getProblemById`**

Before returning each `CodingProblem` (both in the list and the single-item response), call `problem.setTestCasesJson(TestCaseJson.stripHidden(problem.getTestCasesJson()))` on the detached entity returned by the repository. This is safe: `CodingProblemRepository`'s reads commit and detach before the controller method runs, so mutating the in-memory object afterward does not get flushed to the database — it only affects what gets serialized into this one response.

- [ ] **Step 2: Manual verification**

Run the backend (`mvnw.cmd spring-boot:run`), `POST /api/problems` as admin with one hidden and one non-hidden test case, then `GET /api/problems/{id}` as any user and confirm the response's `testCasesJson` contains only the non-hidden one.

- [ ] **Step 3: Commit**

```bash
git add backend/src/main/java/com/lakshya/backend/controller/ProblemController.java
git commit -m "fix: never expose hidden test cases from the problem GET endpoints"
```

### Task 3: Backend-proxied "Submit" to placement-services

**Files:**
- Create: `backend/src/main/java/com/lakshya/backend/config/PlacementServicesProperties.java`
- Create: `backend/src/main/java/com/lakshya/backend/config/PlacementServicesConfig.java`
- Create: `backend/src/main/java/com/lakshya/backend/dto/SubmitCodeRequest.java`
- Create: `backend/src/main/java/com/lakshya/backend/service/ExecutionProxyService.java`
- Modify: `backend/src/main/java/com/lakshya/backend/PlacementMentoringApplication.java`
- Modify: `backend/src/main/java/com/lakshya/backend/controller/ProblemController.java`
- Modify: `backend/src/main/resources/application.properties`
- Test: `backend/src/test/java/com/lakshya/backend/service/ExecutionProxyServiceTest.java`

**Interfaces:**
- Consumes: `TestCase`/`TestCaseJson.parse` (Task 1); `CodingProblemRepository.findById` (existing); `UserService.getCurrentUser()` (existing).
- Produces: `POST /api/problems/{id}/submit` (student-authenticated, body `{language, sourceCode}`, returns the raw `placement-services` `ExecutionResponse` JSON as a `Map<String,Object>`); `ExecutionProxyService.buildRequestBody(Long studentId, Long problemId, String language, String sourceCode, List<TestCase> testCases) -> Map<String,Object>` (package-private or public, unit-testable without a real HTTP call).

- [ ] **Step 1: Write the failing test for request-body shaping**

```java
class ExecutionProxyServiceTest {
    @Test void buildsExecutionRequestWithExpectedOutputKey() {
        List<TestCase> cases = List.of(new TestCase("in", "out", true));
        Map<String, Object> body = ExecutionProxyService.buildRequestBody(1L, 2L, "python", "print(1)", cases);
        assertEquals(1L, body.get("studentId"));
        assertEquals(2L, body.get("problemId"));
        List<Map<String, Object>> tc = (List<Map<String, Object>>) body.get("testCases");
        assertEquals("in", tc.get(0).get("input"));
        assertEquals("out", tc.get(0).get("expectedOutput")); // renamed from "output"
        assertEquals(true, tc.get(0).get("hidden"));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd backend && mvnw.cmd test -Dtest=ExecutionProxyServiceTest`
Expected: FAIL — `ExecutionProxyService` doesn't exist.

- [ ] **Step 3: Implement the properties, config, DTO, and service**

- `PlacementServicesProperties`: `@ConfigurationProperties(prefix = "app.placement-services") public record PlacementServicesProperties(@DefaultValue("http://localhost:8082") String baseUrl) {}`
- Add `@ConfigurationPropertiesScan` to `PlacementMentoringApplication`.
- `PlacementServicesConfig`: one `@Bean RestClient placementServicesRestClient(RestClient.Builder builder, PlacementServicesProperties props)` returning `builder.baseUrl(props.baseUrl()).build()`.
- `SubmitCodeRequest`: `public record SubmitCodeRequest(@NotBlank String language, @NotBlank String sourceCode) {}`
- `ExecutionProxyService`:
  - `static Map<String,Object> buildRequestBody(Long studentId, Long problemId, String language, String sourceCode, List<TestCase> testCases)` — builds the Map per the test above (each test case becomes `{"input":.., "expectedOutput":.., "hidden":..}`).
  - `public Map<String,Object> submit(Long problemId, Long studentId, SubmitCodeRequest request)` — loads the `CodingProblem` (404-style `RuntimeException("Problem not found")` if missing, matching the existing codebase convention of exact `RuntimeException` with a "not found" message), parses its full `testCasesJson` via `TestCaseJson.parse` (includes hidden cases — this is the one place that's intentional), calls `buildRequestBody`, `POST`s it to `/api/execution/submit` on the injected `RestClient`, and returns the parsed response body as `Map<String,Object>`. Wrap any `RestClientException` into `new RuntimeException("Could not reach the code execution service. Please try again.")` (plain `RuntimeException`, not a subclass, so the existing `GlobalExceptionHandler` returns a clean 400 instead of a raw 500).
- Add `@PostMapping("/{id}/submit")` to `ProblemController` taking `@Valid @RequestBody SubmitCodeRequest request`, resolving `studentId` from `userService.getCurrentUser().getId()` (never from the request body), delegating to the new service, returning `ResponseEntity.ok(result)`.
- `application.properties`: add `app.placement-services.base-url=${PLACEMENT_SERVICES_URL:http://localhost:8082}`.

- [ ] **Step 4: Run test to verify it passes**

Run: `cd backend && mvnw.cmd test -Dtest=ExecutionProxyServiceTest`
Expected: PASS

- [ ] **Step 5: Manual verification of the real HTTP call**

With both `backend` and `placement-services` running locally, log in as `student1`, `POST /api/problems/{id}/submit` with a known-good solution for a seeded problem, confirm a 200 with `verdict: "ACCEPTED"`, then `GET http://localhost:8082/api/execution/history/{studentId}` and confirm the submission is there.

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/lakshya/backend/config/PlacementServicesProperties.java backend/src/main/java/com/lakshya/backend/config/PlacementServicesConfig.java backend/src/main/java/com/lakshya/backend/dto/SubmitCodeRequest.java backend/src/main/java/com/lakshya/backend/service/ExecutionProxyService.java backend/src/main/java/com/lakshya/backend/PlacementMentoringApplication.java backend/src/main/java/com/lakshya/backend/controller/ProblemController.java backend/src/main/resources/application.properties backend/src/test/java/com/lakshya/backend/service/ExecutionProxyServiceTest.java
git commit -m "feat: proxy graded code submissions through the backend so hidden test cases never reach the browser"
```

### Task 4: Persistent DB for placement-services

**Files:**
- Modify: `placement-services/src/main/resources/application.properties`
- Create: `placement-services/src/main/resources/application-mysql.properties`

**Interfaces:** none (config only).

- [ ] **Step 1: Switch the default datasource to file-backed H2**

Change `spring.datasource.url` from `jdbc:h2:mem:placementdb;DB_CLOSE_DELAY=-1` to `jdbc:h2:file:./data/placement;DB_CLOSE_DELAY=-1` (mirrors the main backend's `./data/lakshya` convention).

- [ ] **Step 2: Add a MySQL profile for parity**

`application-mysql.properties`, mirroring `backend/src/main/resources/application-mysql.properties`'s structure, using database name `placement_services_execution` (not `placement_mentoring`, to avoid colliding with the main backend's database when both run against the same MySQL server):
```
spring.datasource.url=${DB_URL:jdbc:mysql://localhost:3306/placement_services_execution?createDatabaseIfNotExist=true}
spring.datasource.username=${DB_USERNAME:root}
spring.datasource.password=${DB_PASSWORD:}
```

- [ ] **Step 3: Manual verification**

Start `placement-services`, submit one graded execution, stop it, start it again, `GET /api/execution/history/{studentId}` and confirm the submission survived the restart.

- [ ] **Step 4: Commit**

```bash
git add placement-services/src/main/resources/application.properties placement-services/src/main/resources/application-mysql.properties
git commit -m "fix: persist placement-services submissions to a real file-backed DB by default"
```

### Task 5: Frontend execution clients (Run direct, Submit via backend proxy)

**Files:**
- Create: `frontend/src/api/executionClient.js`
- Modify: `frontend/src/api/endpoints.js`
- Modify: `frontend/vite.config.js`

**Interfaces:**
- Produces: `executionApi.run({studentId, problemId, language, sourceCode, testCases}) -> Promise<ExecutionResponse>`; `executionApi.history(studentId) -> Promise<Submission[]>`; `executionApi.stats(studentId) -> Promise<StudentStats>`; `problemsApi.submit(id, {language, sourceCode}) -> Promise<ExecutionResponse>` (added to the existing `problemsApi`, goes through the normal backend `request()`/8080, not the new client).

- [ ] **Step 1: Create `executionClient.js`**

Mirror `client.js`'s `request()` shape but targeting a separate base URL: `const BASE_URL = import.meta.env.VITE_EXECUTION_API_URL ?? '';`. Export `executionRequest(path, { method = 'POST', body } = {})` doing a plain `fetch` (no auth header needed — `placement-services` has none) and throwing `ApiError` (reuse the one from `client.js`) on non-2xx, same as `request()`.

- [ ] **Step 2: Add `executionApi` and `problemsApi.submit` to `endpoints.js`**

```js
export const executionApi = {
  run: (payload) => executionRequest('/api/execution/run', { body: payload }),
  history: (studentId) => executionRequest(`/api/execution/history/${studentId}`, { method: 'GET' }),
  stats: (studentId) => executionRequest(`/api/execution/stats/${studentId}`, { method: 'GET' }),
};
```
Add `submit: (id, { language, sourceCode }) => request(`/api/problems/${id}/submit`, { method: 'POST', body: { language, sourceCode } })` to the existing `problemsApi` object.

- [ ] **Step 3: Add the dev proxy entry**

In `vite.config.js`'s `server.proxy`, add `'/api/execution': 'http://localhost:8082'` alongside the existing `/api` entry (Vite matches the more specific path first).

- [ ] **Step 4: Manual verification**

Not independently testable yet (nothing calls these). Verified together with Task 6.

- [ ] **Step 5: Commit**

```bash
git add frontend/src/api/executionClient.js frontend/src/api/endpoints.js frontend/vite.config.js
git commit -m "feat: add frontend clients for the Judge0 execution service"
```

### Task 6: Wire ProblemWorkspacePage to real Run/Submit

**Files:**
- Modify: `frontend/src/pages/ProblemWorkspacePage.jsx`
- Modify: `frontend/src/data/sampleData.js`

**Interfaces:**
- Consumes: `executionApi.run`, `problemsApi.submit` (Task 5).

- [ ] **Step 1: Replace the single "Run tests" action with "Run" and "Submit"**

"Run" button: calls `executionApi.run({ studentId: user.id, problemId: problem.id, language, sourceCode: code, testCases: parseTestCases(problem).map(({input, output, hidden}) => ({input, expectedOutput: output, hidden})) })` — but since `GET /api/problems/{id}` already excludes hidden cases (Task 2), this list is already sample-only; no client-side filtering needed.
"Submit" button: calls `problemsApi.submit(problem.id, { language, sourceCode: code })` (no test cases in the request — the backend supplies them).
Both buttons are disabled while a request is in flight; both render through the same `TestResults` component.

- [ ] **Step 2: Update `TestResults` to the real `ExecutionResponse` shape**

Read `result.verdict`, `result.passed`, `result.total` for the summary line, and for each item in `result.results[]` read `r.index`, `r.hidden`, `r.passed`, `r.status`, `r.actualOutput`, `r.expectedOutput`, `r.stderr`, `r.timeSeconds` (replacing the old client-eval shape's `r.input`/`r.expected`/`r.actual`/`r.error`/`r.ms`). For a hidden-but-somehow-present result (shouldn't happen post-Task 2/3, but `r.hidden === true`), show "Hidden test case" instead of the input/expected/actual values.

- [ ] **Step 3: Remove the "needs the code evaluation service" notice**

All four languages now execute for real; delete the `lang.runnable` branch and the `notice` state tied to it.

- [ ] **Step 4: Generic stdin-reading starter code**

In `sampleData.js`, rewrite `starterCode(language, problem)` to short generic skeletons that read all of stdin and print a result, rather than the old `solve(input)` function-call stub — e.g. Python: `import sys\ndata = sys.stdin.read().split()\n# your code here\n`. Keep the per-problem hint comment (pointing at `problem.inputFormat`/`outputFormat` instead of a sample test's JSON).

- [ ] **Step 5: Plain-text Examples panel**

In `ProblemWorkspacePage.jsx`'s Examples section, replace `JSON.stringify(tc.input)`/`JSON.stringify(tc.output)` with the raw `tc.input`/`tc.output` strings (they're already plain text now, not JSON-encoded objects).

- [ ] **Step 6: Manual verification**

Run the full stack (`run_project.bat` or the three services individually). For a seeded problem, in the browser: switch through all four languages, click "Run" (confirm only sample cases shown), click "Submit" (confirm all cases run, hidden ones show "Hidden test case" with no leaked expected value), confirm a correct submission shows `ACCEPTED`.

- [ ] **Step 7: Commit**

```bash
git add frontend/src/pages/ProblemWorkspacePage.jsx frontend/src/data/sampleData.js
git commit -m "feat: judge code submissions for real via Judge0 instead of the client-side JS stand-in"
```

### Task 7: Keep the JS-only fallback for the demo build only

**Files:**
- Modify: `frontend/src/pages/ProblemWorkspacePage.jsx`

**Interfaces:**
- Consumes: `IS_DEMO` (existing, from `client.js`), `runJavaScript` (existing, `jsRunner.js` — not deleted).

- [ ] **Step 1: Branch on `IS_DEMO`**

At the top of the Run handler, `if (IS_DEMO) { /* existing runJavaScript(code, testCases, problem.timeLimit) path, JS only */ } else { /* Task 6's executionApi.run path, all languages */ }`. Submit has no demo-mode equivalent (no backend in the demo build) — keep the Submit button hidden/disabled when `IS_DEMO` is true, with a short note that grading needs the full app.

- [ ] **Step 2: Manual verification**

Build with `VITE_DEMO=true npm run build` (or run dev with the env var set), confirm JavaScript still runs client-side exactly as before, and other languages still show a "not connected" notice specific to the demo build.

- [ ] **Step 3: Commit**

```bash
git add frontend/src/pages/ProblemWorkspacePage.jsx
git commit -m "fix: keep the JS-only demo fallback working after wiring real Judge0 execution"
```

### Task 8: Real "problems solved" status (dashboard + practice page)

**Files:**
- Modify: `frontend/src/data/useStudentData.js`
- Modify: `frontend/src/pages/PracticePage.jsx`
- Modify: `frontend/src/data/progress.js`

**Interfaces:**
- Consumes: `executionApi.history(studentId)` (Task 5), `problemsApi.list()` (existing).
- Produces: `useStudentData()` gains `solvedMap` (object keyed by problem id -> `{id, title, topic, difficulty, solvedAt}`) alongside its existing `solved` array (same per-item shape as today, so `DashboardPage.jsx` needs no changes).

- [ ] **Step 1: Build the solved set from real history in `useStudentData`**

Add `problemsApi.list()` to the existing `Promise.all`. After fetching `history = await executionApi.history(user.id)`, keep the most recent `ACCEPTED` submission per `problemId` (`history` is already ordered `submittedAt` descending per `SubmissionRepository.findByStudentIdOrderBySubmittedAtDesc` — keep the first match per `problemId`). Join each against the fetched problems list by id to get `title`/`topic`/`difficulty`; build `solved` (array) and `solvedMap` (same data, keyed by id) from that join. Drop the old `progress.get(user.id).solved` / `Object.values(local.solved)` usage — `local.sampleApplications` stays as-is.

- [ ] **Step 2: Switch `PracticePage.jsx` to the hook**

Replace `const solved = progress.get(user.id).solved;` with `const { solvedMap } = useStudentData();` (import the hook) and `solved[p.id]` → `solvedMap[p.id]` at the checkmark render site. Keep `PracticePage`'s own `problemsApi.list()` call for the filterable list — a second fetch of the same data is an accepted minor duplication, not a bug.

- [ ] **Step 3: Remove dead code from `progress.js`**

Delete `markSolved` and the `solved` key from the default shape returned by `read()` — grep the codebase first (`progress.markSolved`, `progress.get(...).solved`) to confirm nothing besides what Steps 1–2 just removed still calls them. Leave `applySample`/`sampleApplications` untouched.

- [ ] **Step 4: Remove the now-dead call in `ProblemWorkspacePage.jsx`**

Delete the `progress.markSolved(user.id, problem, lang.label)` call from the Submit success path (Task 6) — real "solved" status now comes entirely from `placement-services` history, not from the editor marking it client-side.

- [ ] **Step 5: Manual verification**

As `student1`, solve a seeded problem via Submit, go to `/practice` and confirm the checkmark appears, go to `/dashboard` and confirm the "Problems solved" stat and topic breakdown reflect it.

- [ ] **Step 6: Commit**

```bash
git add frontend/src/data/useStudentData.js frontend/src/pages/PracticePage.jsx frontend/src/data/progress.js frontend/src/pages/ProblemWorkspacePage.jsx
git commit -m "fix: derive problems-solved status from real submission history instead of localStorage"
```

### Task 9: Mentor problem form gains input/output/constraints fields

**Files:**
- Modify: `frontend/src/pages/mentor/MentorContentPage.jsx`

**Interfaces:** none new — extends the existing `ProblemForm`/`EMPTY_PROBLEM`.

- [ ] **Step 1: Add the three fields**

`EMPTY_PROBLEM` gains `inputFormat: '', outputFormat: '', constraints: ''`. `ProblemForm` gains three textareas for them (sent through unchanged, same pattern as `description`). Update the `testCasesJson` textarea's placeholder to the new stdin/stdout shape: `{"testCases": [{"input": "5\n2 7 11 15\n9", "output": "0 1", "hidden": false}]}`.

- [ ] **Step 2: Manual verification**

As a mentor, create a problem filling all three new fields plus test cases; `GET /api/problems/{id}` and confirm they round-trip.

- [ ] **Step 3: Commit**

```bash
git add frontend/src/pages/mentor/MentorContentPage.jsx
git commit -m "feat: let mentors set input/output format and constraints when authoring a problem"
```

### Task 10: Seed ~20 original Easy/Medium coding problems

**Files:**
- Create: `backend/src/main/resources/seed/coding_problems.json`
- Modify: `backend/src/main/java/com/lakshya/backend/seed/SeedDataLoader.java`

**Interfaces:**
- Consumes: `TestCaseJson.toJson` (Task 1, to build the stored `testCasesJson` string from the seed file's `testCases` array).

Seed file schema (array of objects):
```json
{
  "title": "string", "description": "string", "difficulty": "EASY|MEDIUM",
  "topic": "string (e.g. ARRAYS, STRINGS, HASHING, TWO_POINTERS, SLIDING_WINDOW,
            STACKS, LINKED_LIST, SORTING, SEARCHING, RECURSION, DP)",
  "inputFormat": "string", "outputFormat": "string", "constraints": "string",
  "timeLimit": 2, "memoryLimit": 256,
  "testCases": [{"input": "string", "output": "string", "hidden": false}]
}
```

- [ ] **Step 1: Author `coding_problems.json`**

~20 original problems (not copied from LeetCode) spanning the topics listed above, each with a full statement and 4–6 test cases including at least one hidden case, matching the schema exactly.

- [ ] **Step 2: Replace the old inline seed with a loader**

Add `private void seedCodingProblems(User admin)` to `SeedDataLoader`: read `classpath:seed/coding_problems.json` via `new ClassPathResource(...)` and `ObjectMapper`, map each entry to a `CodingProblem` (using `TestCaseJson.toJson` to build `testCasesJson` from the entry's `testCases`), set `createdBy(admin)`, save. Remove the old `problem1`/`problem2` inline inserts and call the new method from `run()` instead.

- [ ] **Step 3: Manual verification**

Delete `backend/data/` (fresh DB), start the backend, `GET /api/problems` and confirm ~20 problems across the listed topics, with `testCasesJson` containing no `hidden: true` entries (Task 2's filter applies here too).

- [ ] **Step 4: Commit**

```bash
git add backend/src/main/resources/seed/coding_problems.json backend/src/main/java/com/lakshya/backend/seed/SeedDataLoader.java
git commit -m "feat: replace toy seed problems with ~20 real easy/medium coding problems"
```

---

## Phase B — MCQ quiz bank moves into the database

### Task 11: `QuizQuestion` entity and repository

**Files:**
- Create: `backend/src/main/java/com/lakshya/backend/model/QuizQuestion.java`
- Create: `backend/src/main/java/com/lakshya/backend/repository/QuizQuestionRepository.java`
- Modify: `backend/src/main/java/com/lakshya/backend/model/Quiz.java`

**Interfaces:**
- Produces: `QuizQuestion` entity (`id, quiz [FK, @JsonIgnore], questionText, optionsJson, correctOptionIndex, explanation, orderIndex, createdAt`); `QuizQuestionRepository.findByQuizIdOrderByOrderIndexAsc(Long) -> List<QuizQuestion>`, `.countByQuizId(Long) -> long`.

- [ ] **Step 1: Define `QuizQuestion`**

Same annotation style as `CodingProblem` (`@Getter @Setter @JsonIgnoreProperties({"hibernateLazyInitializer","handler"}) @NoArgsConstructor @AllArgsConstructor @Entity @Table(name="quiz_questions")`). Fields: `id` (identity), `@ManyToOne @JoinColumn(name="quiz_id") @JsonIgnore Quiz quiz`, `@Column(columnDefinition="text") @NotBlank String questionText`, `@Column(name="options_json", columnDefinition="text") @NotBlank String optionsJson`, `@Column(name="correct_option_index", nullable=false) @NotNull Integer correctOptionIndex`, `@Column(columnDefinition="text") String explanation`, `@Column(name="order_index", nullable=false) Integer orderIndex = 0`, `@Column(name="created_at", nullable=false, updatable=false) LocalDateTime createdAt = LocalDateTime.now()`.

- [ ] **Step 2: Define `QuizQuestionRepository`**

`JpaRepository<QuizQuestion, Long>` with the two derived-query methods above (Spring Data traverses the `quiz.id` property path from the method name — no `@Query` needed).

- [ ] **Step 3: Add the ignored collection to `Quiz`**

`@JsonIgnore @OneToMany(mappedBy = "quiz", cascade = CascadeType.ALL, fetch = FetchType.LAZY) private Set<QuizQuestion> questions;` — same pattern as `Quiz.quizAttempts`.

- [ ] **Step 4: Manual verification**

Not independently testable yet — verified together with Task 12.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/lakshya/backend/model/QuizQuestion.java backend/src/main/java/com/lakshya/backend/repository/QuizQuestionRepository.java backend/src/main/java/com/lakshya/backend/model/Quiz.java
git commit -m "feat: add QuizQuestion entity for DB-backed MCQ quizzes"
```

### Task 12: Options-bounds validation helper

**Files:**
- Create: `backend/src/main/java/com/lakshya/backend/util/QuizQuestionValidation.java`
- Test: `backend/src/test/java/com/lakshya/backend/util/QuizQuestionValidationTest.java`

**Interfaces:**
- Produces: `QuizQuestionValidation.validateCorrectOptionIndex(String optionsJson, Integer correctOptionIndex)` — throws `IllegalArgumentException` (handled by the existing `GlobalExceptionHandler`'s `IllegalArgumentException`... note: check Step 3 below, the existing handler catches `RuntimeException` broadly, not `IllegalArgumentException` specifically — confirm it still maps to 400, not 500, since `IllegalArgumentException` is not exactly `RuntimeException.class`) when `optionsJson` doesn't parse as a non-empty JSON array of strings, or `correctOptionIndex` is outside `[0, options.size()-1]`.

- [ ] **Step 1: Write the failing tests**

```java
class QuizQuestionValidationTest {
    @Test void acceptsIndexWithinBounds() {
        assertDoesNotThrow(() -> QuizQuestionValidation.validateCorrectOptionIndex("[\"a\",\"b\",\"c\"]", 2));
    }
    @Test void rejectsIndexAtOrAboveOptionCount() {
        assertThrows(IllegalArgumentException.class,
            () -> QuizQuestionValidation.validateCorrectOptionIndex("[\"a\",\"b\"]", 2));
    }
    @Test void rejectsNegativeIndex() {
        assertThrows(IllegalArgumentException.class,
            () -> QuizQuestionValidation.validateCorrectOptionIndex("[\"a\",\"b\"]", -1));
    }
    @Test void rejectsMalformedOptionsJson() {
        assertThrows(IllegalArgumentException.class,
            () -> QuizQuestionValidation.validateCorrectOptionIndex("not json", 0));
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `cd backend && mvnw.cmd test -Dtest=QuizQuestionValidationTest`
Expected: FAIL — class doesn't exist.

- [ ] **Step 3: Implement, and confirm the exception maps to 400**

Implement `validateCorrectOptionIndex` using Jackson to parse `optionsJson` into a `List<String>` (empty list on any parse failure, so the bounds check below naturally also rejects it). Before wiring this into the controller in Task 13, check `backend/src/main/java/com/lakshya/backend/config/GlobalExceptionHandler.java`: if it has no handler for `IllegalArgumentException` specifically, its `RuntimeException.class` handler only matches the *exact* class, so `IllegalArgumentException` would fall through to Spring's default 500. In that case, catch it in the controller (Task 13) and rethrow as `new RuntimeException(e.getMessage())` (exact class, matches the existing convention, maps to 400) instead of changing the shared handler.

- [ ] **Step 4: Run tests to verify they pass**

Run: `cd backend && mvnw.cmd test -Dtest=QuizQuestionValidationTest`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/lakshya/backend/util/QuizQuestionValidation.java backend/src/test/java/com/lakshya/backend/util/QuizQuestionValidationTest.java
git commit -m "feat: validate a quiz question's correctOptionIndex against its own options"
```

### Task 13: Quiz-question CRUD endpoints, totalQuestions sync, security

**Files:**
- Modify: `backend/src/main/java/com/lakshya/backend/controller/QuizController.java`
- Modify: `backend/src/main/java/com/lakshya/backend/config/SecurityConfig.java`

**Interfaces:**
- Consumes: `QuizQuestionRepository` (Task 11), `QuizQuestionValidation.validateCorrectOptionIndex` (Task 12).
- Produces: `GET /api/quizzes/{quizId}/questions`, `POST /api/quizzes/{quizId}/questions`, `PATCH /api/quizzes/{quizId}/questions/{id}`, `DELETE /api/quizzes/{quizId}/questions/{id}`.

- [ ] **Step 1: Add the four endpoints to `QuizController`**

`getQuestions(Long quizId)`: `quizQuestionRepository.findByQuizIdOrderByOrderIndexAsc(quizId)`, public (no auth annotation needed beyond what `SecurityConfig` grants).
`addQuestion(Long quizId, @Valid @RequestBody QuizQuestion question)`: load the `Quiz` (`RuntimeException("Quiz not found")` if missing, matching `submitQuizAttempt`'s existing convention), validate via Task 12 (catching `IllegalArgumentException` per Task 13's note if needed), set `question.setQuiz(quiz)`, `question.setOrderIndex((int) quizQuestionRepository.countByQuizId(quizId))`, save, then `quiz.setTotalQuestions((int) quizQuestionRepository.countByQuizId(quizId)); quizRepository.save(quiz);`, return 201.
`updateQuestion(Long quizId, Long questionId, @Valid @RequestBody QuizQuestion details)`: load by id (404 if missing or its `quiz.getId()` doesn't match `quizId`), validate, copy `questionText`/`optionsJson`/`correctOptionIndex`/`explanation` onto it, save, return 200.
`deleteQuestion(Long quizId, Long questionId)`: load by id (404 if missing/mismatched quiz), delete, recompute and save `quiz.totalQuestions` same as in `addQuestion`, return 204.

- [ ] **Step 2: Add `SecurityConfig` matchers**

```java
.requestMatchers(HttpMethod.GET, "/api/quizzes/*/questions").permitAll()
.requestMatchers(HttpMethod.POST, "/api/quizzes/*/questions").hasAnyRole("MENTOR", "ADMIN")
.requestMatchers(HttpMethod.PATCH, "/api/quizzes/*/questions/*").hasAnyRole("MENTOR", "ADMIN")
.requestMatchers(HttpMethod.DELETE, "/api/quizzes/*/questions/*").hasAnyRole("MENTOR", "ADMIN")
```
Add these before the existing `.anyRequest().authenticated()` line, alongside the other mentor/admin matchers.

- [ ] **Step 3: Manual verification**

As mentor: create a quiz, `POST` two questions, `GET /api/quizzes/{id}` and confirm `totalQuestions == 2`. `DELETE` one question, confirm `totalQuestions == 1`. Attempt `POST` with `correctOptionIndex: 5` against two options, confirm 400. As a student (not mentor/admin), attempt `POST` a question, confirm 403.

- [ ] **Step 4: Commit**

```bash
git add backend/src/main/java/com/lakshya/backend/controller/QuizController.java backend/src/main/java/com/lakshya/backend/config/SecurityConfig.java
git commit -m "feat: add quiz question CRUD with mentor/admin-only writes and auto-synced totalQuestions"
```

### Task 14: Seed quiz questions (2 quizzes)

**Files:**
- Create: `backend/src/main/resources/seed/quiz_questions.json`
- Modify: `backend/src/main/java/com/lakshya/backend/seed/SeedDataLoader.java`

**Interfaces:** none new.

Seed file schema (array of quizzes):
```json
{
  "title": "string", "description": "string", "durationMinutes": 20, "passingScore": 60,
  "questions": [{"questionText": "string", "options": ["string", ...], "correctOptionIndex": 0, "explanation": null}]
}
```

- [ ] **Step 1: Author `quiz_questions.json`**

Two quizzes: "Java Fundamentals" (reuse the existing ~16 Java questions currently hardcoded in `frontend/src/data/sampleData.js`'s `JAVA_QUESTIONS`) and "General Aptitude & CS Fundamentals" (reuse the existing ~10 questions in `GENERAL_QUESTIONS`) — same content, just moved into this seed file's schema.

- [ ] **Step 2: Load it in `SeedDataLoader`**

Add `private void seedQuizzesAndQuestions(User admin)`: read the JSON resource, for each quiz entry create+save a `Quiz` (`durationMinutes`, `totalQuestions = questions.size()`, `passingScore`, `createdBy(admin)`), then for each of its questions create+save a `QuizQuestion` (`optionsJson = objectMapper.writeValueAsString(entry.options())`, `orderIndex` = its position in the array). Remove the old single inline `quiz` insert and call this instead from `run()`.

- [ ] **Step 3: Manual verification**

Fresh DB, start backend, `GET /api/quizzes` (2 quizzes), `GET /api/quizzes/{id}/questions` for each (16 and 10 questions respectively, `totalQuestions` matching on the quiz itself).

- [ ] **Step 4: Commit**

```bash
git add backend/src/main/resources/seed/quiz_questions.json backend/src/main/java/com/lakshya/backend/seed/SeedDataLoader.java
git commit -m "feat: move the hardcoded MCQ quiz bank into seeded database rows"
```

### Task 15: Frontend — real quiz questions, mentor question-management UI

**Files:**
- Modify: `frontend/src/api/endpoints.js`
- Modify: `frontend/src/pages/QuizTakePage.jsx`
- Modify: `frontend/src/data/sampleData.js`
- Modify: `frontend/src/pages/mentor/MentorContentPage.jsx`

**Interfaces:**
- Produces: `quizzesApi.getQuestions(quizId)`, `.createQuestion(quizId, question)`, `.updateQuestion(quizId, questionId, question)`, `.deleteQuestion(quizId, questionId)` added to the existing `quizzesApi`.

- [ ] **Step 1: Add the four methods to `quizzesApi`**

```js
getQuestions: (quizId) => request(`/api/quizzes/${quizId}/questions`),
createQuestion: (quizId, q) => request(`/api/quizzes/${quizId}/questions`, { method: 'POST', body: q }),
updateQuestion: (quizId, id, q) => request(`/api/quizzes/${quizId}/questions/${id}`, { method: 'PATCH', body: q }),
deleteQuestion: (quizId, id) => request(`/api/quizzes/${quizId}/questions/${id}`, { method: 'DELETE' }),
```

- [ ] **Step 2: `QuizTakePage` fetches real questions**

Replace the `const questions = useMemo(() => (quiz ? questionsForQuiz(quiz) : []), [quiz]);` line: fetch `quizzesApi.getQuestions(id)` alongside the quiz in the existing `useEffect`, store in state, and build the UI's expected `{q, options, answer}` shape via a small adapter: `{ q: question.questionText, options: JSON.parse(question.optionsJson), answer: question.correctOptionIndex }`. No other change to the quiz-taking flow (scoring logic already just compares against `.answer`).

- [ ] **Step 3: Delete the hardcoded banks**

Remove `JAVA_QUESTIONS`, `GENERAL_QUESTIONS`, and `questionsForQuiz` from `sampleData.js`.

- [ ] **Step 4: Mentor `QuizForm` cleanup + question management**

In `MentorContentPage.jsx`: remove the `totalQuestions` input from `EMPTY_QUIZ`/`QuizForm` and the "not stored yet" `Alert`. Add a `QuizQuestionsPanel` (expands per quiz row in the existing list, or a dedicated modal opened from it): lists that quiz's questions (text + options, marking the correct one) via `quizzesApi.getQuestions`; an "Add question" form with a question-text field, 2–6 dynamic option text inputs (`+`/`-` buttons, minimum 2), a radio group to mark which option is correct, and an optional explanation field, submitting via `quizzesApi.createQuestion(quizId, { questionText, optionsJson: JSON.stringify(options), correctOptionIndex, explanation })`; edit (prefill the same form, `updateQuestion`) and delete (`deleteQuestion`) per listed question.

- [ ] **Step 5: Manual verification**

As a mentor: add/edit/delete a question on the "Java Fundamentals" quiz. As a student: take that quiz, confirm the change shows up and scoring still works end-to-end for both seeded quizzes.

- [ ] **Step 6: Commit**

```bash
git add frontend/src/api/endpoints.js frontend/src/pages/QuizTakePage.jsx frontend/src/data/sampleData.js frontend/src/pages/mentor/MentorContentPage.jsx
git commit -m "feat: serve MCQ quiz questions from the database and let mentors manage them"
```

---

## Phase C — HR questionnaire

### Task 16: `HRQuestion` entity, repository, controller

**Files:**
- Create: `backend/src/main/java/com/lakshya/backend/model/HRQuestion.java`
- Create: `backend/src/main/java/com/lakshya/backend/repository/HRQuestionRepository.java`
- Create: `backend/src/main/java/com/lakshya/backend/controller/HRQuestionController.java`

**Interfaces:**
- Produces: `HRQuestion` entity (`id, question, category, guidance, answerPointers, isActive, createdAt, createdBy [FK]`); `GET /api/hr-questions?category=`, `GET /api/hr-questions/{id}`, `POST /api/hr-questions`, `PATCH /api/hr-questions/{id}`, `DELETE /api/hr-questions/{id}`.

- [ ] **Step 1: Define `HRQuestion`**

Exact same style as `CodingProblem`: `@Column(columnDefinition="text") @NotBlank String question`, `@Column(nullable=false) @NotBlank String category`, `@Column(columnDefinition="text") String guidance`, `@Column(name="answer_pointers", columnDefinition="text") String answerPointers`, `@Column(name="is_active", nullable=false) boolean isActive = true`, `@Column(name="created_at", nullable=false, updatable=false) LocalDateTime createdAt = LocalDateTime.now()`, `@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="created_by") User createdBy`.

- [ ] **Step 2: Define `HRQuestionRepository`**

`findByCategory(String category) -> List<HRQuestion>`, `findAllActiveOrderByCreatedDesc() -> List<HRQuestion>` (same `@Query` style as `CodingProblemRepository`).

- [ ] **Step 3: Define `HRQuestionController`**

Mirror `ProblemController` exactly, substituting `HRQuestion`/`hrQuestionRepository`/`/api/hr-questions`: `createQuestion` (POST, sets `createdBy` from `userService.getCurrentUser()`), `getAll` (GET, optional `category` query param — if present use `findByCategory`, else `findAllActiveOrderByCreatedDesc`), `getById` (GET, 404 if missing), `updateQuestion` (PATCH, copies `question`/`category`/`guidance`/`answerPointers`), `deleteQuestion` (DELETE, hard delete, same as `ProblemController.deleteProblem`).

- [ ] **Step 4: Manual verification**

Not independently testable yet — verified together with Task 17.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/lakshya/backend/model/HRQuestion.java backend/src/main/java/com/lakshya/backend/repository/HRQuestionRepository.java backend/src/main/java/com/lakshya/backend/controller/HRQuestionController.java
git commit -m "feat: add HRQuestion entity, repository, and CRUD controller"
```

### Task 17: Security rules for HR questions

**Files:**
- Modify: `backend/src/main/java/com/lakshya/backend/config/SecurityConfig.java`

**Interfaces:** none new.

- [ ] **Step 1: Add the matchers**

```java
.requestMatchers(HttpMethod.GET, "/api/hr-questions", "/api/hr-questions/**").permitAll()
.requestMatchers(HttpMethod.POST, "/api/hr-questions").hasAnyRole("MENTOR", "ADMIN")
.requestMatchers(HttpMethod.PATCH, "/api/hr-questions/**").hasAnyRole("MENTOR", "ADMIN")
.requestMatchers(HttpMethod.DELETE, "/api/hr-questions/**").hasAnyRole("MENTOR", "ADMIN")
```

- [ ] **Step 2: Manual verification**

`GET /api/hr-questions` with no auth header succeeds. `POST /api/hr-questions` as `student1` returns 403; as `mentor1` returns 201.

- [ ] **Step 3: Commit**

```bash
git add backend/src/main/java/com/lakshya/backend/config/SecurityConfig.java
git commit -m "feat: secure HR question writes to mentors and admins"
```

### Task 18: Seed ~25 HR questions

**Files:**
- Create: `backend/src/main/resources/seed/hr_questions.json`
- Modify: `backend/src/main/java/com/lakshya/backend/seed/SeedDataLoader.java`

**Interfaces:** none new.

Seed file schema (array):
```json
{"question": "string", "category": "INTRODUCTION|STRENGTHS_WEAKNESSES|BEHAVIORAL|SITUATIONAL|COMPANY_FIT|CAREER_GOALS|HR_POLICY|SALARY_EXPECTATIONS|CLOSING", "guidance": "string", "answerPointers": "string"}
```

- [ ] **Step 1: Author `hr_questions.json`**

~25 questions spread across all 9 categories, each with real interviewer-intent guidance and bullet-style answer pointers (not a script to memorize) — including the relocation/bond/notice-period/salary questions standard to tier-3 campus HR rounds (`HR_POLICY`, `SALARY_EXPECTATIONS` categories).

- [ ] **Step 2: Load it in `SeedDataLoader`**

Add `private void seedHrQuestions(User admin)`: read the JSON resource, map each entry to an `HRQuestion` with `createdBy(admin)`, save. Call from `run()`.

- [ ] **Step 3: Manual verification**

Fresh DB, start backend, `GET /api/hr-questions` returns ~25 rows; `GET /api/hr-questions?category=HR_POLICY` returns only that category's subset.

- [ ] **Step 4: Commit**

```bash
git add backend/src/main/resources/seed/hr_questions.json backend/src/main/java/com/lakshya/backend/seed/SeedDataLoader.java
git commit -m "feat: seed the HR question bank"
```

### Task 19: Frontend HR API client

**Files:**
- Modify: `frontend/src/api/endpoints.js`

**Interfaces:**
- Produces: `hrApi.list(category?) -> Promise<HRQuestion[]>`, `.get(id)`, `.create(question)`, `.update(id, question)`, `.delete(id)`.

- [ ] **Step 1: Add `hrApi`**

```js
export const hrApi = {
  list: (category) => request('/api/hr-questions', { params: { category } }),
  get: (id) => request(`/api/hr-questions/${id}`),
  create: (q) => request('/api/hr-questions', { method: 'POST', body: q }),
  update: (id, q) => request(`/api/hr-questions/${id}`, { method: 'PATCH', body: q }),
  delete: (id) => request(`/api/hr-questions/${id}`, { method: 'DELETE' }),
};
```

- [ ] **Step 2: Commit**

```bash
git add frontend/src/api/endpoints.js
git commit -m "feat: add frontend client for the HR question bank"
```

### Task 20: Student HR Prep page + route/nav

**Files:**
- Create: `frontend/src/pages/HRPrepPage.jsx`
- Modify: `frontend/src/data/progress.js`
- Modify: `frontend/src/App.jsx`
- Modify: `frontend/src/components/Layout.jsx`

**Interfaces:**
- Consumes: `hrApi.list` (Task 19).
- Produces: `hrProgress.markPracticed(userId, questionId)`, `hrProgress.get(userId) -> Set<number>` (new, added to `progress.js` alongside the existing `progress` export — HR practice has no backend equivalent, so localStorage is the deliberate final choice here, not a stopgap).

- [ ] **Step 1: Add `hrProgress` to `progress.js`**

Same `localStorage` pattern as the existing `progress` export, own key (`lakshya_hr_progress_${userId}`), storing a plain array of practiced question ids (read back as a `Set` for `.has()` checks).

- [ ] **Step 2: Build `HRPrepPage`**

Fetch `hrApi.list()` on mount. Category filter chips (the 9 fixed categories from Global Constraints, plus "All"). Show one question at a time within the filtered set: question text, a "Show guidance" reveal (guidance + answer pointers), "Mark practiced" (calls `hrProgress.markPracticed`), Previous/Next, and a practiced-count summary (`X of Y practiced`) using `hrProgress.get(user.id)`.

- [ ] **Step 3: Route and nav**

`App.jsx`: add `<Route path="/hr-prep" element={student(<HRPrepPage />)} />` (lazy-loaded like the other pages). `Layout.jsx`: add an "HR Prep" nav link next to "Quizzes", pointing at `/hr-prep`.

- [ ] **Step 4: Manual verification**

As `student1`: browse categories, reveal guidance for a few questions, mark some practiced, refresh the page, confirm the practiced state and count persisted.

- [ ] **Step 5: Commit**

```bash
git add frontend/src/pages/HRPrepPage.jsx frontend/src/data/progress.js frontend/src/App.jsx frontend/src/components/Layout.jsx
git commit -m "feat: add student HR interview prep page"
```

### Task 21: Mentor HR Questions tab

**Files:**
- Modify: `frontend/src/pages/mentor/MentorContentPage.jsx`

**Interfaces:**
- Consumes: `hrApi` (Task 19).

- [ ] **Step 1: Add the tab**

A third tab ("HR Questions") alongside "Problems" and "Quizzes": a list (filterable by the 9 categories) fetched via `hrApi.list()`, and a create/edit form (question textarea, category `<select>` with the 9 fixed options, guidance textarea, answer-pointers textarea) using `hrApi.create`/`.update`, plus delete via `hrApi.delete`. Mirror the existing `ProblemForm`'s modal/list structure.

- [ ] **Step 2: Manual verification**

As a mentor: create, edit, and delete an HR question; confirm each change shows up immediately on the student `/hr-prep` page.

- [ ] **Step 3: Commit**

```bash
git add frontend/src/pages/mentor/MentorContentPage.jsx
git commit -m "feat: let mentors manage the HR question bank"
```

---

## Self-review notes

- **Spec coverage:** every Goals-section bullet maps to at least one task (real DB-backed content: Tasks 1/10/11/14/16/18; real Judge0 judging with Run/Submit split: Tasks 3/5/6; mentor CRUD for all three content types: Tasks 9/15/21 plus the base controllers; persistent `placement-services` DB: Task 4). Every Non-goal is respected by omission (no function-signature harness, no new `placement-services` auth, no `/api/drives` fix, no demo-build rebuild beyond Task 7's explicit preservation).
- **Hidden-test-case leak** (the builder-check finding) is closed by the combination of Task 1 (`stripHidden`), Task 2 (applies it to both GET endpoints), and Task 3 (Submit no longer sent from the browser at all).
- **Proportion:** content-authoring tasks (10, 14, 18) intentionally specify schema + counts + topic/category coverage rather than embedding the actual problem/question text, since the spec explicitly leaves exact wording to the builder.
