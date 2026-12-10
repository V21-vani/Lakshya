// In-browser stand-in for the Spring Boot API, used only in demo builds
// (VITE_DEMO=true, e.g. the GitHub Pages site) where no backend is running.
// It answers the same routes with the same JSON shapes, and keeps its data in
// this browser's localStorage, so every visitor gets their own copy.

const DB_KEY = 'lakshya_demo_db';
const PASSWORD = 'password123';

const now = () => new Date().toISOString();
const daysAgo = (d) => new Date(Date.now() - d * 86400000).toISOString();
const inDays = (d) => new Date(Date.now() + d * 86400000).toISOString();
const uuid = () => (crypto.randomUUID ? crypto.randomUUID() : String(Math.random()).slice(2));

function user(id, username, role, extra = {}) {
  return {
    id, username, email: `${username}@lakshya.edu`, role, password: PASSWORD,
    profileImageUrl: null, phoneNumber: null, profileCompleted: role !== 'STUDENT', active: true, ...extra,
  };
}

// Mirrors backend/src/main/java/.../seed/SeedDataLoader.java, plus a few extra
// students and some activity so both dashboards have something to show.
function seed() {
  const users = [
    user(1, 'admin', 'ADMIN'),
    user(2, 'mentor1', 'MENTOR'),
    user(3, 'student1', 'STUDENT'),
    user(4, 'priya', 'STUDENT'),
    user(5, 'rahul', 'STUDENT'),
  ];
  const problems = [
    {
      id: 1, title: 'Two Sum Problem', description: 'Given an array, find two numbers that add up to target',
      difficulty: 'EASY', topic: 'ARRAYS',
      inputFormat: 'First line: an integer n and the target, space-separated. Second line: n space-separated integers, the array.',
      outputFormat: 'Two space-separated integers: the 0-indexed positions of the two numbers that add up to target.',
      constraints: '2 <= n <= 1000, exactly one valid answer exists.',
      timeLimit: 2, memoryLimit: 256, active: true, createdAt: daysAgo(20), createdById: 1,
      // Stdin/stdout text shape — matches the real backend's TestCaseJson format.
      testCasesJson: '{"testCases": [{"input": "4 9\\n2 7 11 15\\n", "output": "0 1", "hidden": false}]}',
    },
    {
      id: 2, title: 'Fibonacci Sequence', description: 'Calculate nth Fibonacci number',
      difficulty: 'EASY', topic: 'MATH',
      inputFormat: 'A single integer n (0-indexed, fib(0) = 0, fib(1) = 1).',
      outputFormat: 'A single integer: the nth Fibonacci number.',
      constraints: '0 <= n <= 40',
      timeLimit: 2, memoryLimit: 256, active: true, createdAt: daysAgo(20), createdById: 1,
      testCasesJson: '{"testCases": [{"input": "10\\n", "output": "55", "hidden": false}]}',
    },
  ];
  const quizzes = [
    {
      id: 1, title: 'Java Fundamentals', description: 'OOP, collections and exceptions basics.',
      durationMinutes: 20, totalQuestions: 5, passingScore: 60, active: true, createdAt: daysAgo(20), createdById: 1,
    },
  ];
  const qq = (id, quizId, questionText, options, correctOptionIndex, explanation) => ({
    id, quizId, questionText, optionsJson: JSON.stringify(options), correctOptionIndex, explanation,
    orderIndex: id - 1, createdAt: daysAgo(20),
  });
  const quizQuestions = [
    qq(1, 1, 'Which of these is NOT one of the four pillars of OOP?',
      ['Encapsulation', 'Polymorphism', 'Compilation', 'Inheritance'], 2,
      'Compilation is a build step, not an OOP pillar.'),
    qq(2, 1, 'Which collection class allows duplicate elements and preserves insertion order?',
      ['HashSet', 'ArrayList', 'TreeSet', 'HashMap'], 1,
      'ArrayList is a List, so it allows duplicates and keeps insertion order.'),
    qq(3, 1, 'Which block always executes, whether or not an exception is thrown?',
      ['try', 'catch', 'finally', 'throw'], 2,
      '"finally" runs regardless of whether the try block succeeds or throws.'),
    qq(4, 1, 'What is the superclass of every class in Java?',
      ['Object', 'Class', 'Super', 'Main'], 0,
      'Every class implicitly extends java.lang.Object.'),
    qq(5, 1, 'Which interface represents a collection that cannot contain duplicate elements?',
      ['List', 'Set', 'Map', 'Queue'], 1,
      'Set explicitly disallows duplicate elements.'),
  ];
  const hr = (id, question, category, guidance, answerPointers) => ({
    id, question, category, guidance, answerPointers, isActive: true, createdAt: daysAgo(20), createdById: 1,
  });
  const hrQuestions = [
    hr(1, 'Tell me about yourself.', 'INTRODUCTION',
      "Breaks the ice and checks how you summarize your background.",
      'Keep it under 2 minutes: current status, 2-3 key strengths with evidence, why you want this role.'),
    hr(2, 'What is your greatest strength and weakness?', 'STRENGTHS_WEAKNESSES',
      'Tests self-awareness and honesty.',
      'Pick a real strength relevant to the job; pick a real weakness and show how you are actively addressing it.'),
    hr(3, 'Tell me about a time you faced conflict with a teammate.', 'BEHAVIORAL',
      'Looks for conflict-resolution skills, usually assessed with the STAR method.',
      'Situation, Task, Action, Result — focus on what YOU did and the positive outcome.'),
    hr(4, "How would you handle a situation where you disagree with your manager's decision?", 'SITUATIONAL',
      'Checks judgment and professionalism under disagreement.',
      'Voice your concern respectfully and back it with data; ultimately show you can commit to the team decision.'),
    hr(5, 'Why do you want to work for our company?', 'COMPANY_FIT',
      'Tests whether you researched the company and are not just mass-applying.',
      'Mention specific products, values, or growth you admire, and connect them to your own goals.'),
    hr(6, 'What are your salary expectations?', 'SALARY_EXPECTATIONS',
      'Wants a realistic, researched number without underselling yourself.',
      'Give a researched range based on role and location, and emphasize flexibility.'),
    hr(7, 'Where do you see yourself in five years?', 'CAREER_GOALS',
      'Checks whether your goals align with staying and growing at the company.',
      'Describe growth within the field or role the company offers, not an unrelated goal.'),
    hr(8, 'Do you have any questions for us?', 'CLOSING',
      'Your final chance to show genuine interest and engagement.',
      'Ask about team structure, success metrics, or next steps — avoid asking about salary here.'),
  ];
  const drives = [
    {
      id: 1, companyName: 'Acme Technologies', jobTitle: 'Software Engineer Intern',
      jobDescription: 'Summer internship for final-year students.', requiredTechStacks: '["Java", "Spring Boot", "SQL"]',
      minimumScore: 60, applicationDeadline: inDays(30), createdAt: daysAgo(20), createdById: 1, active: true,
    },
  ];
  // scoreObtained is out of quizQuestions.length (5) for quiz 1.
  const attempt = (id, studentId, score, d) => ({
    id, attemptId: uuid(), studentId, quizId: 1, scoreObtained: score, maxScore: 5, timeTakenMinutes: 12,
    answersJson: JSON.stringify({ total: 5 }), status: 'COMPLETED', startedAt: daysAgo(d), completedAt: daysAgo(d),
  });
  const attempts = [attempt(1, 3, 4, 6), attempt(2, 3, 5, 2), attempt(3, 4, 4, 4), attempt(4, 5, 2, 3)];
  const applications = [
    { id: 1, applicationId: uuid(), studentId: 4, driveId: 1, status: 'SHORTLISTED', appliedAt: daysAgo(3) },
    { id: 2, applicationId: uuid(), studentId: 5, driveId: 1, status: 'PENDING', appliedAt: daysAgo(1) },
  ];
  return { users, problems, quizzes, quizQuestions, hrQuestions, drives, attempts, applications };
}

