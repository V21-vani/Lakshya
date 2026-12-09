# Real question banks, real judging, HR prep — design

## Intent

Lakshya's practice content is currently either trivial seed data (two toy
coding problems) or entirely fake: the MCQ "quiz" bank is hardcoded in the
React bundle and never touches the database, and the code editor's "Run"
button is a client-side JS `eval` stand-in — Python/Java/C++ don't run at
all even though a complete Judge0 integration already exists, unused, in
`placement-services`. None of this feels like real interview prep.

The goal: give students a real, DB-backed bank of Easy/Medium coding
problems pitched at tier-3 campus drives, make the code editor actually
judge submissions in all four languages via the existing Judge0 service,
move the MCQ quiz bank into the database with mentor-authored questions,
and add a new HR-questionnaire feature so students also get a feel for
the HR round. Mentors get CRUD for all three content types from the
mentor portal.

## Goals

- Every piece of practice content (coding problems, quiz questions, HR
  questions) is a real row in a real database — nothing hardcoded in the
  frontend bundle.
- Coding submissions are actually compiled and run (Judge0) in all four
  supported languages, with a real Run (sample cases) / Submit (all
  cases, graded, stored) split.
- A curated bank of ~20 original Easy/Medium problems covering the
  topics tier-3 drives actually screen on, each with multiple real test
  cases (including hidden ones).
- A new HR-questionnaire feature: categorized behavioral/HR questions
  with guidance on what a good answer covers, browsable by students,
  authored by mentors.
- Mentors can create/edit/delete coding problems, quiz questions (per
  quiz), and HR questions from the mentor portal — no code changes
  needed to add content going forward.
- `placement-services` (Judge0 + submissions) persists to a real file-
  backed DB by default instead of in-memory H2, so submission history
  survives a restart, matching the main backend's convention.

## Non-goals / anti-goals

- Not building a LeetCode-style function-signature harness per language.
  Judging stays stdin/stdout based (what the existing Judge0 service
  already does) — a problem's Input/Output Format fields tell the
  student how to read/write, same as Codeforces/HackerRank-style judges.
- Not touching the MCQ *scoring* trust model: the client still computes
  the score and posts it (as today) rather than adding server-side
  grading. Moving questions into the DB fixes the hardcoding, not this.
- Not adding authentication to `placement-services` itself, and not
  fixing the `studentId`-is-trusted model for the (now sample-cases-only)
  direct "Run" call. Flagging as a known gap, not fixed here.
- Not fixing the `/api/drives` sample-data fallback in `drivesApi` — a
  separate, already-flagged gap unrelated to this request.
- Not deploying `placement-services` anywhere, and not touching the
  GitHub Pages demo build's backend-free design. Both stay local-dev /
  demo-only, as they are today — deployment is explicitly out of scope
  for this change.

## Constraints

- Judge0 defaults to the free public `ce.judge0.com` instance, which is
  rate-limited. Fine for dev/demo; a real deployment would want a
  RapidAPI key (already supported via `judge0.api-key`).
- `placement-services` and the main backend are separate services with
  separate databases. Problem content (with test cases) lives in the
  main backend; `placement-services` only executes — the full test-case
  contract is `CodeExecutionDtos.TestCase` (`input`, `expectedOutput`,
  `hidden`), which either the browser or the backend can send on a
  student's behalf (see Hidden test cases below).

## Approach considered

Only one real fork existed (confirmed with you): stdin/stdout + wire the
existing Judge0 service, vs. building a from-scratch per-language
function-call harness, vs. leaving JS-only client eval. Picked the
first — it reuses real, working infrastructure instead of building a
parallel system, and is the only option that makes Python/Java/C++
actually run.

## Hidden test cases: Run vs. Submit paths differ

A builder-check flagged that with real hidden test cases (unlike the two
toy problems today), a naive "browser sends every test case to
`placement-services`" design would leak hidden expected-output straight
into the network tab — both in the execution request itself and, worse,
in the public `GET /api/problems/{id}` response that the editor already
loads. Closing this (your call: option 2) means two linked changes:

- **"Run"** (sample cases, nothing saved) stays a **direct browser →
  `placement-services`** call, but only ever carries non-hidden test
  cases — nothing new is exposed, since visible cases are visible by
  definition.
