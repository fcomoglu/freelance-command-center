import { type components } from '@fcc/api-client';
import { cleanup, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import type { ReactNode } from 'react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { ok, renderScreen } from '../test-support';
import { JobsPage } from './jobs';

type Job = components['schemas']['Job'];

const api = vi.hoisted(() => ({ GET: vi.fn() }));
vi.mock('../api', () => ({ api: { fetchClient: api } }));
vi.mock('@tanstack/react-router', () => ({
  Link: ({
    to,
    params,
    children,
    ...rest
  }: {
    to: string;
    params: { jobId: string };
    children: ReactNode;
  }) => (
    <a href={to.replace('$jobId', params.jobId)} {...rest}>
      {children}
    </a>
  ),
}));

const fixedPrice: Job = {
  id: 'j-1',
  platform: 'freelancer',
  title: 'Spring Boot REST API',
  description: 'Build a REST API for an inventory system.',
  postedAt: new Date(Date.now() - 2 * 3600_000).toISOString(),
  url: 'https://www.freelancer.com/projects/java/spring-boot-rest-api',
  skills: ['Java', 'Spring Boot'],
  bidCount: 12,
  budget: {
    type: 'fixed',
    minimum: { amount: '250', currency: 'USD' },
    maximum: { amount: '750', currency: 'USD' },
  },
};
const hourly: Job = {
  id: 'j-2',
  platform: 'upwork',
  title: 'Symfony developer',
  description: '',
  postedAt: new Date(Date.now() - 10 * 60_000).toISOString(),
  url: 'https://www.upwork.com/jobs/~021',
  skills: [],
  budget: { type: 'hourly', minimum: { amount: '25', currency: 'USD' } },
};

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

/** Answers the feed with `jobs` and the proposal availability with `proposals`. */
function serve(jobs: Job[], proposals: boolean) {
  api.GET.mockImplementation(async (path: string) =>
    path === '/api/v1/proposal-drafts/availability'
      ? ok({ available: proposals })
      : ok({ items: jobs, nextCursor: null }),
  );
}

describe('JobsPage', () => {
  it('links every job to its proposal page when proposal drafts are set up', async () => {
    serve([fixedPrice], true);
    await renderScreen(<JobsPage />);

    const link = await screen.findByRole('link', { name: 'Create proposal' });
    expect(link.getAttribute('href')).toBe('/jobs/j-1/proposal');
  });

  it('offers no proposals when the server has no language model', async () => {
    serve([fixedPrice], false);
    await renderScreen(<JobsPage />);

    await screen.findByRole('article');
    expect(screen.queryByRole('link', { name: 'Create proposal' })).toBeNull();
  });

  it('shows each job with its platform, budget, bids and skills', async () => {
    api.GET.mockResolvedValue(ok({ items: [fixedPrice, hourly], nextCursor: null }));
    await renderScreen(<JobsPage />);

    const [first, second] = await screen.findAllByRole('article');
    expect(within(first).getByRole('link', { name: 'Spring Boot REST API' }).getAttribute('href')).toBe(
      fixedPrice.url,
    );
    expect(within(first).getByText('$250 – $750')).toBeTruthy();
    expect(within(first).getByText('12 bids')).toBeTruthy();
    expect(within(first).getByText('2 hours ago')).toBeTruthy();
    expect(within(first).getByText('Spring Boot')).toBeTruthy();
    expect(within(second).getByText('Upwork')).toBeTruthy();
    expect(within(second).getByText('$25/hr')).toBeTruthy();
  });

  it('filters the feed by platform', async () => {
    api.GET.mockResolvedValue(ok({ items: [fixedPrice], nextCursor: null }));
    await renderScreen(<JobsPage />);
    await screen.findByText('Spring Boot REST API');

    await userEvent.click(
      within(screen.getByRole('group', { name: 'Platform' })).getByRole('button', { name: 'Upwork' }),
    );

    await vi.waitFor(() =>
      expect(api.GET).toHaveBeenLastCalledWith(
        '/api/v1/jobs',
        expect.objectContaining({
          params: { query: { limit: 20, platform: 'upwork', cursor: undefined } },
        }),
      ),
    );
  });

  it('explains an empty feed', async () => {
    api.GET.mockResolvedValue(ok({ items: [], nextCursor: null }));
    await renderScreen(<JobsPage />);

    expect(
      await screen.findByText('No jobs yet. New jobs from your platforms appear here within a few minutes.'),
    ).toBeTruthy();
  });
});
