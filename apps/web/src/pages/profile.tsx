import { type components, unwrap } from '@fcc/api-client';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { type FormEvent, useState } from 'react';
import { useTranslation } from 'react-i18next';

import { api } from '../api';
import { Alert, Button, pageClass, TextArea } from '../components/ui';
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