- **"Submit"** (all cases incl. hidden, graded + stored) goes through a
  **new main-backend proxy**: `POST /api/problems/{id}/submit`
  (student-authenticated via existing JWT; `studentId` comes from the
  token, not the request body). The backend loads the problem's full
  `testCasesJson` server-side, forwards an `ExecutionRequest` to
  `placement-services`' `/api/execution/submit`, and relays back the
  (already hidden-redacted-by-`Judge0Service`) `ExecutionResponse`. The
  browser never receives or sends hidden test-case content for Submit.
- Proxying Submit only works if hidden cases also stop leaking through
  `GET /api/problems`/`GET /api/problems/{id}` — so those responses now
  **strip hidden entries out of `testCasesJson` before serializing**.
  Students only ever see non-hidden cases, in the Examples panel and
  everywhere else; the backend's internal read (for the Submit proxy)
  goes straight to the repository, bypassing that filter.

## Data model

### `CodingProblem` (existing entity, content replaced not restructured)
No schema change. `testCasesJson` changes shape from the old ad-hoc
`{"testCases":[{"input": {...}, "output": ...}]}` object form to plain
stdin/stdout text, matching what `placement-services`'s `TestCase`
record expects:
```json
{"testCases": [
  {"input": "5\n2 7 11 15\n9", "output": "0 1", "hidden": false},
  {"input": "3\n1 2 3\n10", "output": "-1 -1", "hidden": true}
]}
```
`inputFormat`/`outputFormat`/`constraints` (already columns, currently
unused by the mentor form) start getting populated — they're what tells
the student how to parse stdin / format stdout. The mentor `ProblemForm`
gets fields for all three, plus a per-test-case `hidden` checkbox.

### `QuizQuestion` (new entity)
```
id, quiz (FK, ManyToOne), questionText (text),
optionsJson (text, JSON array of option strings),
correctOptionIndex (int), explanation (text, nullable),
orderIndex (int), createdAt
```
`Quiz.totalQuestions` stays as a column (existing frontend code reads
it) but becomes server-managed: the quiz service recalculates it to
`questions.size()` whenever a question is added or removed, instead of
being a free-typed mentor input. `Quiz` gets a `@JsonIgnore` lazy
`questions` collection, same pattern as its existing `quizAttempts`.

### `HRQuestion` (new entity, new table, main backend)
```
id, question (text), category (string — one of INTRODUCTION,
STRENGTHS_WEAKNESSES, BEHAVIORAL, SITUATIONAL, COMPANY_FIT,
CAREER_GOALS, HR_POLICY, SALARY_EXPECTATIONS, CLOSING),
guidance (text — what the interviewer is actually evaluating),
answerPointers (text — bullet-style pointers for a strong answer,
not a script to memorize), isActive, createdAt, createdBy (FK User)
```
Same shape and conventions as `CodingProblem` (soft-delete via
`isActive`, `createdBy` audit field).

## API surface

Main backend (JWT-secured, same `SecurityConfig` convention: GET public,
mutations restricted to `MENTOR`/`ADMIN`):

- `GET /api/quizzes/{quizId}/questions` — list a quiz's questions
  (public GET, same trust level problems already have)
- `POST /api/quizzes/{quizId}/questions` — add one (mentor/admin)
- `PATCH /api/quizzes/{quizId}/questions/{id}` — edit (mentor/admin)
- `DELETE /api/quizzes/{quizId}/questions/{id}` — remove (mentor/admin)
- `GET /api/hr-questions?category=` — list, optional category filter
- `GET /api/hr-questions/{id}`
- `POST /api/hr-questions` (mentor/admin)
- `PATCH /api/hr-questions/{id}` (mentor/admin)
- `DELETE /api/hr-questions/{id}` (mentor/admin)
- `POST /api/problems/{id}/submit` (new — authenticated student) — body
  `{ language, sourceCode }`; proxies to `placement-services`'
  `/api/execution/submit` with the full test-case set read server-side,
  and returns its `ExecutionResponse` unchanged. Needs a `WebClient`
  (or `RestClient`) bean pointed at `placement-services`, base URL
  configurable via `app.placement-services.base-url`
  (`PLACEMENT_SERVICES_URL` env var), default `http://localhost:8082`.
- `GET /api/problems`/`GET /api/problems/{id}` — unchanged routes, but
  the response now excludes any test case with `hidden: true`.

