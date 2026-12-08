import { Platform, StyleSheet, Text, type TextProps } from 'react-native';

import { FontFamily, Fonts, ThemeColor } from '@/constants/theme';
import { useTheme } from '@/hooks/use-theme';

export type ThemedTextProps = TextProps & {
  type?: 'default' | 'title' | 'small' | 'smallBold' | 'subtitle' | 'link' | 'linkPrimary' | 'code';
  themeColor?: ThemeColor;
};

export function ThemedText({ style, type = 'default', themeColor, ...rest }: ThemedTextProps) {
  const theme = useTheme();

  const color = theme[themeColor ?? (type === 'linkPrimary' ? 'accentText' : 'text')];
  return <Text style={[{ color }, styles[type], style]} {...rest} />;
}

const styles = StyleSheet.create({
  small: { fontFamily: FontFamily.medium, fontSize: 14, lineHeight: 20 },
  smallBold: { fontFamily: FontFamily.semibold, fontSize: 14, lineHeight: 20 },
  default: { fontFamily: FontFamily.regular, fontSize: 16, lineHeight: 24 },
  title: { fontFamily: FontFamily.displayBold, fontSize: 40, lineHeight: 46, letterSpacing: -0.8 },
  subtitle: { fontFamily: FontFamily.display, fontSize: 30, lineHeight: 38, letterSpacing: -0.6 },
  link: { fontFamily: FontFamily.medium, lineHeight: 30, fontSize: 14 },
  linkPrimary: { fontFamily: FontFamily.semibold, lineHeight: 30, fontSize: 14 },
  code: {
    fontFamily: Fonts.mono,
    fontWeight: Platform.select({ android: 700 }) ?? 500,
    fontSize: 12,
  },
});
