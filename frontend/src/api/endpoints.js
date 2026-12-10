import { request, ApiError } from './client';
import { executionRequest } from './executionClient';
import { SAMPLE_DRIVES } from '../data/sampleData';

// ---- Auth ----
export const authApi = {
  login: (username, password) => request('/api/auth/login', { method: 'POST', body: { username, password }, auth: false }),
  signup: (data) => request('/api/auth/signup', { method: 'POST', body: data, auth: false }),
  me: () => request('/api/auth/me'),
};

// ---- Coding problems ----
export const problemsApi = {
  list: (topic) => request('/api/problems', { params: { topic } }),
  get: (id) => request(`/api/problems/${id}`),
  create: (problem) => request('/api/problems', { method: 'POST', body: problem }),
  submit: (id, { language, sourceCode }) => request(`/api/problems/${id}/submit`, { method: 'POST', body: { language, sourceCode } }),
};

// ---- Code execution (placement-services) ----
export const executionApi = {
  run: (payload) => executionRequest('/api/execution/run', { body: payload }),
  history: (studentId) => executionRequest(`/api/execution/history/${studentId}`, { method: 'GET' }),
  stats: (studentId) => executionRequest(`/api/execution/stats/${studentId}`, { method: 'GET' }),
};

// ---- Quizzes ----
export const quizzesApi = {
  list: () => request('/api/quizzes'),
  get: (id) => request(`/api/quizzes/${id}`),
  submitAttempt: (quizId, { scoreObtained, timeTakenMinutes, answersJson }) =>
    request(`/api/quizzes/${quizId}/attempt`, {
      method: 'POST',
      params: { scoreObtained, timeTakenMinutes, answersJson },
    }),
  attemptsByStudent: (studentId) => request(`/api/quizzes/student/${studentId}/attempts`),
  attemptsByQuiz: (quizId) => request(`/api/quizzes/${quizId}/attempts`),
  create: (quiz) => request('/api/quizzes', { method: 'POST', body: quiz }),
  getQuestions: (quizId) => request(`/api/quizzes/${quizId}/questions`),
  createQuestion: (quizId, q) => request(`/api/quizzes/${quizId}/questions`, { method: 'POST', body: q }),
  updateQuestion: (quizId, id, q) => request(`/api/quizzes/${quizId}/questions/${id}`, { method: 'PATCH', body: q }),
  deleteQuestion: (quizId, id) => request(`/api/quizzes/${quizId}/questions/${id}`, { method: 'DELETE' }),
};

// ---- Applications ----
export const applicationsApi = {
  apply: (driveId) => request('/api/applications', { method: 'POST', body: { placementDrive: { id: driveId } } }),
  byStudent: (studentId) => request(`/api/applications/student/${studentId}`),
  byDrive: (driveId) => request(`/api/applications/drive/${driveId}`),
  updateStatus: (id, status) => request(`/api/applications/${id}/status`, { method: 'PATCH', params: { status } }),
};

// ---- HR question bank ----
export const hrApi = {
  list: (category) => request('/api/hr-questions', { params: { category } }),
  get: (id) => request(`/api/hr-questions/${id}`),
  create: (q) => request('/api/hr-questions', { method: 'POST', body: q }),
  update: (id, q) => request(`/api/hr-questions/${id}`, { method: 'PATCH', body: q }),
  delete: (id) => request(`/api/hr-questions/${id}`, { method: 'DELETE' }),
};

// ---- Placement drives ----
// The backend does not expose a drive-listing endpoint yet. We try it first and
// fall back to sample data, so this page keeps working until it lands.
export const DRIVES_ENDPOINT = '/api/drives';

export const drivesApi = {
  async list() {
    try {
      const drives = await request(DRIVES_ENDPOINT);
      return { drives, isSample: false };
    } catch (e) {
      if (e instanceof ApiError && (e.status === 404 || e.status === 401 || e.status === 403 || e.status === 405)) {
        return { drives: SAMPLE_DRIVES, isSample: true };
      }
      throw e;
    }
  },
};

// ---- Live job listings (JSearch, served by placement-services on port 8082) ----
// In dev, Vite proxies /api/jobs there. Set VITE_PLACEMENT_URL when it runs elsewhere.
const PLACEMENT_URL = import.meta.env.VITE_PLACEMENT_URL ?? '';
export const jobsApi = {
  search: ({ query, location, datePosted, remoteOnly }) =>
    request('/api/jobs/search', {
      auth: false,
      base: PLACEMENT_URL,
      params: { query, location, datePosted, remoteOnly: remoteOnly ? 'true' : undefined },
    }),
};

// ---- Eligibility engine (placement-services) ----
export const eligibilityApi = {
  checkDrives: (student, drives) =>
    request('/api/eligibility/check-drives', { method: 'POST', auth: false, base: PLACEMENT_URL, body: { student, drives } }),
};

// ---- PDF reports (placement-services) ----
// request() parses JSON, so the PDF is fetched directly and returned as a Blob.
export const reportsApi = {
  async readinessPdf(student, drives) {
    let res;
    try {
      res = await fetch(new URL(PLACEMENT_URL + '/api/reports/readiness', window.location.origin), {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ student, drives }),
      });
    } catch {
      throw new ApiError('Cannot reach the report service. Is placement-services running on port 8082?', 0);
    }
    if (!res.ok) {
      let message = `Report failed (${res.status})`;
      try { message = (await res.json()).error || message; } catch { /* not JSON */ }
      throw new ApiError(message, res.status);
    }
    return res.blob();
  },
};