`placement-services` keeps its existing `/api/execution/run`,
`/api/execution/submit`, `/api/execution/history/{studentId}`,
`/api/execution/stats/{studentId}` unchanged. `run`, `history`, and
`stats` get called directly from the browser (no hidden-data exposure
to proxy against); `submit` is now reached only via the backend proxy
above, never directly from the frontend.

## Frontend changes

- **`ProblemWorkspacePage`**: "Run" calls a new `executionApi.run` that
  hits `placement-services` directly with the (non-hidden-only) test
  cases already on the loaded problem. "Submit" calls a new
  `problemsApi.submit(id, { language, sourceCode })` that hits the new
  backend proxy instead — no test cases in the request at all, the
  backend supplies them. `runJavaScript`/`jsRunner.js` stop being used
  in the real app (kept only for the `IS_DEMO` build, see below).
  Starter code templates become generic stdin-reading skeletons per
  language rather than the `solve(input)` function-call stub.
- **GitHub Pages demo build**: `jsRunner.js` is *not* deleted — it's
  kept as the `IS_DEMO`-only code path (JS still runs client-side there,
  same as today; Python/Java/C++ still show the "not connected" notice
  in that build specifically, since the demo has no backend at all).
  The real app never uses it.
- **Dashboard / `PracticePage` "solved" status**: switches from the
  `localStorage`-based `progress.markSolved` to the real
  `GET /api/execution/stats/{studentId}` / `history/{studentId}` calls
  (direct to `placement-services`, student's own id, nothing hidden
  involved) — a problem counts as solved when history has an `ACCEPTED`
  submission for it. `progress.js` keeps `markSolved`/`solved` only if
  still needed for something else (currently nothing), otherwise that
  part of it is deleted; the sample-drive-application caching in the
  same file is unrelated and stays as-is.
- **`QuizTakePage`**: fetches real questions via the new endpoint instead
  of `questionsForQuiz()`. `sampleData.js` loses `JAVA_QUESTIONS`,
  `GENERAL_QUESTIONS`, and `questionsForQuiz` entirely.
- **New `HRPrepPage`**: category filter chips, one question at a time,
  reveal guidance + pointers, mark practiced (localStorage, same pattern
  `progress.js` already uses for solved problems — no backend attempt
  tracking needed since there's nothing to grade).
- **`MentorContentPage`**: `QuizForm` drops the manual "Total Questions"
  input (now server-derived) and its "not stored yet" notice; gets a
  per-quiz "Manage questions" view (add/edit/delete MCQ items: text,
  2–6 options, which one's correct, optional explanation). New "HR
  Questions" tab mirrors the Problems tab (list + create/edit/delete
  form: question, category select, guidance, answer pointers).
- New nav entry + route (`/hr-prep`) for students, alongside Practice
  and Quizzes.

## Persistence

`placement-services/application.properties` default datasource changes
from `jdbc:h2:mem:placementdb` to a file-backed H2 DB (`./data/placement`,
mirroring the main backend's `./data/lakshya`), plus a new
`application-mysql.properties` profile for parity with the main backend,
so submission history survives restarts by default.

## Content plan

~20 original Easy/Medium problems (written fresh, not copied from
LeetCode) spanning the topics tier-3 drives actually screen on: arrays,
strings, hashing, two-pointer, sliding window, stacks, basic linked
lists, sorting/searching, basic recursion/DP. Each gets a full
statement (description, input/output format, constraints) and 4–6 real
stdin/stdout test cases with at least one hidden case.

~25 HR questions across the categories above, including the
relocation/bond/notice-period/salary questions that are a standard part
of tier-3 HR rounds, each with interviewer-intent guidance and answer
pointers (not scripted answers).

The existing MCQ content in `sampleData.js` (Java fundamentals + general
CS/aptitude questions) is reused as seed content for `QuizQuestion` rows
rather than rewritten from scratch — it just moves from the frontend
bundle into the database. The general/aptitude bank currently has no
`Quiz` of its own (today it's served as a fallback for any non-Java
quiz title); the seed data adds a second `Quiz` ("General Aptitude & CS
Fundamentals") to hold those ~10 questions, alongside the existing
"Java Fundamentals" quiz.

## What's left to the builder

- Exact final list/wording of the ~20 coding problems and ~25 HR
  questions (content authoring, not a design decision).
- Exact option-count UI (2–6) and validation details in the mentor
  quiz-question form.
- Whether `HRPrepPage` shows a practiced-count badge on the student
  dashboard (nice-to-have, not required for the feature to work).
