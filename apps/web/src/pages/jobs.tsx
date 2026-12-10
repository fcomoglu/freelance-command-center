import { type components, type Platform, platforms, unwrap } from '@fcc/api-client';
import { formatBudget, formatRelativeTime } from '@fcc/i18n';
import { useInfiniteQuery, useQuery } from '@tanstack/react-query';
import { Link } from '@tanstack/react-router';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';

import { api } from '../api';
import {
  Alert,
  Button,
  cardClass,
  PageHeader,
  pageClass,
  secondaryLinkClass,
  Segmented,
  Tag,
} from '../components/ui';
import { describeError } from '../problem';

type Job = components['schemas']['Job'];

const PAGE_SIZE = 20;
const ALL = 'all' as const;
// Jobs arrive with the platforms' alert e-mails, which come in batches; polling more often would rarely find more.
const REFRESH_INTERVAL_MS = 60_000;

export function JobsPage() {
  const { t } = useTranslation();
  const [platform, setPlatform] = useState<Platform | undefined>();
  // Plain TanStack Query instead of the openapi-react-query helper: the helper sends `cursor=0` for the first page and
  // throws raw problem bodies, while `unwrap` throws ApiError for describeError.
  const feed = useInfiniteQuery({
    queryKey: ['jobs', { platform }],
    queryFn: ({ pageParam, signal }) =>
      unwrap(
        api.fetchClient.GET('/api/v1/jobs', {
          params: { query: { limit: PAGE_SIZE, platform, cursor: pageParam } },
          signal,
        }),
      ),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (page) => page.nextCursor,
    refetchInterval: REFRESH_INTERVAL_MS,
  });
  const jobs = feed.data?.pages.flatMap((page) => page.items) ?? [];
  const proposals = useQuery({
    queryKey: ['proposal-availability'],
    queryFn: ({ signal }) => unwrap(api.fetchClient.GET('/api/v1/proposal-drafts/availability', { signal })),
  });

  return (
    <section className={pageClass}>
      <PageHeader title={t('jobs.title')}>
        <Segmented
          label={t('jobs.platformFilter')}
          value={platform ?? ALL}
          options={[
            { value: ALL, label: t('jobs.allPlatforms') },
            ...platforms.map((code) => ({ value: code, label: t(`platforms.${code}`) })),
          ]}
          onChange={(value) => setPlatform(value === ALL ? undefined : value)}
        />
      </PageHeader>

      {feed.isError && <Alert tone="error">{describeError(feed.error, t).message}</Alert>}
      {feed.isSuccess && jobs.length === 0 && <Alert tone="info">{t('jobs.empty')}</Alert>}

      <ul className="flex flex-col gap-3">
        {jobs.map((job) => (
          <li key={job.id}>
            <JobCard job={job} now={feed.dataUpdatedAt} canPropose={proposals.data?.available === true} />
          </li>
        ))}
      </ul>

      {feed.hasNextPage && (
        <Button
          variant="secondary"
          loading={feed.isFetchingNextPage}
          onClick={() => void feed.fetchNextPage()}
          className="self-center"
        >
          {t('jobs.loadMore')}
        </Button>
      )}
    </section>
  );
}

/** `now` is the time of the last refresh, so relative times advance with every poll. */
function JobCard({ job, now, canPropose }: { job: Job; now: number; canPropose: boolean }) {
  const { t, i18n } = useTranslation();
  const language = i18n.resolvedLanguage ?? 'en';
  const platformName = t(`platforms.${job.platform}`);

  return (
    <article className={`${cardClass} flex flex-col gap-3 p-5 transition-colors hover:border-line-strong`}>
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted">
        <Tag>{platformName}</Tag>
        <time dateTime={job.postedAt}>
          {formatRelativeTime(new Date(job.postedAt), new Date(now), language)}
        </time>
        {job.bidCount != null && <span>{t('jobs.bids', { count: job.bidCount })}</span>}
      </div>
      <div className="flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
        <h2 className="font-sans text-lg leading-snug font-semibold">
          <a
            href={job.url}
            target="_blank"
            rel="noopener noreferrer"
            title={t('jobs.openOn', { platform: platformName })}
            className="hover:text-accent-ink"
          >
            {job.title}
          </a>
        </h2>
        {job.budget && (
          <p className="font-display text-base font-semibold whitespace-nowrap text-money">
            {formatBudget(job.budget, language, t)}
          </p>
        )}
      </div>
      {job.description && (
        <p className="line-clamp-3 text-sm leading-relaxed whitespace-pre-line text-soft">
          {job.description}
        </p>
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
      {canPropose && (
        <Link
          to="/jobs/$jobId/proposal"
          params={{ jobId: job.id }}
          className={`${secondaryLinkClass} self-start`}
        >
          {t('proposal.create')}
        </Link>
      )}
    </article>
  );
}
