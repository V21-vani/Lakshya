// The student's self-entered details used by the eligibility engine (placement-services).
// Stored in this browser only, one entry per user, so no backend tables change.

const key = (userId) => `lakshya_eligibility_profile_${userId}`;

export const EMPTY_PROFILE = {
  cgpa: '',
  backlogs: '',
  aptitudeScore: '',
  codingScore: '',
  problemsSolved: '',
  skills: [],
};

export const eligibilityProfile = {
  get(userId) {
    try {
      const saved = JSON.parse(localStorage.getItem(key(userId)));
      return saved ? { ...EMPTY_PROFILE, ...saved } : null;
    } catch {
      return null;
    }
  },
  save(userId, profile) {
    try { localStorage.setItem(key(userId), JSON.stringify({ ...profile, updatedAt: new Date().toISOString() })); } catch { /* storage unavailable */ }
  },
};

const num = (v) => (v === '' || v === null || v === undefined ? null : Number(v));

/** Builds the StudentProfile record placement-services expects. */
export function toStudentProfile(user, profile) {
  return {
    studentId: user.id,
    name: user.fullName || user.name || user.username,
    email: user.email || null,
    aptitudeScore: num(profile.aptitudeScore),
    codingScore: num(profile.codingScore),
    problemsSolved: num(profile.problemsSolved),
    cgpa: num(profile.cgpa),
    backlogs: num(profile.backlogs),
    skills: profile.skills,
  };
}

/** Field rules, checked before saving. Returns { field: message }. */
export function validateProfile(p) {
  const errors = {};
  const range = (field, label, min, max, integer = false) => {
    if (p[field] === '') return;
    const n = Number(p[field]);
    if (Number.isNaN(n) || n < min || n > max || (integer && !Number.isInteger(n))) {
      errors[field] = `${label} must be ${integer ? 'a whole number ' : ''}between ${min} and ${max}.`;
    }
  };
  if (p.cgpa === '') errors.cgpa = 'CGPA is required.';
  else range('cgpa', 'CGPA', 0, 10);
  if (p.backlogs === '') errors.backlogs = 'Enter 0 if you have no backlogs.';
  else range('backlogs', 'Backlogs', 0, 50, true);
  range('aptitudeScore', 'Aptitude score', 0, 100);
  range('codingScore', 'Coding score', 0, 100);
  range('problemsSolved', 'Problems solved', 0, 100000, true);
  if (p.skills.length === 0) errors.skills = 'Add at least one skill.';
  return errors;
}
