import { useEffect, useState } from 'react';
import { Building2, CalendarClock, ExternalLink, MapPin, Search } from 'lucide-react';
import { jobsApi } from '../api/endpoints';
import { Alert, Badge, EmptyState, Loader, PageHeader, formatDate } from '../components/ui';

const DATE_OPTIONS = [
  ['', 'Any time'],
  ['today', 'Today'],
  ['3days', 'Last 3 days'],
  ['week', 'Last week'],
  ['month', 'Last month'],
];

const SOURCE_LABEL = {
  LIVE: { color: 'green', text: 'Live results' },
  CACHE: { color: 'blue', text: 'Recent search (cached)' },
  STALE_CACHE: { color: 'amber', text: 'Older saved results' },
};

const DEFAULT_FORM = { query: 'software developer', location: '', datePosted: '', remoteOnly: false };

export default function JobsPage() {
  const [form, setForm] = useState(DEFAULT_FORM);
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const search = async (params) => {
    if (!params.query.trim()) {
      setError('Enter a job title or skill to search for.');
      return;
    }
    setLoading(true);
    setError('');
    try {
      setResult(await jobsApi.search({ ...params, query: params.query.trim(), location: params.location.trim() }));
    } catch (e) {
      setResult(null);
      setError(e.status === 0 || e.status === 502 || e.status === 504
        ? 'Cannot reach the job listings service. Is placement-services running on port 8082?'
        : e.message);
    } finally {
      setLoading(false);
    }
  };

  // One search on first load; the service caches results, so revisiting the page doesn't use up the API quota.
  useEffect(() => { search(DEFAULT_FORM); }, []);

  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value }));
  const onSubmit = (e) => { e.preventDefault(); search(form); };
  const source = result && SOURCE_LABEL[result.source];

  return (
    <div className="space-y-4">
      <PageHeader title="Job Listings" subtitle="Real openings from job boards, updated daily." />

      <form onSubmit={onSubmit} className="card grid gap-3 p-4 md:grid-cols-[2fr_1.5fr_1fr_auto] md:items-end">
        <label className="text-xs font-medium text-slate-500">
          Role or skill
          <input className="input mt-1" value={form.query} onChange={set('query')} placeholder="e.g. java developer" />
        </label>
        <label className="text-xs font-medium text-slate-500">
          Location
          <input className="input mt-1" value={form.location} onChange={set('location')} placeholder="e.g. Bengaluru (optional)" />
        </label>
        <label className="text-xs font-medium text-slate-500">
          Posted
          <select className="input mt-1" value={form.datePosted} onChange={set('datePosted')}>
            {DATE_OPTIONS.map(([v, label]) => <option key={v} value={v}>{label}</option>)}
          </select>
        </label>
        <button type="submit" className="btn-primary inline-flex items-center justify-center gap-2 py-3" disabled={loading}>
          <Search className="h-4 w-4" />{loading ? 'Searching…' : 'Search'}
        </button>
        <label className="flex items-center gap-2 text-sm text-slate-600 md:col-span-4">
          <input type="checkbox" checked={form.remoteOnly} onChange={set('remoteOnly')} className="h-4 w-4 accent-ink" />
          Remote only
        </label>
      </form>

      {error && <Alert type="error" onClose={() => setError('')}>{error}</Alert>}
      {result?.note && <Alert type={result.source === 'UNAVAILABLE' ? 'warning' : 'info'}>{result.note}</Alert>}

      {loading ? (
        <Loader label="Searching job boards…" />
      ) : result && (
        <>
          {source && (
            <div className="flex items-center gap-2 text-sm text-slate-500">
              <Badge color={source.color}>{source.text}</Badge>
              <span>{result.count} {result.count === 1 ? 'opening' : 'openings'}</span>
            </div>
          )}
          {result.jobs.length === 0 ? (
            <EmptyState title="No openings found">Try a broader role, another location or a longer time range.</EmptyState>
          ) : (
            <div className="grid gap-4 lg:grid-cols-2">
              {result.jobs.map((job, i) => (
                <div key={job.applyLink || i} className="card flex flex-col p-5">
                  <div className="flex items-start gap-3">
                    <span className="rounded-xl bg-sunny/50 p-2.5 text-ink"><Building2 className="h-5 w-5" /></span>
                    <div className="min-w-0 flex-1">
                      <h2 className="font-semibold text-ink">{job.title}</h2>
                      <p className="text-sm text-slate-600">{job.company}</p>
                    </div>
                  </div>
                  {job.snippet && <p className="mt-3 flex-1 text-sm text-slate-500">{job.snippet}</p>}
                  <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-cream-200 pt-4">
                    <div className="flex flex-wrap gap-x-5 gap-y-1 text-xs text-slate-500">
                      {job.location && <span className="inline-flex items-center gap-1"><MapPin className="h-3.5 w-3.5" />{job.location}</span>}
                      {job.postedAt && <span className="inline-flex items-center gap-1"><CalendarClock className="h-3.5 w-3.5" />Posted {formatDate(job.postedAt)}</span>}
                    </div>
                    {job.applyLink && (
                      <a href={job.applyLink} target="_blank" rel="noopener noreferrer" className="btn-primary inline-flex shrink-0 items-center gap-1.5 py-1.5">
                        Apply <ExternalLink className="h-3.5 w-3.5" />
                      </a>
                    )}
                  </div>
                </div>
              ))}
            </div>
          )}
        </>
      )}
    </div>
  );
}
