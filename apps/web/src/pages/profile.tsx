import { type components, unwrap } from '@fcc/api-client';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { type FormEvent, useState } from 'react';
import { useTranslation } from 'react-i18next';

import { api } from '../api';
import { Alert, Button, linkClass, pageClass, TextArea, TextField } from '../components/ui';
import { describeError } from '../problem';

type Profile = components['schemas']['Profile'];

const MAX_LENGTH = 8000;
const profileKey = ['profile'];

export function ProfilePage() {
  const { t } = useTranslation();
  const profile = useQuery({
    queryKey: profileKey,
    queryFn: ({ signal }) => unwrap(api.fetchClient.GET('/api/v1/profile', { signal })),
  });

  return (
    <section className={pageClass}>
      <h1 className="text-3xl font-semibold tracking-tight">{t('profile.title')}</h1>
      <div className="flex max-w-2xl flex-col gap-6">
        <p className="text-sm text-muted">{t('profile.intro')}</p>
        {profile.isError && <Alert tone="error">{describeError(profile.error, t).message}</Alert>}
        {profile.data && <ProfileForm initial={profile.data} />}
        <AiKeySection />
      </div>
    </section>
  );
}

/** Edits a copy of the saved profile; mounted once the profile has loaded. */
function ProfileForm({ initial }: { initial: Profile }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [text, setText] = useState(initial.text);

  const save = useMutation({
    mutationFn: () => unwrap(api.fetchClient.PUT('/api/v1/profile', { body: { text } })),
    onSuccess: (saved) => {
      queryClient.setQueryData(profileKey, saved);
      setText(saved.text);
    },
  });

  function submit(event: FormEvent) {
    event.preventDefault();
    save.mutate();
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-4 rounded-2xl border border-line bg-surface p-5">
      <TextArea
        label={t('profile.label')}
        hint={t('profile.hint', { used: text.length, max: MAX_LENGTH })}
        value={text}
        maxLength={MAX_LENGTH}
        rows={14}
        onChange={(event) => {
          setText(event.target.value);
          save.reset();
        }}
      />
      {save.isError && <Alert tone="error">{describeError(save.error, t).message}</Alert>}
      {save.isSuccess && <Alert tone="success">{t('profile.saved')}</Alert>}
      <Button type="submit" loading={save.isPending} className="self-start">
        {t('profile.save')}
      </Button>
    </form>
  );
}

const aiKeyKey = ['ai-key'];
const CONSOLE_URL = 'https://platform.claude.com/settings/keys';

/** The user's own Anthropic API key, which pays for proposal drafts; only its last characters are ever shown. */
function AiKeySection() {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [key, setKey] = useState('');
  const saved = useQuery({
    queryKey: aiKeyKey,
    queryFn: ({ signal }) => unwrap(api.fetchClient.GET('/api/v1/ai-key', { signal })),
  });
  const save = useMutation({
    mutationFn: () => unwrap(api.fetchClient.PUT('/api/v1/ai-key', { body: { key } })),
    onSuccess: (result) => {
      queryClient.setQueryData(aiKeyKey, result);
      setKey('');
      remove.reset();
    },
  });
  const remove = useMutation({
    mutationFn: () => unwrap(api.fetchClient.DELETE('/api/v1/ai-key')),
    onSuccess: () => {
      queryClient.setQueryData(aiKeyKey, { saved: false });
      save.reset();
    },
  });

  function submit(event: FormEvent) {
    event.preventDefault();
    save.mutate();
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-4 rounded-2xl border border-line bg-surface p-5">
      <h2 className="font-sans text-lg font-semibold">{t('aiKey.title')}</h2>
      <p className="text-sm text-muted">
        {t('aiKey.intro')}{' '}
        <a href={CONSOLE_URL} target="_blank" rel="noopener noreferrer" className={linkClass}>
          {t('aiKey.console')}
        </a>
      </p>
      {saved.isError && <Alert tone="error">{describeError(saved.error, t).message}</Alert>}
      {saved.data?.saved && <Alert tone="success">{t('aiKey.saved', { hint: saved.data.hint })}</Alert>}
      {remove.isSuccess && <Alert tone="info">{t('aiKey.removed')}</Alert>}
      <TextField
        label={t('aiKey.label')}
        type="password"
        autoComplete="off"
        spellCheck={false}
        placeholder={t('aiKey.placeholder')}
        value={key}
        maxLength={300}
        onChange={(event) => {
          setKey(event.target.value);
          save.reset();
        }}
      />
      {save.isError && <Alert tone="error">{describeError(save.error, t).message}</Alert>}
      {remove.isError && <Alert tone="error">{describeError(remove.error, t).message}</Alert>}
      <div className="flex flex-wrap gap-2">
        <Button type="submit" loading={save.isPending} disabled={key.trim() === ''}>
          {t('aiKey.save')}
        </Button>
        {saved.data?.saved && (
          <Button
            type="button"
            variant="secondary"
            loading={remove.isPending}
            onClick={() => remove.mutate()}
          >
            {t('aiKey.remove')}
          </Button>
        )}
      </div>
    </form>
  );
}
