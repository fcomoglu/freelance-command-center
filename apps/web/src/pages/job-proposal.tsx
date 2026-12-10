import { ApiError, type components, unwrap } from '@fcc/api-client';
import { errorKey, formatBudget } from '@fcc/i18n';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from '@tanstack/react-router';
import { type FormEvent, useState } from 'react';
import { useTranslation } from 'react-i18next';

import { api } from '../api';
import {
  Alert,
  Button,
  cardClass,
  linkClass,
  pageClass,
  primaryLinkClass,
  Tag,
  TextArea,
  TextField,
} from '../components/ui';
import { describeError } from '../problem';

type Job = components['schemas']['Job'];
type Draft = components['schemas']['ProposalDraft'];

// Writing a draft takes up to a few minutes; a short poll shows the result soon after it is stored.
const PENDING_POLL_MS = 2_000;

const draftKey = (jobId: string) => ['proposal-draft', jobId];

/** Reads a job's draft; a job without one reads as `null` rather than as an error. */
async function fetchDraft(jobId: string, signal: AbortSignal): Promise<Draft | null> {
  try {
    return await unwrap(
      api.fetchClient.GET('/api/v1/jobs/{jobId}/proposal-draft', { params: { path: { jobId } }, signal }),
    );
  } catch (error) {
    if (error instanceof ApiError && error.problem.code === 'proposal.draft_not_found') return null;
    throw error;
  }
}

/** Writes a proposal draft for one job with Claude; the user copies it and sends it on the platform. */
export function JobProposalPage({ jobId }: { jobId: string }) {
  const { t } = useTranslation();
  const job = useQuery({
    queryKey: ['job', jobId],
    queryFn: ({ signal }) =>
      unwrap(api.fetchClient.GET('/api/v1/jobs/{jobId}', { params: { path: { jobId } }, signal })),
  });
  const aiKey = useQuery({
    queryKey: ['ai-key'],
    queryFn: ({ signal }) => unwrap(api.fetchClient.GET('/api/v1/ai-key', { signal })),
  });
  const draft = useQuery({
    queryKey: draftKey(jobId),
    queryFn: ({ signal }) => fetchDraft(jobId, signal),
    refetchInterval: (query) => (query.state.data?.status === 'pending' ? PENDING_POLL_MS : false),
  });
  const profile = useQuery({
    queryKey: ['profile'],
    queryFn: ({ signal }) => unwrap(api.fetchClient.GET('/api/v1/profile', { signal })),
  });

  return (
    <section className={pageClass}>
      <Link to="/" className={`${linkClass} self-start text-sm`}>
        ← {t('proposal.back')}
      </Link>
      <h1 className="text-3xl font-semibold tracking-tight">{t('proposal.title')}</h1>
      {job.isError && <Alert tone="error">{describeError(job.error, t).message}</Alert>}
      {job.data && (
        <div className="flex max-w-3xl flex-col gap-6">
          <JobSummary job={job.data} />
          {draft.isSuccess && aiKey.isSuccess && (
            <>
              {aiKey.data.saved ? (
                <>
                  {profile.data?.text === '' && (
                    <Alert tone="info">
                      {t('proposal.noProfile')}{' '}
                      <Link to="/profile" className={linkClass}>
                        {t('proposal.profileLink')}
                      </Link>
                    </Alert>
                  )}
                  <DraftRequest jobId={jobId} draft={draft.data} />
                </>
              ) : (
                <Alert tone="info">
                  {t('proposal.noKey')}{' '}
                  <Link to="/profile" className={linkClass}>
                    {t('proposal.profileLink')}
                  </Link>
                </Alert>
              )}
              {draft.data && draft.data.text !== '' && (
                // Remounts on every stored change, so the editor starts from the newest text.
                <DraftEditor key={draft.data.updatedAt} jobId={jobId} draft={draft.data} />
              )}
            </>
          )}
          {draft.isError && <Alert tone="error">{describeError(draft.error, t).message}</Alert>}
          <SendOnPlatform job={job.data} />
        </div>
      )}
    </section>
  );
}

function JobSummary({ job }: { job: Job }) {
  const { t, i18n } = useTranslation();
  return (
    <article className={`${cardClass} flex flex-col gap-3 p-5`}>
      <div className="flex flex-wrap items-center gap-2">
        <Tag>{t(`platforms.${job.platform}`)}</Tag>
        {job.budget && (
          <span className="font-display font-semibold text-money">
            {formatBudget(job.budget, i18n.resolvedLanguage ?? 'en', t)}
          </span>
        )}
      </div>
      <h2 className="font-sans text-lg leading-snug font-semibold">{job.title}</h2>
      {job.description && (
        <p className="text-sm leading-relaxed whitespace-pre-line text-soft">{job.description}</p>
      )}
      {job.skills.length > 0 && (
        <ul className="flex flex-wrap gap-1.5">
          {job.skills.map((skill) => (
            <li key={skill}>
              <Tag>{skill}</Tag>
            </li>
          ))}
        </ul>
      )}
    </article>
  );
}

