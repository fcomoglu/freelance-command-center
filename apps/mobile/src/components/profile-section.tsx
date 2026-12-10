import { type components, unwrap } from '@fcc/api-client';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { StyleSheet, View } from 'react-native';

import { api } from '@/api';
import { Button, Notice, TextField } from '@/components/form';
import { ThemedText } from '@/components/themed-text';
import { Spacing } from '@/constants/theme';
import { describeError } from '@/problem';

type Profile = components['schemas']['Profile'];

const MAX_LENGTH = 8000;
const profileKey = ['profile'];

/** The text about the user that proposal drafts are written from. */
export function ProfileSection() {
  const { t } = useTranslation();
  const profile = useQuery({
    queryKey: profileKey,
    queryFn: ({ signal }) => unwrap(api.fetchClient.GET('/api/v1/profile', { signal })),
  });

  return (
    <View style={styles.section}>
      <ThemedText type="subtitle">{t('profile.title')}</ThemedText>
      <ThemedText themeColor="textSecondary">{t('profile.intro')}</ThemedText>
      {profile.isError && <Notice tone="error">{describeError(profile.error, t).message}</Notice>}
      {profile.data && <ProfileForm initial={profile.data} />}
    </View>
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

  return (
    <View style={styles.section}>
      <TextField
        label={t('profile.label')}
        hint={t('profile.hint', { used: text.length, max: MAX_LENGTH })}
        value={text}
        maxLength={MAX_LENGTH}
        multiline
        textAlignVertical="top"
        style={styles.text}
        onChangeText={(value) => {
          setText(value);
          save.reset();
        }}
      />
      {save.isError && <Notice tone="error">{describeError(save.error, t).message}</Notice>}
      {save.isSuccess && <Notice tone="success">{t('profile.saved')}</Notice>}
      <Button title={t('profile.save')} loading={save.isPending} onPress={() => save.mutate()} />
    </View>
  );
}

const styles = StyleSheet.create({
  section: { gap: Spacing.two },
  text: { minHeight: 180 },
});
