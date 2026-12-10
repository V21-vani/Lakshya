// Per-user sample-application bookmarks kept in the browser (DrivesPage's "apply" demo flow).
// Wrapped in try/catch because storage can be unavailable (private windows, blocked cookies).

const key = (userId) => `lakshya_progress_${userId}`;

function read(userId) {
  try {
    return JSON.parse(localStorage.getItem(key(userId))) || { sampleApplications: {} };
  } catch {
    return { sampleApplications: {} };
  }
}

function write(userId, data) {
  try { localStorage.setItem(key(userId), JSON.stringify(data)); } catch { /* ignore */ }
}

export const progress = {
  get: read,
  applySample(userId, drive) {
    const data = read(userId);
    data.sampleApplications[drive.id] = {
      id: `sample-${drive.id}`, status: 'PENDING', appliedAt: new Date().toISOString(),
      placementDrive: drive, sample: true,
    };
    write(userId, data);
  },
};

// Per-user "which HR prep questions have I looked at" bookmarks (HRPrepPage).
// HR practice has no backend grading, so this client-side list is the whole
// progress model — not a stopgap for a future server-side tracker.

const hrKey = (userId) => `lakshya_hr_progress_${userId}`;

function readHrIds(userId) {
  try {
    return JSON.parse(localStorage.getItem(hrKey(userId))) || [];
  } catch {
    return [];
  }
}

function writeHrIds(userId, ids) {
  try { localStorage.setItem(hrKey(userId), JSON.stringify(ids)); } catch { /* ignore */ }
}

export const hrProgress = {
  get(userId) {
    return new Set(readHrIds(userId));
  },
  markPracticed(userId, questionId) {
    const ids = readHrIds(userId);
    if (!ids.includes(questionId)) {
      ids.push(questionId);
      writeHrIds(userId, ids);
    }
  },
};
