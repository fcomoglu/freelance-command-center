import type { components } from '@fcc/api-client';
import { fireEvent, screen } from '@testing-library/react-native';
import * as Clipboard from 'expo-clipboard';
import { router } from 'expo-router';
import * as WebBrowser from 'expo-web-browser';

import { api } from '@/api';
import JobProposalScreen from '@/app/(app)/jobs/[jobId]/proposal';
import { ok, renderScreen } from '@/test-support';

type Draft = components['schemas']['ProposalDraft'];

jest.mock('@/api', () => ({ api: { fetchClient: { GET: jest.fn(), POST: jest.fn(), PUT: jest.fn() } } }));
jest.mock('expo-router', () => ({
  router: { navigate: jest.fn() },
  useLocalSearchParams: () => ({ jobId: 'j-1' }),
}));
jest.mock('expo-clipboard', () => ({ setStringAsync: jest.fn().mockResolvedValue(true) }));
jest.mock('expo-web-browser', () => ({ openBrowserAsync: jest.fn().mockResolvedValue({}) }));

const fetchClient = jest.mocked(api.fetchClient);

const job = {
  id: 'j-1',
  platform: 'upwork',
  title: 'Spring Boot REST API',
  description: 'Build a REST API ...',
  postedAt: '2026-12-11T10:00:00Z',
  url: 'https://www.upwork.com/jobs/~021',
  skills: ['Java'],
  budget: { type: 'fixed', minimum: { amount: '500', currency: 'USD' } },
};
const ready: Draft = {
  status: 'ready',
  text: 'You need a REST API.',
  suggestedBid: { type: 'fixed', amount: { amount: '600.00', currency: 'USD' } },
  language: 'en',
  fullDescription: '',
  note: '',
  updatedAt: '2026-12-11T10:01:00Z',
};

let draft: Draft | null;
let keySaved: boolean;
let profileText: string;

beforeEach(() => {
  draft = null;
  keySaved = true;
  profileText = 'Senior Java developer.';
  fetchClient.GET.mockImplementation((async (path: string) => {
    switch (path) {
      case '/api/v1/jobs/{jobId}':
        return ok(job);
      case '/api/v1/ai-key':
        return ok(keySaved ? { saved: true, hint: 'WXYZ' } : { saved: false });
      case '/api/v1/profile':
        return ok({ text: profileText });
      default:
        if (draft) return ok(draft);
        return {
          error: { status: 404, code: 'proposal.draft_not_found' },
          response: new Response(null, { status: 404 }),
        };
    }
  }) as never);
});

afterEach(() => jest.clearAllMocks());

describe('JobProposalScreen', () => {
  it('requests a draft with the pasted listing and the note', async () => {
    fetchClient.POST.mockImplementation((async (_path: string, { body }: { body: object }) =>
      ok({ ...ready, ...body, status: 'pending', text: '' })) as never);
    await renderScreen(<JobProposalScreen />);

    expect(await screen.findByText('Spring Boot REST API')).toBeOnTheScreen();
    await fireEvent.changeText(
      await screen.findByLabelText('Full listing text (optional)'),
      'The whole listing.',
    );
    await fireEvent.changeText(screen.getByLabelText('Note (optional)'), 'Keep it short');
    await fireEvent.press(screen.getByRole('button', { name: 'Write draft' }));

    expect(fetchClient.POST).toHaveBeenCalledWith('/api/v1/jobs/{jobId}/proposal-draft', {
      params: { path: { jobId: 'j-1' } },
      body: { fullDescription: 'The whole listing.', note: 'Keep it short' },
    });
    expect(await screen.findByText(/Claude is writing the draft/)).toBeOnTheScreen();
  });

  it('copies the draft, saves an edit and opens the job on its platform', async () => {
    draft = ready;
    fetchClient.PUT.mockImplementation((async (_path: string, { body }: { body: { text: string } }) =>
      ok({ ...ready, text: body.text, updatedAt: '2026-12-11T10:02:00Z' })) as never);
    await renderScreen(<JobProposalScreen />);

    expect(await screen.findByText('$600')).toBeOnTheScreen();
    await fireEvent.changeText(screen.getByLabelText('Draft'), 'You need a REST API. Thanks!');
    await fireEvent.press(screen.getByRole('button', { name: 'Copy' }));
    expect(Clipboard.setStringAsync).toHaveBeenCalledWith('You need a REST API. Thanks!');
    expect(await screen.findByText('Copied.')).toBeOnTheScreen();

    await fireEvent.press(screen.getByRole('button', { name: 'Save changes' }));
    expect(fetchClient.PUT).toHaveBeenCalledWith('/api/v1/jobs/{jobId}/proposal-draft/text', {
      params: { path: { jobId: 'j-1' } },
      body: { text: 'You need a REST API. Thanks!' },
    });

    await fireEvent.press(screen.getByRole('button', { name: 'Open on Upwork' }));
    expect(WebBrowser.openBrowserAsync).toHaveBeenCalledWith(job.url);
  });

  it('explains a failed draft and suggests adding a profile', async () => {
    draft = { ...ready, status: 'failed', text: '', failure: 'ai.declined' };
    profileText = '';
    await renderScreen(<JobProposalScreen />);

    expect(await screen.findByText(/The model declined to write this draft/)).toBeOnTheScreen();
    expect(screen.getByText(/Add your profile/)).toBeOnTheScreen();
    expect(screen.getByRole('button', { name: 'Write again' })).toBeOnTheScreen();
  });

  it('asks for an API key before writing', async () => {
    keySaved = false;
    await renderScreen(<JobProposalScreen />);

    expect(await screen.findByText(/use your own Claude API key/)).toBeOnTheScreen();
    await fireEvent.press(screen.getByRole('button', { name: 'Go to Settings' }));
    expect(router.navigate).toHaveBeenCalledWith('/settings');
    expect(screen.queryByRole('button', { name: 'Write draft' })).toBeNull();
  });
});