/** The inputs of a draft and the button that writes it, with the state of the current revision. */
function DraftRequest({ jobId, draft }: { jobId: string; draft: Draft | null }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [fullDescription, setFullDescription] = useState(draft?.fullDescription ?? '');
  const [note, setNote] = useState(draft?.note ?? '');

  const request = useMutation({
    mutationFn: () =>
      unwrap(
        api.fetchClient.POST('/api/v1/jobs/{jobId}/proposal-draft', {
          params: { path: { jobId } },
          body: { fullDescription, note },
        }),
      ),
    onSuccess: (pending) => queryClient.setQueryData(draftKey(jobId), pending),
  });
  const pending = draft?.status === 'pending';

  function submit(event: FormEvent) {
    event.preventDefault();
    request.mutate();
  }

  return (
    <form onSubmit={submit} className={`${cardClass} flex flex-col gap-4 p-5`}>
      <details open={fullDescription !== ''} className="flex flex-col gap-3">
        <summary className="text-sm font-medium text-accent-ink">{t('proposal.pasteToggle')}</summary>
        <div className="mt-3">
          <TextArea
            label={t('proposal.fullDescription')}
            hint={t('proposal.fullDescriptionHint')}
            value={fullDescription}
            maxLength={20_000}
            rows={8}
            onChange={(event) => setFullDescription(event.target.value)}
          />
        </div>
      </details>
      <TextField
        label={t('proposal.note')}
        placeholder={t('proposal.notePlaceholder')}
        value={note}
        maxLength={1_000}
        onChange={(event) => setNote(event.target.value)}
      />
      {request.isError && <Alert tone="error">{describeError(request.error, t).message}</Alert>}
      {pending && <Alert tone="info">{t('proposal.writing')}</Alert>}
      {draft?.status === 'failed' && draft.failure && (
        <Alert tone="error">{t('proposal.failed', { reason: t(errorKey(draft.failure)) })}</Alert>
      )}
      <Button type="submit" loading={request.isPending || pending} className="self-start">
        {t(draft ? 'proposal.writeAgain' : 'proposal.write')}
      </Button>
    </form>
  );
}

/** The written draft: editable, with the suggested bid and a copy button. */
function DraftEditor({ jobId, draft }: { jobId: string; draft: Draft }) {
  const { t, i18n } = useTranslation();
  const queryClient = useQueryClient();
  const [text, setText] = useState(draft.text);
  const [copied, setCopied] = useState(false);

  const save = useMutation({
    mutationFn: () =>
      unwrap(
        api.fetchClient.PUT('/api/v1/jobs/{jobId}/proposal-draft/text', {
          params: { path: { jobId } },
          body: { text },
        }),
      ),
    onSuccess: (saved) => queryClient.setQueryData(draftKey(jobId), saved),
  });

  async function copy() {
    await navigator.clipboard.writeText(text);
    setCopied(true);
  }

  return (
    <div className={`${cardClass} flex flex-col gap-4 p-5`}>
      {draft.suggestedBid && (
        <p className="text-sm">
          <span className="text-muted">{t('proposal.suggestedBid')}: </span>
          <span className="font-display font-semibold text-money">
            {formatBudget(
              { type: draft.suggestedBid.type, minimum: draft.suggestedBid.amount },
              i18n.resolvedLanguage ?? 'en',
              t,
            )}
          </span>
        </p>
      )}
      <TextArea
        label={t('proposal.draft')}
        value={text}
        maxLength={10_000}
        rows={12}
        readOnly={draft.status === 'pending'}
        onChange={(event) => {
          setText(event.target.value);
          setCopied(false);
          save.reset();
        }}
      />
      {save.isError && <Alert tone="error">{describeError(save.error, t).message}</Alert>}
      {save.isSuccess && <Alert tone="success">{t('proposal.saved')}</Alert>}
      {copied && <Alert tone="success">{t('proposal.copied')}</Alert>}
      <div className="flex flex-wrap gap-2">
        <Button type="button" onClick={() => void copy()}>
          {t('proposal.copy')}
        </Button>
        {text !== draft.text && (
          <Button type="button" variant="secondary" loading={save.isPending} onClick={() => save.mutate()}>
            {t('proposal.save')}
          </Button>
        )}
      </div>
    </div>
  );
}

function SendOnPlatform({ job }: { job: Job }) {
  const { t } = useTranslation();
  const platform = t(`platforms.${job.platform}`);
  return (
    <div className="flex flex-wrap items-center gap-3">
      <a href={job.url} target="_blank" rel="noopener noreferrer" className={primaryLinkClass}>
        {t('jobs.openOn', { platform })}
      </a>
      <p className="text-sm text-muted">{t('proposal.sendHint', { platform })}</p>
    </div>
  );
}