function load() {
  try {
    const raw = localStorage.getItem(DB_KEY);
    if (raw) {
      const db = JSON.parse(raw);
      // Backfill collections added by later demo-server versions (e.g. quizQuestions,
      // hrQuestions) into a DB blob a returning visitor already has in localStorage from
      // before those existed, so we don't crash on `db.quizQuestions.filter(...)` etc.
      const fresh = seed();
      for (const key of Object.keys(fresh)) {
        if (db[key] === undefined) db[key] = fresh[key];
      }
      return db;
    }
  } catch { /* storage unavailable or corrupt: start fresh */ }
  return seed();
}

function save(db) {
  try { localStorage.setItem(DB_KEY, JSON.stringify(db)); } catch { /* storage unavailable */ }
}

/** Clears this browser's demo data back to the seed. */
export function resetDemoData() {
  try { localStorage.removeItem(DB_KEY); } catch { /* storage unavailable */ }
}

// ---- Shaping records the way the real API returns them ----
const publicUser = (db, id) => {
  const u = db.users.find((x) => x.id === id);
  if (!u) return null;
  const { password: _pw, ...rest } = u;
  return rest;
};
const withCreator = (db, { createdById, ...rest }) => ({ ...rest, createdBy: publicUser(db, createdById) });
const shapeAttempt = (db, { studentId, quizId, ...rest }) => ({
  ...rest,
  student: publicUser(db, studentId),
  quiz: withCreator(db, db.quizzes.find((q) => q.id === quizId)),
});
const shapeApplication = (db, { studentId, driveId, ...rest }) => ({
  ...rest,
  student: publicUser(db, studentId),
  placementDrive: withCreator(db, db.drives.find((d) => d.id === driveId)),
});
// The real QuizQuestion entity's `quiz` field is @JsonIgnore'd entirely, so the API
// response never includes quizId — strip it here to match.
const shapeQuizQuestion = ({ quizId: _quizId, ...rest }) => rest;

