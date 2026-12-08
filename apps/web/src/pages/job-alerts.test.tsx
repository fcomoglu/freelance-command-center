import { cleanup, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { ok, renderScreen } from '../test-support';
import { JobAlertsPage } from './job-alerts';

const api = vi.hoisted(() => ({ GET: vi.fn(), PUT: vi.fn() }));
vi.mock('../api', () => ({ api: { fetchClient: api } }));

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

describe('JobAlertsPage', () => {
  it('adds normalized keywords and saves them with the chosen platforms', async () => {
    api.GET.mockResolvedValue(ok({ keywords: ['java'], platforms: ['freelancer'] }));
    api.PUT.mockImplementation(async (_path: string, { body }: { body: unknown }) => ok(body));
    await renderScreen(<JobAlertsPage />);

    await userEvent.type(await screen.findByLabelText('Keywords'), '  Spring   Boot ');
    await userEvent.click(screen.getByRole('button', { name: 'Add' }));
    await userEvent.click(screen.getByLabelText('Upwork'));
    await userEvent.click(screen.getByRole('button', { name: 'Save' }));

    expect(api.PUT).toHaveBeenCalledWith('/api/v1/job-filter', {
      body: { keywords: ['java', 'spring boot'], platforms: ['freelancer', 'upwork'] },
    });
    expect(await screen.findByText('Saved.')).toBeTruthy();
  });

  it('does not add a keyword twice and warns when none are left', async () => {
    api.GET.mockResolvedValue(ok({ keywords: ['java'], platforms: [] }));
    await renderScreen(<JobAlertsPage />);

    await userEvent.type(await screen.findByLabelText('Keywords'), 'JAVA');
    expect(screen.getByRole('button', { name: 'Add' }).hasAttribute('disabled')).toBe(true);

    await userEvent.click(screen.getByRole('button', { name: 'Remove java' }));

    expect(screen.getByText(/Add at least one keyword/)).toBeTruthy();
  });
});
