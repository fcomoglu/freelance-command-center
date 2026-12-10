import { Stack } from 'expo-router';
import { useTranslation } from 'react-i18next';

import { FontFamily } from '@/constants/theme';

/** Signed-in part of the app: the tabs, and the screens pushed over them. */
export default function AppLayout() {
  const { t } = useTranslation();
  return (
    <Stack screenOptions={{ headerTitleStyle: { fontFamily: FontFamily.semibold } }}>
      <Stack.Screen name="(tabs)" options={{ headerShown: false }} />
      <Stack.Screen name="jobs/[jobId]/proposal" options={{ title: t('proposal.title') }} />
    </Stack>
  );
}
