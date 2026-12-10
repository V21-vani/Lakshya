import { useEffect, useMemo, useState } from 'react';
import { CheckCircle2, ChevronLeft, ChevronRight, Lightbulb } from 'lucide-react';
import { hrApi } from '../api/endpoints';
import { useAuth } from '../context/AuthContext';
import { hrProgress } from '../data/progress';
import { Alert, Badge, EmptyState, Loader, PageHeader } from '../components/ui';

// Fixed category set the backend seeds/filters on (Global Constraints) — used for
// filtering logic. Labels are just a friendlier display form of the same strings.
const CATEGORIES = [
  { value: 'INTRODUCTION', label: 'Introduction' },
  { value: 'STRENGTHS_WEAKNESSES', label: 'Strengths & Weaknesses' },
  { value: 'BEHAVIORAL', label: 'Behavioral' },
  { value: 'SITUATIONAL', label: 'Situational' },
  { value: 'COMPANY_FIT', label: 'Company Fit' },
  { value: 'CAREER_GOALS', label: 'Career Goals' },
  { value: 'HR_POLICY', label: 'HR Policy' },
  { value: 'SALARY_EXPECTATIONS', label: 'Salary Expectations' },
  { value: 'CLOSING', label: 'Closing' },
];

export default function HRPrepPage() {
  const { user } = useAuth();
  const [questions, setQuestions] = useState(null);
  const [error, setError] = useState('');
  const [category, setCategory] = useState('ALL');
  const [current, setCurrent] = useState(0);
  const [revealed, setRevealed] = useState(false);
  const [practicedIds, setPracticedIds] = useState(() => hrProgress.get(user.id));

  useEffect(() => {
    hrApi.list().then(setQuestions).catch((e) => { setError(e.message); setQuestions([]); });
  }, []);

  const filtered = useMemo(
    () => (questions || []).filter((q) => category === 'ALL' || q.category === category),
    [questions, category],
  );

  if (!questions) return <Loader label="Loading HR questions…" />;

  const selectCategory = (value) => {
    setCategory(value);
    setCurrent(0);
    setRevealed(false);
  };

  const goTo = (index) => {
    setCurrent(index);
    setRevealed(false);
  };

  const q = filtered[current];
  const practicedInView = filtered.filter((item) => practicedIds.has(item.id)).length;

  const markPracticed = () => {
    hrProgress.markPracticed(user.id, q.id);
    setPracticedIds(hrProgress.get(user.id));
  };

  return (
    <div>
      <PageHeader
        title="HR Interview Prep"
        subtitle={`${practicedInView} of ${filtered.length} practiced${category !== 'ALL' ? ' in this category' : ''}`}
      />
      {error && <div className="mb-4"><Alert type="error">{error}</Alert></div>}

      <div className="mb-4 flex flex-wrap gap-2">
        <button
          onClick={() => selectCategory('ALL')}
          className={`rounded-full px-3.5 py-1.5 text-sm font-semibold transition ${
            category === 'ALL' ? 'bg-ink text-white' : 'bg-cream-100 text-slate-600 hover:bg-cream-200'}`}
        >
          All
        </button>
        {CATEGORIES.map((c) => (
          <button
            key={c.value}
            onClick={() => selectCategory(c.value)}
            className={`rounded-full px-3.5 py-1.5 text-sm font-semibold transition ${
              category === c.value ? 'bg-ink text-white' : 'bg-cream-100 text-slate-600 hover:bg-cream-200'}`}
          >
            {c.label}
          </button>
        ))}
      </div>

      {filtered.length === 0 ? (
        <EmptyState title="No questions in this category">Try a different category.</EmptyState>
      ) : (
        <div className="mx-auto max-w-3xl space-y-4">
          <div className="card p-6">
            <div className="flex items-center justify-between">
              <p className="text-xs font-medium uppercase text-slate-500">Question {current + 1} of {filtered.length}</p>
              <div className="flex items-center gap-2">
                <Badge color="gray">{CATEGORIES.find((c) => c.value === q.category)?.label || q.category}</Badge>
                {practicedIds.has(q.id) && (
                  <Badge color="green"><CheckCircle2 className="h-3 w-3" /> Practiced</Badge>
                )}
              </div>
            </div>
            <h2 className="mt-3 text-lg font-medium text-ink">{q.question}</h2>

            {!revealed ? (
              <button className="btn-secondary mt-5" onClick={() => setRevealed(true)}>
                <Lightbulb className="mr-1.5 inline h-4 w-4" /> Show guidance
              </button>
            ) : (
              <div className="mt-5 space-y-3">
                {q.guidance && (
                  <div className="rounded-xl bg-cream-100 p-4">
                    <p className="text-xs font-semibold uppercase text-slate-500">Why they ask this</p>
                    <p className="mt-1 text-sm text-slate-700">{q.guidance}</p>
                  </div>
                )}
                {q.answerPointers && (
                  <div className="rounded-xl bg-brand-50 p-4">
                    <p className="text-xs font-semibold uppercase text-slate-500">Answer pointers</p>
                    <p className="mt-1 whitespace-pre-line text-sm text-slate-700">{q.answerPointers}</p>
                  </div>
                )}
              </div>
            )}

            <div className="mt-5">
              <button
                className="btn-primary"
                onClick={markPracticed}
                disabled={practicedIds.has(q.id)}
              >
                <CheckCircle2 className="mr-1.5 inline h-4 w-4" />
                {practicedIds.has(q.id) ? 'Marked practiced' : 'Mark practiced'}
              </button>
            </div>
          </div>

          <div className="flex items-center justify-between gap-3">
            <button className="btn-secondary" onClick={() => goTo(current - 1)} disabled={current === 0}>
              <ChevronLeft className="mr-1 inline h-4 w-4" /> Previous
            </button>
            <button className="btn-secondary" onClick={() => goTo(current + 1)} disabled={current === filtered.length - 1}>
              Next <ChevronRight className="ml-1 inline h-4 w-4" />
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
