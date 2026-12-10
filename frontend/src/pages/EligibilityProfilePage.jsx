import { useEffect, useMemo, useState } from 'react';
import { CheckCircle2, FileDown, Plus, Save, X, XCircle } from 'lucide-react';
import { drivesApi, eligibilityApi, reportsApi } from '../api/endpoints';
import { useAuth } from '../context/AuthContext';
import { useStudentData } from '../data/useStudentData';
import { EMPTY_PROFILE, eligibilityProfile, toStudentProfile, validateProfile } from '../data/eligibilityProfile';
import { Alert, Badge, EmptyState, Loader, PageHeader, formatDate } from '../components/ui';

const parseStack = (s) => {
  try { return JSON.parse(s || '[]'); } catch { return s ? s.split(',').map((x) => x.trim()) : []; }
};
const numOrNull = (v) => (v === undefined || v === null || v === '' ? null : Number(v));

/** Maps a drive from the main backend onto the DriveCriteria record placement-services expects. */
function toCriteria(d) {
  const skills = parseStack(d.requiredTechStacks);
  return {
    driveId: d.id,
    companyName: d.companyName,
    // The drive's minimum score is the readiness/aptitude bar students see on the Drives page.
    minAptitudeScore: numOrNull(d.minAptitudeScore ?? d.minimumScore),
    minCodingScore: numOrNull(d.minCodingScore),
    minProblemsSolved: numOrNull(d.minProblemsSolved),
    minCgpa: numOrNull(d.minCgpa),
    maxBacklogs: numOrNull(d.maxBacklogs),
    requiredSkills: skills.length ? skills : null,
    minSkillMatchPercent: numOrNull(d.minSkillMatchPercent),
  };
}

function Field({ label, hint, error, children }) {
  return (
    <label className="block text-xs font-medium text-slate-500">
      {label}
      {children}
      {error ? <span className="mt-1 block text-red-600">{error}</span> : hint && <span className="mt-1 block font-normal text-slate-400">{hint}</span>}
    </label>
  );
}

function SkillsInput({ skills, onChange, suggestions, error }) {
  const [text, setText] = useState('');
  const add = (raw) => {
    const parts = raw.split(',').map((s) => s.trim()).filter(Boolean);
    const lower = new Set(skills.map((s) => s.toLowerCase()));
    const next = [...skills];
    parts.forEach((p) => { if (!lower.has(p.toLowerCase())) { next.push(p); lower.add(p.toLowerCase()); } });
    onChange(next);
    setText('');
  };
  const missing = suggestions.filter((s) => !skills.some((k) => k.toLowerCase() === s.toLowerCase()));
  return (
    <div className="text-xs font-medium text-slate-500">
      Skills
      <div className="mt-1 flex gap-2">
        <input className="input" value={text} placeholder="Type a skill and press Enter (e.g. Java)"
          onChange={(e) => setText(e.target.value)}
          onKeyDown={(e) => { if ((e.key === 'Enter' || e.key === ',') && text.trim()) { e.preventDefault(); add(text); } }} />
        <button type="button" className="btn-secondary shrink-0 px-3" onClick={() => text.trim() && add(text)} aria-label="Add skill"><Plus className="h-4 w-4" /></button>
      </div>
      {error && <span className="mt-1 block text-red-600">{error}</span>}
      {skills.length > 0 && (
        <div className="mt-2 flex flex-wrap gap-1.5">
          {skills.map((s) => (
            <span key={s} className="inline-flex items-center gap-1 rounded-full bg-white px-2.5 py-0.5 text-xs font-semibold text-ink ring-1 ring-cream-300">
              {s}
              <button type="button" onClick={() => onChange(skills.filter((k) => k !== s))} aria-label={`Remove ${s}`} className="opacity-60 hover:opacity-100"><X className="h-3 w-3" /></button>
            </span>
          ))}
        </div>
      )}
      {missing.length > 0 && (
        <p className="mt-2 font-normal text-slate-400">
          Skills drives ask for:{' '}
          {missing.map((s, i) => (
            <span key={s}>
              {i > 0 && ', '}
              <button type="button" className="link" onClick={() => add(s)}>{s}</button>
            </span>
          ))}
        </p>
      )}
    </div>
  );
}

