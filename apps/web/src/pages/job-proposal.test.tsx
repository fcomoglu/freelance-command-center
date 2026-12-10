import { type components } from '@fcc/api-client';
import { cleanup, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import type { ReactNode } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { ok, renderScreen } from '../test-support';
import { JobProposalPage } from './job-proposal';

type Draft = components['schemas']['ProposalDraft'];

const api = vi.hoisted(() => ({ GET: vi.fn(), POST: vi.fn(), PUT: vi.fn() }));
vi.mock('../api', () => ({ api: { fetchClient: api } }));
vi.mock('@tanstack/react-router', () => ({
  Link: ({ to, children, ...rest }: { to: string; children: ReactNode }) => (
    <a href={to} {...rest}>
      {children}
    </a>
  ),
}));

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
let profileText: string;
let keySaved: boolean;

beforeEach(() => {
  draft = null;
  profileText = 'Senior Java developer.';
  keySaved = true;
  api.GET.mockImplementation(async (path: string) => {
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
  });
});

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

describe('JobProposalPage', () => {
  it('requests a draft with the pasted listing and the note, and shows it when it is written', async () => {
    api.POST.mockImplementation(
      async (_path: string, { body }: { body: { fullDescription: string; note: string } }) => {
        draft = { ...ready, ...body };
        return ok({ ...ready, ...body, status: 'pending', text: '' });
      },
    );
    await renderScreen(<JobProposalPage jobId="j-1" />);

    expect(await screen.findByRole('heading', { name: 'Spring Boot REST API' })).toBeTruthy();
    await userEvent.click(await screen.findByText('Paste the full listing'));
    await userEvent.type(screen.getByLabelText('Full listing text (optional)'), 'The whole listing.');
    await userEvent.type(screen.getByLabelText('Note (optional)'), 'Keep it short');
    await userEvent.click(screen.getByRole('button', { name: 'Write draft' }));

    expect(api.POST).toHaveBeenCalledWith('/api/v1/jobs/{jobId}/proposal-draft', {
      params: { path: { jobId: 'j-1' } },
      body: { fullDescription: 'The whole listing.', note: 'Keep it short' },
    });
    expect(await screen.findByText(/Claude is writing the draft/)).toBeTruthy();
    const editor = await screen.findByLabelText('Draft', {}, { timeout: 4000 });
    expect((editor as HTMLTextAreaElement).value).toBe('You need a REST API.');
    expect(screen.getByText('$600')).toBeTruthy();
  });

  it('copies the draft and saves an edit', async () => {
    draft = ready;
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true });
    api.PUT.mockImplementation(async (_path: string, { body }: { body: { text: string } }) =>
      ok({ ...ready, text: body.text, updatedAt: '2026-12-11T10:02:00Z' }),
    );
    await renderScreen(<JobProposalPage jobId="j-1" />);

    const editor = await screen.findByLabelText('Draft');
    await userEvent.type(editor, ' Thanks!');
    await userEvent.click(screen.getByRole('button', { name: 'Copy' }));
    expect(writeText).toHaveBeenCalledWith('You need a REST API. Thanks!');
    expect(await screen.findByText('Copied.')).toBeTruthy();

    await userEvent.click(screen.getByRole('button', { name: 'Save changes' }));
    expect(api.PUT).toHaveBeenCalledWith('/api/v1/jobs/{jobId}/proposal-draft/text', {
      params: { path: { jobId: 'j-1' } },
      body: { text: 'You need a REST API. Thanks!' },
    });
    await waitFor(() => expect(screen.queryByRole('button', { name: 'Save changes' })).toBeNull());
  });

  it('explains a failed draft and suggests adding a profile', async () => {
    draft = { ...ready, status: 'failed', text: '', failure: 'ai.declined' };
    profileText = '';
    await renderScreen(<JobProposalPage jobId="j-1" />);

    expect(await screen.findByText(/The model declined to write this draft/)).toBeTruthy();
    expect(screen.getByText(/Add your profile/)).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Write again' })).toBeTruthy();
  });

  it('asks for an API key before writing, and still shows the stored draft', async () => {
    keySaved = false;
    draft = ready;
    await renderScreen(<JobProposalPage jobId="j-1" />);

    expect(await screen.findByText(/use your own Claude API key/)).toBeTruthy();
    expect((screen.getByLabelText('Draft') as HTMLTextAreaElement).value).toBe(ready.text);
    expect(screen.queryByRole('button', { name: 'Write draft' })).toBeNull();
    expect(screen.getByRole('link', { name: 'Open on Upwork' }).getAttribute('href')).toBe(job.url);
  });
});
