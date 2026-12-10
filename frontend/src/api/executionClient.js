// Thin fetch wrapper for the placement-services Judge0 execution API.
// In dev, Vite proxies /api/execution to http://localhost:8082 (see vite.config.js).
// Set VITE_EXECUTION_API_URL to point at a different service (e.g. a deployed one).

import { ApiError } from './client';

const BASE_URL = import.meta.env.VITE_EXECUTION_API_URL ?? '';

export async function executionRequest(path, { method = 'POST', body } = {}) {
  const url = new URL(BASE_URL + path, window.location.origin);

  const headers = {};
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  const init = { method, headers, body: body !== undefined ? JSON.stringify(body) : undefined };
  let res;
  try {
    res = await fetch(url, init);
  } catch {
    throw new ApiError(BASE_URL
      ? 'Cannot reach the execution service. It may be waking up; try again in a minute.'
      : 'Cannot reach the execution service. Is placement-services running on port 8082?', 0);
  }

  const text = await res.text();
  let data = null;
  if (text) {
    try { data = JSON.parse(text); } catch { data = text; }
  }

  if (!res.ok) {
    const message = (data && (data.message || data.error)) || `Request failed (${res.status})`;
    throw new ApiError(message, res.status);
  }
  return data;
}