function DriveResult({ r }) {
  return (
    <div className="card p-5">
      <div className="flex items-start justify-between gap-3">
        <div>
          <h3 className="font-semibold text-ink">{r.companyName}</h3>
          <p className="text-xs text-slate-500">Readiness {r.readinessPercent}%</p>
        </div>
        {r.eligible ? <Badge color="green"><CheckCircle2 className="h-3 w-3" />Eligible</Badge>
          : <Badge color="red"><XCircle className="h-3 w-3" />Not eligible</Badge>}
      </div>
      <div className="mt-3 h-1.5 overflow-hidden rounded-full bg-cream-200">
        <div className={`h-full ${r.eligible ? 'bg-emerald-500' : 'bg-brand-400'}`} style={{ width: `${r.readinessPercent}%` }} />
      </div>
      {r.checks.length === 0 ? (
        <p className="mt-3 text-sm text-slate-500">This drive sets no criteria.</p>
      ) : (
        <ul className="mt-3 space-y-1.5 text-sm">
          {r.checks.map((c) => (
            <li key={c.criterion} className="flex items-center justify-between gap-3">
              <span className="inline-flex items-center gap-1.5 text-slate-700">
                {c.passed ? <CheckCircle2 className="h-4 w-4 text-emerald-600" /> : <XCircle className="h-4 w-4 text-red-500" />}
                {c.criterion}
              </span>
              <span className="text-xs text-slate-500">yours {c.actual} · needs {c.required}</span>
            </li>
          ))}
        </ul>
      )}
      {r.missingSkills.length > 0 && (
        <p className="mt-3 text-xs text-slate-500">Missing skills: <b className="text-ink">{r.missingSkills.join(', ')}</b></p>
      )}
    </div>
  );
}

