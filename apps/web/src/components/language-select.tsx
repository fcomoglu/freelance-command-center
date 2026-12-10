import { supportedLanguages, type SupportedLanguage } from '@fcc/i18n';
import { useTranslation } from 'react-i18next';

import { changeLanguage } from '../i18n';
import { Select } from './ui';

export function LanguageSelect() {
  const { t, i18n } = useTranslation();
  return (
    <label className="flex items-center gap-2 text-sm text-muted">
      {t('settings.language')}
      <Select
        value={i18n.resolvedLanguage}
        onChange={(event) => void changeLanguage(event.target.value as SupportedLanguage)}
      >
        {supportedLanguages.map((language) => (
          <option key={language} value={language}>
            {t(`language.${language}`)}
          </option>
        ))}
      </Select>
    </label>
  );
}
