import { unwrap } from '@fcc/api-client';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import * as WebBrowser from 'expo-web-browser';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { StyleSheet, View } from 'react-native';

import { api } from '@/api';
import { Button, Notice, TextField } from '@/components/form';
import { ThemedText } from '@/components/themed-text';
import { Spacing } from '@/constants/theme';
import { describeError } from '@/problem';

const aiKeyKey = ['ai-key'];
const CONSOLE_URL = 'https://platform.claude.com/settings/keys';

/** The user's own Anthropic API key, which pays for proposal drafts; only its last characters are ever shown. */
export function AiKeySection() {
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

  return (
    <View style={styles.section}>
      <ThemedText type="subtitle">{t('aiKey.title')}</ThemedText>
      <ThemedText themeColor="textSecondary">{t('aiKey.intro')}</ThemedText>
      <Button
        title={t('aiKey.console')}
        variant="secondary"
        onPress={() => void WebBrowser.openBrowserAsync(CONSOLE_URL)}
      />
      {saved.isError && <Notice tone="error">{describeError(saved.error, t).message}</Notice>}
      {saved.data?.saved && <Notice tone="success">{t('aiKey.saved', { hint: saved.data.hint })}</Notice>}
      {remove.isSuccess && <Notice tone="info">{t('aiKey.removed')}</Notice>}
      <TextField
        label={t('aiKey.label')}
        placeholder={t('aiKey.placeholder')}
        value={key}
        maxLength={300}
        secureTextEntry
        autoCapitalize="none"
        autoCorrect={false}
        onChangeText={(value) => {
          setKey(value);
          save.reset();
        }}
      />
      {save.isError && <Notice tone="error">{describeError(save.error, t).message}</Notice>}
      {remove.isError && <Notice tone="error">{describeError(remove.error, t).message}</Notice>}
      <Button title={t('aiKey.save')} loading={save.isPending} onPress={() => save.mutate()} />
      {saved.data?.saved && (
        <Button
          title={t('aiKey.remove')}
          variant="secondary"
          loading={remove.isPending}
          onPress={() => remove.mutate()}
        />
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  section: { gap: Spacing.two },
});
