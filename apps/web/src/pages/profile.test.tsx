import { cleanup, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { ok, renderScreen } from '../test-support';
import { ProfilePage } from './profile';

const api = vi.hoisted(() => ({ GET: vi.fn(), PUT: vi.fn(), DELETE: vi.fn() }));
vi.mock('../api', () => ({ api: { fetchClient: api } }));

afterEach(() => {
  cleanup();
  vi.resetAllMocks();
});

/** Answers the profile with `text` and the API key status with `key`. */
function serve(text: string, key: { saved: boolean; hint?: string }) {
  api.GET.mockImplementation(async (path: string) => (path === '/api/v1/ai-key' ? ok(key) : ok({ text })));
}

describe('ProfilePage', () => {
  it('shows the saved profile and saves the edited text', async () => {
    serve('Backend developer.', { saved: false });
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
    serve('', { saved: false });
    await renderScreen(<ProfilePage />);

    await userEvent.type(await screen.findByLabelText('About you'), 'Java');

    expect(screen.getByText(/4 \/ 8000 characters/)).toBeTruthy();
  });

  it('saves an API key, shows only its hint, and removes it', async () => {
    serve('', { saved: false });
    api.PUT.mockResolvedValue(ok({ saved: true, hint: 'WXYZ' }));
    api.DELETE.mockResolvedValue(ok());
    await renderScreen(<ProfilePage />);

    const field = await screen.findByLabelText('API key');
    expect(field.getAttribute('type')).toBe('password');
    await userEvent.type(field, 'sk-ant-api03-secretWXYZ');
    await userEvent.click(screen.getByRole('button', { name: 'Save key' }));

    expect(api.PUT).toHaveBeenCalledWith('/api/v1/ai-key', { body: { key: 'sk-ant-api03-secretWXYZ' } });
    expect(await screen.findByText('Saved key: ends in WXYZ.')).toBeTruthy();
    expect((field as HTMLInputElement).value).toBe('');

    await userEvent.click(screen.getByRole('button', { name: 'Remove key' }));
    expect(api.DELETE).toHaveBeenCalledWith('/api/v1/ai-key');
    expect(await screen.findByText('Key removed.')).toBeTruthy();
    expect(screen.queryByText(/Saved key/)).toBeNull();
  });
});
