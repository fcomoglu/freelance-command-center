import { type components, type Platform, platforms, unwrap } from '@fcc/api-client';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { type FormEvent, useId, useState } from 'react';
import { useTranslation } from 'react-i18next';

import { api } from '../api';
import { Alert, Button, pageClass, TextField } from '../components/ui';
import { describeError } from '../problem';

type JobFilter = components['schemas']['JobFilter'];

const MAX_KEYWORDS = 20;
const MAX_KEYWORD_LENGTH = 50;
const filterKey = ['job-filter'];

export function JobAlertsPage() {
  const { t } = useTranslation();
  const filter = useQuery({
    queryKey: filterKey,
    queryFn: ({ signal }) => unwrap(api.fetchClient.GET('/api/v1/job-filter', { signal })),
  });

  return (
    <section className={pageClass}>
      <h1 className="text-3xl font-semibold tracking-tight">{t('jobAlerts.title')}</h1>
      {/* A form reads best at a narrower width than the lists of the other screens. */}
      <div className="flex max-w-2xl flex-col gap-6">
        <p className="text-sm text-muted">{t('jobAlerts.intro')}</p>
        <Alert tone="info">{t('jobAlerts.mobileHint')}</Alert>
        {filter.isError && <Alert tone="error">{describeError(filter.error, t).message}</Alert>}
        {filter.data && <JobFilterForm initial={filter.data} />}
      </div>
    </section>
  );
}

/** Edits a copy of the saved filter; mounted once the filter has loaded. */
function JobFilterForm({ initial }: { initial: JobFilter }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [keywords, setKeywords] = useState(initial.keywords);
  const [selected, setSelected] = useState<Platform[]>(initial.platforms);
  const [draft, setDraft] = useState('');
  const hintId = useId();

  const save = useMutation({
    mutationFn: () =>
      unwrap(api.fetchClient.PUT('/api/v1/job-filter', { body: { keywords, platforms: selected } })),
    onSuccess: (saved) => {
      queryClient.setQueryData(filterKey, saved);
      setKeywords(saved.keywords);
    },
  });
  const error = save.isError ? describeError(save.error, t) : undefined;

  const term = draft.trim().replace(/\s+/g, ' ').toLowerCase();
  const canAdd = term.length > 0 && !keywords.includes(term) && keywords.length < MAX_KEYWORDS;

  function addKeyword(event: FormEvent) {
    event.preventDefault();
    if (!canAdd) return;
    setKeywords([...keywords, term]);
    setDraft('');
    save.reset();
  }

  function togglePlatform(code: Platform) {
    setSelected(selected.includes(code) ? selected.filter((p) => p !== code) : [...selected, code]);
    save.reset();
  }

  return (
    <div className="flex flex-col gap-6 rounded-2xl border border-line bg-surface p-5">
      <form onSubmit={addKeyword} className="flex flex-col gap-3">
        {/* The hint sits under the row, so the button lines up with the field however the hint wraps. */}
        <div className="flex items-end gap-2">
          <div className="min-w-0 flex-1">
            <TextField
              label={t('jobAlerts.keywords')}
              aria-describedby={hintId}
              placeholder={t('jobAlerts.keywordPlaceholder')}
              value={draft}
              maxLength={MAX_KEYWORD_LENGTH}
              onChange={(event) => setDraft(event.target.value)}
            />
          </div>
          <Button type="submit" variant="secondary" disabled={!canAdd}>
            {t('jobAlerts.add')}
          </Button>
        </div>
        <p id={hintId} className="-mt-1 text-sm text-muted">
          {t('jobAlerts.keywordsHint', { used: keywords.length, max: MAX_KEYWORDS })}
        </p>
        {keywords.length === 0 ? (
          <p className="text-sm text-amber-700 dark:text-amber-400">{t('jobAlerts.noKeywords')}</p>
        ) : (
          <ul className="flex flex-wrap gap-2">
            {keywords.map((keyword) => (
              <li
                key={keyword}
                className="flex items-center gap-1 rounded-full bg-accent-soft py-1 pr-1 pl-3 text-sm text-accent-ink font-medium"
              >
                {keyword}
                <button
                  type="button"
                  aria-label={t('jobAlerts.remove', { keyword })}
                  onClick={() => {
                    setKeywords(keywords.filter((k) => k !== keyword));
                    save.reset();
                  }}
                  className="rounded-full px-1.5 transition-colors hover:bg-accent hover:text-on-accent focus-visible:outline-2 focus-visible:outline-accent"
                >
                  ×
                </button>
              </li>
            ))}
          </ul>
        )}
      </form>

      <fieldset className="flex flex-col gap-2">
        <legend className="mb-2 text-sm font-medium">{t('jobAlerts.platforms')}</legend>
        {platforms.map((code) => (
          <label key={code} className="flex items-center gap-2 text-sm">
            <input
              type="checkbox"
              checked={selected.includes(code)}
              onChange={() => togglePlatform(code)}
              className="size-4 accent-accent"
            />
            {t(`platforms.${code}`)}
          </label>
        ))}
      </fieldset>

      {error && <Alert tone="error">{error.message}</Alert>}
      {save.isSuccess && <Alert tone="success">{t('jobAlerts.saved')}</Alert>}
      <Button loading={save.isPending} onClick={() => save.mutate()} className="self-start">
        {t('jobAlerts.save')}
      </Button>
    </div>
  );
}