class HttpError extends Error {
  constructor(status, message) { super(message); this.status = status; }
}
const nextId = (list) => list.reduce((m, x) => Math.max(m, x.id), 0) + 1;

function currentUser(db, token) {
  const id = Number(String(token || '').replace('demo.', ''));
  const u = db.users.find((x) => x.id === id);
  if (!u) throw new HttpError(401, 'Please log in again.');
  return u;
}
const isStaff = (u) => u.role === 'MENTOR' || u.role === 'ADMIN';
function requireStaff(u) {
  if (!isStaff(u)) throw new HttpError(403, 'Only mentors can do this');
}
function requireSelfOrStaff(u, studentId) {
  if (!isStaff(u) && u.id !== studentId) throw new HttpError(403, 'You can only view your own data');
}

// Each route: [method, pattern, handler(ctx)] where ctx = { db, params, query, body, me() }.
const routes = [
  ['POST', '/api/auth/login', ({ db, body }) => {
    const u = db.users.find((x) => x.username === body?.username);
    if (!u || u.password !== body?.password) throw new HttpError(401, 'Invalid username or password');
    return { token: `demo.${u.id}`, tokenType: 'Bearer', user: publicUser(db, u.id) };
  }],
  ['POST', '/api/auth/signup', ({ db, body = {} }) => {
    const { username, email, password, role = 'STUDENT' } = body;
    if (!username || !email || !password) throw new HttpError(400, 'Username, email and password are required');
    if (password.length < 6) throw new HttpError(400, 'password: size must be between 6 and 2147483647');
    if (db.users.some((x) => x.username === username)) throw new HttpError(400, 'Username already exists');
    if (db.users.some((x) => x.email === email)) throw new HttpError(400, 'Email already exists');
    const r = String(role).toUpperCase();
    if (r !== 'STUDENT' && r !== 'MENTOR') throw new HttpError(400, 'Role must be STUDENT or MENTOR');
    const u = user(nextId(db.users), username, r, { email, password, profileCompleted: false });
    db.users.push(u);
    return [201, publicUser(db, u.id)];
  }],
  ['GET', '/api/auth/me', ({ db, me }) => publicUser(db, me().id)],
  ['POST', '/api/auth/logout', () => ({ message: 'Logged out' })],

  ['GET', '/api/problems', ({ db, query }) => db.problems
    .filter((p) => p.active && (!query.topic || p.topic === query.topic))
    .map((p) => withCreator(db, p))],
  ['GET', '/api/problems/:id', ({ db, params }) => {
    const p = db.problems.find((x) => x.id === params.id);
    if (!p) throw new HttpError(404, 'Problem not found');
    return withCreator(db, p);
  }],
  ['POST', '/api/problems', ({ db, body = {}, me }) => {
    const u = me(); requireStaff(u);
    if (!body.title) throw new HttpError(400, 'title: is required');
    if (!body.difficulty) throw new HttpError(400, 'difficulty: is required');
    const p = {
      inputFormat: null, outputFormat: null, constraints: null, timeLimit: 2, memoryLimit: 256, testCasesJson: null,
      ...body, id: nextId(db.problems), active: true, createdAt: now(), createdById: u.id,
    };
    db.problems.push(p);
    return [201, withCreator(db, p)];
  }],

  ['GET', '/api/quizzes', ({ db }) => db.quizzes.filter((q) => q.active).map((q) => withCreator(db, q))],
  ['GET', '/api/quizzes/student/:id/attempts', ({ db, params, me }) => {
    requireSelfOrStaff(me(), params.id);
    return db.attempts.filter((a) => a.studentId === params.id).map((a) => shapeAttempt(db, a));
  }],
  ['GET', '/api/quizzes/:id/attempts', ({ db, params, me }) => {
    requireStaff(me());
    return db.attempts.filter((a) => a.quizId === params.id).map((a) => shapeAttempt(db, a));
  }],
  ['GET', '/api/quizzes/:id', ({ db, params }) => {
    const q = db.quizzes.find((x) => x.id === params.id);
    if (!q) throw new HttpError(404, 'Quiz not found');
    return withCreator(db, q);
  }],
  ['POST', '/api/quizzes/:id/attempt', ({ db, params, query, me }) => {
    const u = me();
    const q = db.quizzes.find((x) => x.id === params.id);
    if (!q) throw new HttpError(404, 'Quiz not found');
    for (const k of ['scoreObtained', 'timeTakenMinutes', 'answersJson']) {
      if (query[k] === undefined) throw new HttpError(400, `Missing parameter '${k}'`);
    }
    const a = {
      id: nextId(db.attempts), attemptId: uuid(), studentId: u.id, quizId: q.id,
      scoreObtained: Number(query.scoreObtained), maxScore: q.totalQuestions ?? q.passingScore,
      timeTakenMinutes: Number(query.timeTakenMinutes), answersJson: query.answersJson,
      status: 'COMPLETED', startedAt: now(), completedAt: now(),
    };
    db.attempts.push(a);
    return [201, shapeAttempt(db, a)];
  }],
  ['POST', '/api/quizzes', ({ db, body = {}, me }) => {
    const u = me(); requireStaff(u);
    // A brand-new quiz starts with zero questions — mirrors QuizController.createQuiz.
    const q = { totalQuestions: 0, ...body, id: nextId(db.quizzes), active: true, createdAt: now(), createdById: u.id };
    db.quizzes.push(q);
    return [201, withCreator(db, q)];
  }],
  ['GET', '/api/quizzes/:id/questions', ({ db, params }) => {
    if (!db.quizzes.some((q) => q.id === params.id)) throw new HttpError(404, 'Quiz not found');
    return db.quizQuestions
      .filter((q) => q.quizId === params.id)
      .sort((a, b) => a.orderIndex - b.orderIndex)
      .map(shapeQuizQuestion);
  }],
  ['POST', '/api/quizzes/:id/questions', ({ db, params, body = {}, me }) => {
    requireStaff(me());
    const quiz = db.quizzes.find((q) => q.id === params.id);
    if (!quiz) throw new HttpError(404, 'Quiz not found');
    if (!body.questionText) throw new HttpError(400, 'questionText: is required');
    if (!body.optionsJson) throw new HttpError(400, 'optionsJson: is required');
    let options = [];
    try { options = JSON.parse(body.optionsJson); } catch { /* validated below */ }
    const idx = body.correctOptionIndex;
    if (idx == null || idx < 0 || !Array.isArray(options) || idx >= options.length) {
      throw new HttpError(400, `correctOptionIndex ${idx} is out of range for ${options.length || 0} option(s)`);
    }
    const existing = db.quizQuestions.filter((q) => q.quizId === quiz.id);
    const question = {
      id: nextId(db.quizQuestions), quizId: quiz.id, questionText: body.questionText,
      optionsJson: body.optionsJson, correctOptionIndex: idx, explanation: body.explanation ?? null,
      orderIndex: existing.length, createdAt: now(),
    };
    db.quizQuestions.push(question);
    quiz.totalQuestions = existing.length + 1;
    return [201, shapeQuizQuestion(question)];
  }],
  ['PATCH', '/api/quizzes/:id/questions/:qid', ({ db, params, body = {}, me }) => {
    requireStaff(me());
    const question = db.quizQuestions.find((q) => q.id === params.qid && q.quizId === params.id);
    if (!question) throw new HttpError(404, 'Quiz question not found');
    let options = [];
    try { options = JSON.parse(body.optionsJson ?? question.optionsJson); } catch { /* validated below */ }
    const idx = body.correctOptionIndex ?? question.correctOptionIndex;
    if (idx == null || idx < 0 || !Array.isArray(options) || idx >= options.length) {
      throw new HttpError(400, `correctOptionIndex ${idx} is out of range for ${options.length || 0} option(s)`);
    }
    question.questionText = body.questionText ?? question.questionText;
    question.optionsJson = body.optionsJson ?? question.optionsJson;
    question.correctOptionIndex = idx;
    question.explanation = body.explanation ?? null;
    return shapeQuizQuestion(question);
  }],
  ['DELETE', '/api/quizzes/:id/questions/:qid', ({ db, params, me }) => {
    requireStaff(me());
    const question = db.quizQuestions.find((q) => q.id === params.qid && q.quizId === params.id);
    if (!question) throw new HttpError(404, 'Quiz question not found');
    db.quizQuestions = db.quizQuestions.filter((q) => q.id !== question.id);
    const quiz = db.quizzes.find((q) => q.id === params.id);
    if (quiz) quiz.totalQuestions = db.quizQuestions.filter((q) => q.quizId === quiz.id).length;
    return [204, undefined];
  }],

  ['GET', '/api/hr-questions', ({ db, query }) =>
    db.hrQuestions.filter((q) => q.isActive && (!query.category || q.category === query.category))],
  ['GET', '/api/hr-questions/:id', ({ db, params }) => {
    const q = db.hrQuestions.find((x) => x.id === params.id);
    if (!q) throw new HttpError(404, 'HR question not found');
    return q;
  }],
  ['POST', '/api/hr-questions', ({ db, body = {}, me }) => {
    const u = me(); requireStaff(u);
    if (!body.question) throw new HttpError(400, 'question: is required');
    if (!body.category) throw new HttpError(400, 'category: is required');
    const q = {
      guidance: null, answerPointers: null, ...body,
      id: nextId(db.hrQuestions), isActive: true, createdAt: now(), createdById: u.id,
    };
    db.hrQuestions.push(q);
    return [201, q];
  }],
  ['PATCH', '/api/hr-questions/:id', ({ db, params, body = {}, me }) => {
    requireStaff(me());
    const q = db.hrQuestions.find((x) => x.id === params.id);
    if (!q) throw new HttpError(404, 'HR question not found');
    q.question = body.question ?? q.question;
    q.category = body.category ?? q.category;
    q.guidance = body.guidance ?? null;
    q.answerPointers = body.answerPointers ?? null;
    return q;
  }],
  ['DELETE', '/api/hr-questions/:id', ({ db, params, me }) => {
    requireStaff(me());
    const q = db.hrQuestions.find((x) => x.id === params.id);
    if (!q) throw new HttpError(404, 'HR question not found');
    db.hrQuestions = db.hrQuestions.filter((x) => x.id !== q.id);
    return [204, undefined];
  }],

  ['POST', '/api/applications', ({ db, body = {}, me }) => {
    const u = me();
    const driveId = body.placementDrive?.id;
    if (!driveId) throw new HttpError(400, 'placementDrive.id is required');
    if (!db.drives.some((d) => d.id === driveId)) throw new HttpError(404, 'Placement drive not found');
    const a = { id: nextId(db.applications), applicationId: uuid(), studentId: u.id, driveId, status: 'PENDING', appliedAt: now() };
    db.applications.push(a);
    return [201, shapeApplication(db, a)];
  }],
  ['GET', '/api/applications/student/:id', ({ db, params, me }) => {
    requireSelfOrStaff(me(), params.id);
    return db.applications.filter((a) => a.studentId === params.id).map((a) => shapeApplication(db, a));
  }],
  ['GET', '/api/applications/drive/:id', ({ db, params, me }) => {
    requireStaff(me());
    return db.applications.filter((a) => a.driveId === params.id).map((a) => shapeApplication(db, a));
  }],
  ['PATCH', '/api/applications/:id/status', ({ db, params, query, me }) => {
    requireStaff(me());
    const a = db.applications.find((x) => x.id === params.id);
    if (!a) throw new HttpError(404, 'Application not found');
    a.status = query.status;
    return shapeApplication(db, a);
  }],
  // No /api/drives route, same as the real backend: the app falls back to sample drives.
];

