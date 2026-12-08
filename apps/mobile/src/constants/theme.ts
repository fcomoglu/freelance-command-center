/**
 * The colors of the app by role, so screens never name a shade: the light theme is indigo on white cards, the dark
 * theme lime on night blue. The same palettes style the web client.
 */

import '@/global.css';

import { Platform } from 'react-native';

export const Colors = {
  light: {
    text: '#111827',
    background: '#F4F5FA',
    backgroundElement: '#FFFFFF',
    backgroundSelected: '#EEF0F6',
    textSecondary: '#5B6275',
    line: '#E5E8F0',
    lineStrong: '#C9CEDB',
    accent: '#4338CA',
    onAccent: '#FFFFFF',
    accentSoft: '#EEF0FF',
    accentText: '#4338CA',
    money: '#047857',
    danger: '#DC2626',
  },
  dark: {
    text: '#E7EAF2',
    background: '#0B1020',
    backgroundElement: '#121829',
    backgroundSelected: '#1A2238',
    textSecondary: '#8B93A7',
    line: '#222B40',
    lineStrong: '#34405C',
    accent: '#C6F432',
    onAccent: '#05070D',
    accentSoft: 'rgba(198, 244, 50, 0.12)',
    accentText: '#C6F432',
    money: '#C6F432',
    danger: '#F87171',
  },
} as const;

/** Families loaded in the root layout; a custom font has one family per weight on Android. */
export const FontFamily = {
  regular: 'Inter_400Regular',
  medium: 'Inter_500Medium',
  semibold: 'Inter_600SemiBold',
  bold: 'Inter_700Bold',
  display: 'SpaceGrotesk_600SemiBold',
  displayBold: 'SpaceGrotesk_700Bold',
} as const;

export type ThemeColor = keyof typeof Colors.light & keyof typeof Colors.dark;

export const Fonts = Platform.select({
  ios: {
    /** iOS `UIFontDescriptorSystemDesignDefault` */
    sans: 'system-ui',
    /** iOS `UIFontDescriptorSystemDesignSerif` */
    serif: 'ui-serif',
    /** iOS `UIFontDescriptorSystemDesignRounded` */
    rounded: 'ui-rounded',
    /** iOS `UIFontDescriptorSystemDesignMonospaced` */
    mono: 'ui-monospace',
  },
  default: {
    sans: 'normal',
    serif: 'serif',
    rounded: 'normal',
    mono: 'monospace',
  },
  web: {
    sans: 'var(--font-display)',
    serif: 'var(--font-serif)',
    rounded: 'var(--font-rounded)',
    mono: 'var(--font-mono)',
  },
});

export const Spacing = {
  half: 2,
  one: 4,
  two: 8,
  three: 16,
  four: 24,
  five: 32,
  six: 64,
} as const;

export const BottomTabInset = Platform.select({ ios: 50, android: 80 }) ?? 0;
export const MaxContentWidth = 800;
