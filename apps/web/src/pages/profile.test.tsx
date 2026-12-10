import { cleanup, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { ok, renderScreen } from '../test-support';
import { ProfilePage } from './profile';

const api = vi.hoisted(() => ({ GET: vi.fn(), PUT: vi.fn() }));
vi.mock('../api', () => ({ api: { fetchClient: api } }));

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

describe('ProfilePage', () => {
  it('shows the saved profile and saves the edited text', async () => {
    api.GET.mockResolvedValue(ok({ text: 'Backend developer.' }));
    api.PUT.mockImplementation(async (_path: string, { body }: { body: { text: string } }) =>
      ok({ text: body.text.trim() }),
    );
    await renderScreen(<ProfilePage />);

    const field = await screen.findByLabelText('About you');
    expect((field as HTMLTextAreaElement).value).toBe('Backend developer.');
    await userEvent.type(field, ' Java and PHP. ');
    await userEvent.click(screen.getByRole('button', { name: 'Save profile' }));

    expect(api.PUT).toHaveBeenCalledWith('/api/v1/profile', {
      body: { text: 'Backend developer. Java and PHP. ' },
    });
    expect(await screen.findByText('Profile saved.')).toBeTruthy();
    expect((field as HTMLTextAreaElement).value).toBe('Backend developer. Java and PHP.');
  });

  it('counts the characters against the limit', async () => {
    api.GET.mockResolvedValue(ok({ text: '' }));
    await renderScreen(<ProfilePage />);

    await userEvent.type(await screen.findByLabelText('About you'), 'Java');

    expect(screen.getByText(/4 \/ 8000 characters/)).toBeTruthy();
  });
});
