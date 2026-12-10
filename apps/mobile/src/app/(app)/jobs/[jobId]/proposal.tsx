import { ApiError, type components, unwrap } from '@fcc/api-client';
import { errorKey, formatBudget } from '@fcc/i18n';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import * as Clipboard from 'expo-clipboard';
import { router, useLocalSearchParams } from 'expo-router';
import * as WebBrowser from 'expo-web-browser';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { KeyboardAvoidingView, Platform, ScrollView, StyleSheet, View } from 'react-native';

import { api } from '@/api';
import { Button, Notice, TextField } from '@/components/form';
import { ThemedText } from '@/components/themed-text';
import { ThemedView } from '@/components/themed-view';
import { FontFamily, MaxContentWidth, Spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/use-theme';
import { describeError } from '@/problem';

type Job = components['schemas']['Job'];
type Draft = components['schemas']['ProposalDraft'];

// Writing a draft takes up to a few minutes; a short poll shows the result soon after it is stored.
const PENDING_POLL_MS = 2_000;

const draftKey = (jobId: string) => ['proposal-draft', jobId];

/** Reads a job's draft; a job without one reads as `null` rather than as an error. */
async function fetchDraft(jobId: string, signal: AbortSignal): Promise<Draft | null> {
  try {
    return await unwrap(
      api.fetchClient.GET('/api/v1/jobs/{jobId}/proposal-draft', { params: { path: { jobId } }, signal }),
    );
  } catch (error) {
    if (error instanceof ApiError && error.problem.code === 'proposal.draft_not_found') return null;
    throw error;
  }
}

/** Writes a proposal draft for one job with Claude; the user copies it and sends it on the platform. */
export default function JobProposalScreen() {
  const { t } = useTranslation();
  const { jobId } = useLocalSearchParams<{ jobId: string }>();
  const job = useQuery({
    queryKey: ['job', jobId],
    queryFn: ({ signal }) =>
      unwrap(api.fetchClient.GET('/api/v1/jobs/{jobId}', { params: { path: { jobId } }, signal })),
  });
  const aiKey = useQuery({
    queryKey: ['ai-key'],
    queryFn: ({ signal }) => unwrap(api.fetchClient.GET('/api/v1/ai-key', { signal })),
  });
  const draft = useQuery({
    queryKey: draftKey(jobId),
    queryFn: ({ signal }) => fetchDraft(jobId, signal),
    refetchInterval: (query) => (query.state.data?.status === 'pending' ? PENDING_POLL_MS : false),
  });
  const profile = useQuery({
    queryKey: ['profile'],
    queryFn: ({ signal }) => unwrap(api.fetchClient.GET('/api/v1/profile', { signal })),
  });

  return (
    <ThemedView style={styles.container}>
      <KeyboardAvoidingView style={styles.content} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
        <ScrollView contentContainerStyle={styles.scroll} keyboardShouldPersistTaps="handled">
          {job.isError && <Notice tone="error">{describeError(job.error, t).message}</Notice>}
          {job.data && (
            <>
              <JobSummary job={job.data} />
              {draft.isSuccess && aiKey.isSuccess && (
                <>
                  {aiKey.data.saved ? (
                    <>
                      {profile.data?.text === '' && <Notice tone="info">{t('proposal.noProfile')}</Notice>}
                      <DraftRequest jobId={jobId} draft={draft.data} />
                    </>
                  ) : (
                    <>
                      <Notice tone="info">{t('proposal.noKey')}</Notice>
                      <Button
                        title={t('proposal.settingsLink')}
                        variant="secondary"
                        onPress={() => router.navigate('/settings')}
                      />
                    </>
                  )}
                  {draft.data && draft.data.text !== '' && (
                    // Remounts on every stored change, so the editor starts from the newest text.
                    <DraftEditor key={draft.data.updatedAt} jobId={jobId} draft={draft.data} />
                  )}
                </>
              )}
              {draft.isError && <Notice tone="error">{describeError(draft.error, t).message}</Notice>}
              <SendOnPlatform job={job.data} />
            </>
          )}
        </ScrollView>
      </KeyboardAvoidingView>
    </ThemedView>
  );
}

function JobSummary({ job }: { job: Job }) {
  const { t, i18n } = useTranslation();
  const theme = useTheme();
  return (
    <View style={[styles.card, { backgroundColor: theme.backgroundElement, borderColor: theme.line }]}>
      <ThemedText type="small" themeColor="textSecondary">
        {t(`platforms.${job.platform}`)}
      </ThemedText>
      <ThemedText type="smallBold" style={styles.title}>
        {job.title}
      </ThemedText>
      {job.budget && (
        <ThemedText type="smallBold" themeColor="money" style={styles.money}>
          {formatBudget(job.budget, i18n.resolvedLanguage ?? 'en', t)}
        </ThemedText>
      )}
      {job.description ? (
        <ThemedText type="small" themeColor="textSecondary">
          {job.description}
        </ThemedText>
      ) : null}
      {job.skills.length > 0 && (
        <ThemedText type="small" themeColor="textSecondary">
          {job.skills.join(' · ')}
        </ThemedText>
      )}
    </View>
  );
}

/** The inputs of a draft and the button that writes it, with the state of the current revision. */
function DraftRequest({ jobId, draft }: { jobId: string; draft: Draft | null }) {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [fullDescription, setFullDescription] = useState(draft?.fullDescription ?? '');
  const [note, setNote] = useState(draft?.note ?? '');

  const request = useMutation({
    mutationFn: () =>
      unwrap(
        api.fetchClient.POST('/api/v1/jobs/{jobId}/proposal-draft', {
          params: { path: { jobId } },
          body: { fullDescription, note },
        }),
      ),
    onSuccess: (pending) => queryClient.setQueryData(draftKey(jobId), pending),
  });
  const pending = draft?.status === 'pending';

  return (
    <View style={styles.section}>
      <TextField
        label={t('proposal.fullDescription')}
        hint={t('proposal.fullDescriptionHint')}
        value={fullDescription}
        maxLength={20_000}
        multiline
        textAlignVertical="top"
        style={styles.pasted}
        onChangeText={setFullDescription}
      />
      <TextField
        label={t('proposal.note')}
        placeholder={t('proposal.notePlaceholder')}
        value={note}
        maxLength={1_000}
        onChangeText={setNote}
      />
      {request.isError && <Notice tone="error">{describeError(request.error, t).message}</Notice>}
      {pending && <Notice tone="info">{t('proposal.writing')}</Notice>}
      {draft?.status === 'failed' && draft.failure && (
        <Notice tone="error">{t('proposal.failed', { reason: t(errorKey(draft.failure)) })}</Notice>
      )}
      <Button
        title={t(draft ? 'proposal.writeAgain' : 'proposal.write')}
        loading={request.isPending || pending}
        onPress={() => request.mutate()}
      />
    </View>
  );
}

/** The written draft: editable, with the suggested bid and a copy button. */
function DraftEditor({ jobId, draft }: { jobId: string; draft: Draft }) {
  const { t, i18n } = useTranslation();
  const queryClient = useQueryClient();
  const [text, setText] = useState(draft.text);
  const [copied, setCopied] = useState(false);

  const save = useMutation({
    mutationFn: () =>
      unwrap(
        api.fetchClient.PUT('/api/v1/jobs/{jobId}/proposal-draft/text', {
          params: { path: { jobId } },
          body: { text },
        }),
      ),
    onSuccess: (saved) => queryClient.setQueryData(draftKey(jobId), saved),
  });

  async function copy() {
    await Clipboard.setStringAsync(text);
    setCopied(true);
  }

  return (
    <View style={styles.section}>
      {draft.suggestedBid && (
        <ThemedText type="small">
          <ThemedText type="small" themeColor="textSecondary">
            {t('proposal.suggestedBid')}:{' '}
          </ThemedText>
          <ThemedText type="smallBold" themeColor="money">
            {formatBudget(
              { type: draft.suggestedBid.type, minimum: draft.suggestedBid.amount },
              i18n.resolvedLanguage ?? 'en',
              t,
            )}
          </ThemedText>
        </ThemedText>
      )}
      <TextField
        label={t('proposal.draft')}
        value={text}
        maxLength={10_000}
        multiline
        textAlignVertical="top"
        editable={draft.status !== 'pending'}
        style={styles.draft}
        onChangeText={(value) => {
          setText(value);
          setCopied(false);
          save.reset();
        }}
      />
      {save.isError && <Notice tone="error">{describeError(save.error, t).message}</Notice>}
      {save.isSuccess && <Notice tone="success">{t('proposal.saved')}</Notice>}
      {copied && <Notice tone="success">{t('proposal.copied')}</Notice>}
      <Button title={t('proposal.copy')} onPress={() => void copy()} />
      {text !== draft.text && (
        <Button
          title={t('proposal.save')}
          variant="secondary"
          loading={save.isPending}
          onPress={() => save.mutate()}
        />
      )}
    </View>
  );
}

function SendOnPlatform({ job }: { job: Job }) {
  const { t } = useTranslation();
  const platform = t(`platforms.${job.platform}`);
  return (
    <View style={styles.section}>
      <Button
        title={t('jobs.openOn', { platform })}
        variant="secondary"
        onPress={() => void WebBrowser.openBrowserAsync(job.url)}
      />
      <ThemedText type="small" themeColor="textSecondary">
        {t('proposal.sendHint', { platform })}
      </ThemedText>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, alignItems: 'center' },
  content: { flex: 1, width: '100%', maxWidth: MaxContentWidth },
  scroll: { padding: Spacing.three, gap: Spacing.four, paddingBottom: Spacing.six },
  card: { borderRadius: 18, borderWidth: 1, padding: Spacing.three, gap: Spacing.two },
  title: { fontSize: 17, lineHeight: 23 },
  money: { fontFamily: FontFamily.display, fontSize: 16 },
  section: { gap: Spacing.two },
  pasted: { minHeight: 120 },
  draft: { minHeight: 240 },
});