function match(pattern, path) {
  const p = pattern.split('/');
  const s = path.split('/');
  if (p.length !== s.length) return null;
  const params = {};
  for (let i = 0; i < p.length; i += 1) {
    if (p[i].startsWith(':')) {
      const n = Number(s[i]);
      if (!Number.isInteger(n)) return null;
      params[p[i].slice(1)] = n;
    } else if (p[i] !== s[i]) {
      return null;
    }
  }
  return params;
}

/** Handles one request and returns a real Response, so the caller treats it like fetch(). */
export async function handleDemoRequest(url, { method = 'GET', headers = {}, body } = {}) {
  await new Promise((r) => setTimeout(r, 120)); // feel like a network call
  const { pathname, searchParams } = new URL(url);
  const path = pathname.slice(pathname.indexOf('/api/'));
  const db = load();
  const json = (status, data) => new Response(data === undefined ? '' : JSON.stringify(data), {
    status, headers: { 'Content-Type': 'application/json' },
  });

  for (const [m, pattern, handler] of routes) {
    if (m !== method) continue;
    const params = match(pattern, path);
    if (!params) continue;
    try {
      const token = (headers.Authorization || '').replace('Bearer ', '');
      const result = handler({
        db, params, query: Object.fromEntries(searchParams), body: body ? JSON.parse(body) : undefined,
        me: () => currentUser(db, token),
      });
      if (method !== 'GET') save(db);
      return Array.isArray(result) && typeof result[0] === 'number' && result.length === 2
        ? json(result[0], result[1])
        : json(200, result);
    } catch (e) {
      if (e instanceof HttpError) return json(e.status, { error: e.message });
      return json(500, { error: 'Something went wrong' });
    }
  }
  return json(404, { error: 'Not found' });
}
