import type { components } from '@fcc/api-client';
import { fireEvent, screen, waitFor, within } from '@testing-library/react-native';
import { router } from 'expo-router';
import { Linking } from 'react-native';

import { api } from '@/api';
import JobsScreen from '@/app/(app)/(tabs)/index';
import { ok, renderScreen } from '@/test-support';

type Job = components['schemas']['Job'];

jest.mock('@/api', () => ({ api: { fetchClient: { GET: jest.fn() } } }));
jest.mock('expo-router', () => ({ router: { push: jest.fn() } }));

const fetchClient = jest.mocked(api.fetchClient);

const job: Job = {
  id: 'j-1',
  platform: 'freelancer',
  title: 'Spring Boot REST API',
  description: 'Build a REST API for an inventory system.',
  postedAt: new Date(Date.now() - 2 * 3600_000).toISOString(),
  url: 'https://www.freelancer.com/projects/java/spring-boot-rest-api',
  skills: ['Java', 'Spring Boot'],
  bidCount: 12,
  budget: { type: 'hourly', minimum: { amount: '25', currency: 'USD' } },
};

beforeEach(() => {
  jest.spyOn(Linking, 'openURL').mockResolvedValue(undefined);
  fetchClient.GET.mockResolvedValue(ok({ items: [job], nextCursor: null }));
});

afterEach(() => {
  jest.restoreAllMocks();
  jest.clearAllMocks();
});

describe('JobsScreen', () => {
  it('shows a job with its platform, age, bids, budget and skills', async () => {
    await renderScreen(<JobsScreen />);

    expect(await screen.findByText('Spring Boot REST API')).toBeOnTheScreen();
    const card = screen.getByRole('link');
    expect(within(card).getByText('Freelancer.com')).toBeOnTheScreen();
    expect(screen.getByText('2 hours ago · 12 bids')).toBeOnTheScreen();
    expect(screen.getByText('$25/hr')).toBeOnTheScreen();
    expect(screen.getByText('Java · Spring Boot')).toBeOnTheScreen();
  });

  it('opens a tapped job on its platform', async () => {
    await renderScreen(<JobsScreen />);

    await fireEvent.press(await screen.findByText('Spring Boot REST API'));

    expect(Linking.openURL).toHaveBeenCalledWith(job.url);
  });

  it('filters the feed by platform', async () => {
    await renderScreen(<JobsScreen />);
    await screen.findByText('Spring Boot REST API');

    await fireEvent.press(screen.getByRole('button', { name: 'Upwork' }));

    await waitFor(() =>
      expect(fetchClient.GET).toHaveBeenLastCalledWith(
        '/api/v1/jobs',
        expect.objectContaining({ params: { query: { limit: 20, platform: 'upwork', cursor: undefined } } }),
      ),
    );
  });

  it('opens the proposal screen of a job when proposal drafts are set up', async () => {
    fetchClient.GET.mockImplementation((async (path: string) =>
      path === '/api/v1/proposal-drafts/availability'
        ? ok({ available: true })
        : ok({ items: [job], nextCursor: null })) as never);
    await renderScreen(<JobsScreen />);

    await fireEvent.press(await screen.findByRole('button', { name: 'Create proposal' }));

    expect(router.push).toHaveBeenCalledWith({
      pathname: '/jobs/[jobId]/proposal',
      params: { jobId: 'j-1' },
    });
    expect(Linking.openURL).not.toHaveBeenCalled();
  });

  it('offers no proposals when the server has no language model', async () => {
    await renderScreen(<JobsScreen />);
    await screen.findByText('Spring Boot REST API');

    expect(screen.queryByRole('button', { name: 'Create proposal' })).toBeNull();
  });
});