export default function EligibilityProfilePage() {
  const { user } = useAuth();
  const student = useStudentData();
  const [saved, setSaved] = useState(() => eligibilityProfile.get(user.id));
  const [form, setForm] = useState(() => saved || EMPTY_PROFILE);
  const [errors, setErrors] = useState({});
  const [drives, setDrives] = useState(null);
  const [result, setResult] = useState(null);
  const [checking, setChecking] = useState(false);
  const [downloading, setDownloading] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  useEffect(() => {
    drivesApi.list().then(({ drives: d }) => setDrives(d)).catch(() => setDrives([]));
  }, []);

  // First visit: start from what the app already knows (quiz average, problems solved here).
  useEffect(() => {
    if (saved || student.loading) return;
    setForm((f) => ({
      ...f,
      aptitudeScore: f.aptitudeScore === '' && student.readinessScore !== null ? String(student.readinessScore) : f.aptitudeScore,
      problemsSolved: f.problemsSolved === '' && student.solved.length ? String(student.solved.length) : f.problemsSolved,
    }));
  }, [saved, student.loading, student.readinessScore, student.solved.length]);

  const activeDrives = useMemo(
    () => (drives || []).filter((d) => !d.applicationDeadline || new Date(d.applicationDeadline) >= new Date()),
    [drives],
  );
  const suggestions = useMemo(
    () => [...new Set(activeDrives.flatMap((d) => parseStack(d.requiredTechStacks)))],
    [activeDrives],
  );

  const check = async (profile) => {
    if (activeDrives.length === 0) { setResult(null); return; }
    setChecking(true);
    setError('');
    try {
      setResult(await eligibilityApi.checkDrives(toStudentProfile(user, profile), activeDrives.map(toCriteria)));
    } catch (e) {
      setResult(null);
      setError(e.status === 0 || e.status === 502 || e.status === 504
        ? 'Cannot reach the eligibility service. Is placement-services running on port 8082?'
        : e.message);
    } finally {
      setChecking(false);
    }
  };

  // Show results straight away for a returning student.
  useEffect(() => {
    if (saved && drives) check(saved);
  }, [drives]); // eslint-disable-line react-hooks/exhaustive-deps

  // Builds the Placement Readiness Report PDF from the saved details and starts the download.
  const downloadReport = async () => {
    setDownloading(true);
    setError('');
    try {
      const blob = await reportsApi.readinessPdf(toStudentProfile(user, saved), activeDrives.map(toCriteria));
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `readiness-report-${user.username}.pdf`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    } catch (e) {
      setError(e.status === 502 || e.status === 504
        ? 'Cannot reach the report service. Is placement-services running on port 8082?'
        : e.message);
    } finally {
      setDownloading(false);
    }
  };

  const set = (k) => (e) => { setForm((f) => ({ ...f, [k]: e.target.value })); setErrors((x) => ({ ...x, [k]: undefined })); };

  const onSubmit = (e) => {
    e.preventDefault();
    const errs = validateProfile(form);
    setErrors(errs);
    if (Object.keys(errs).length) return;
    eligibilityProfile.save(user.id, form);
    setSaved(form);
    setNotice('Details saved.');
    check(form);
  };

  if (student.loading || !drives) return <Loader label="Loading your details…" />;

  return (
    <div className="space-y-4">
      <PageHeader title="My Eligibility" subtitle="Enter your academic details to see which drives you can apply to." />

      <form onSubmit={onSubmit} className="card space-y-4 p-5" noValidate>
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
          <Field label="CGPA" hint="On a 10-point scale" error={errors.cgpa}>
            <input className="input mt-1" type="number" step="0.01" min="0" max="10" value={form.cgpa} onChange={set('cgpa')} placeholder="e.g. 8.2" />
          </Field>
          <Field label="Active backlogs" hint="Enter 0 if none" error={errors.backlogs}>
            <input className="input mt-1" type="number" step="1" min="0" value={form.backlogs} onChange={set('backlogs')} placeholder="e.g. 0" />
          </Field>
          <Field label="Aptitude score (%)" hint={saved ? 'From your latest aptitude test' : 'Pre-filled from your quiz average; edit if needed'} error={errors.aptitudeScore}>
            <input className="input mt-1" type="number" step="0.1" min="0" max="100" value={form.aptitudeScore} onChange={set('aptitudeScore')} placeholder="e.g. 72" />
          </Field>
          <Field label="Coding score (%)" hint="From your latest coding test" error={errors.codingScore}>
            <input className="input mt-1" type="number" step="0.1" min="0" max="100" value={form.codingScore} onChange={set('codingScore')} placeholder="e.g. 65" />
          </Field>
          <Field label="Problems solved" hint="Coding problems solved so far" error={errors.problemsSolved}>
            <input className="input mt-1" type="number" step="1" min="0" value={form.problemsSolved} onChange={set('problemsSolved')} placeholder="e.g. 40" />
          </Field>
        </div>

        <SkillsInput skills={form.skills} suggestions={suggestions} error={errors.skills}
          onChange={(skills) => { setForm((f) => ({ ...f, skills })); setErrors((x) => ({ ...x, skills: undefined })); }} />

        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-cream-200 pt-4">
          <p className="text-xs text-slate-400">
            {saved?.updatedAt ? `Last saved ${formatDate(saved.updatedAt)}. ` : ''}Saved in this browser.
          </p>
          <button type="submit" className="btn-primary inline-flex items-center gap-2" disabled={checking}>
            <Save className="h-4 w-4" />{checking ? 'Checking…' : 'Save and check eligibility'}
          </button>
        </div>
      </form>

      {notice && <Alert type="success" onClose={() => setNotice('')}>{notice}</Alert>}
      {error && <Alert type="error" onClose={() => setError('')}>{error}</Alert>}

      {checking ? (
        <Loader label="Checking eligibility…" />
      ) : result ? (
        <>
          <div className="card flex flex-wrap items-center justify-between gap-4 p-5">
            <div className="min-w-0 flex-1">
              <p className="font-semibold text-ink">{result.summary}</p>
              {result.skillGaps.length > 0 && (
                <p className="mt-1 text-sm text-slate-500">
                  Skills to learn next: {result.skillGaps.slice(0, 5).map((g) => `${g.skill} (${g.drivesRequiring})`).join(', ')}
                </p>
              )}
            </div>
            <button type="button" className="btn-secondary inline-flex shrink-0 items-center gap-2" onClick={downloadReport} disabled={downloading || !saved}>
              <FileDown className="h-4 w-4" />{downloading ? 'Preparing PDF…' : 'Download readiness report'}
            </button>
          </div>
          {[['Eligible', result.eligibleDrives], ['Almost there', result.nearMissDrives], ['Not yet eligible', result.otherDrives]]
            .filter(([, list]) => list.length)
            .map(([title, list]) => (
              <section key={title} className="space-y-3">
                <h2 className="text-sm font-semibold uppercase tracking-wider text-slate-500">{title} ({list.length})</h2>
                <div className="grid gap-4 lg:grid-cols-2">
                  {list.map((r) => <DriveResult key={r.driveId} r={r} />)}
                </div>
              </section>
            ))}
        </>
      ) : saved && activeDrives.length === 0 ? (
        <EmptyState title="No open drives">There are no drives accepting applications right now.</EmptyState>
      ) : null}
    </div>
  );
}
