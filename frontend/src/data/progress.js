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
