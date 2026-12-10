import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { useTranslation } from 'react-i18next';
import { SafeAreaView } from 'react-native-safe-area-context';
import { supportedLanguages } from '@fcc/i18n';

import { AccountSection } from '@/components/account-section';
import { AiKeySection } from '@/components/ai-key-section';
import { JobAlertsSection } from '@/components/job-alerts-section';
import { ProfileSection } from '@/components/profile-section';
import { ThemedText } from '@/components/themed-text';
import { ThemedView } from '@/components/themed-view';
import { MaxContentWidth, Spacing } from '@/constants/theme';
import { useTheme } from '@/hooks/use-theme';

export default function SettingsScreen() {
  const { t, i18n } = useTranslation();
  const theme = useTheme();

  return (
    <ThemedView style={styles.container}>
      <SafeAreaView style={styles.safeArea}>
        <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
          <JobAlertsSection />
          <View style={styles.separated}>
            <ProfileSection />
          </View>
          <View style={styles.separated}>
            <AiKeySection />
          </View>
          <ThemedText type="subtitle" style={styles.heading}>
            {t('settings.language')}
          </ThemedText>
          {supportedLanguages.map((language) => {
            const selected = i18n.resolvedLanguage === language;
            return (
              <Pressable
                key={language}
                accessibilityRole="radio"
                accessibilityState={{ selected }}
                onPress={() => void i18n.changeLanguage(language)}
              >
                <ThemedView
                  type="backgroundElement"
                  style={[styles.option, { borderColor: selected ? theme.accent : theme.line }]}
                >
                  <ThemedText type={selected ? 'smallBold' : 'small'}>{t(`language.${language}`)}</ThemedText>
                  {selected && <View style={[styles.dot, { backgroundColor: theme.accent }]} />}
                </ThemedView>
              </Pressable>
            );
          })}
          <AccountSection />
        </ScrollView>
      </SafeAreaView>
    </ThemedView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, alignItems: 'center' },
  safeArea: { flex: 1, width: '100%', maxWidth: MaxContentWidth },
  content: { padding: Spacing.four, gap: Spacing.two },
  heading: { marginTop: Spacing.four },
  separated: { marginTop: Spacing.four },
  option: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    padding: Spacing.three,
    borderRadius: 14,
    borderWidth: 1,
  },
  dot: { width: 10, height: 10, borderRadius: 5 },
});
