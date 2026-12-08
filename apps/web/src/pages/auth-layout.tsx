import { Link, Outlet } from '@tanstack/react-router';
import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';

import { LanguageSelect } from '../components/language-select';
import { linkClass } from '../components/ui';

export function AuthLayout() {
  const { t } = useTranslation();
  return (
    <div className="flex min-h-screen flex-col">
      <header className="flex items-center justify-between px-6 py-5">
        <span className="flex items-center gap-3">
          <span
            aria-hidden="true"
            className="flex size-9 items-center justify-center rounded-xl bg-accent font-display text-sm font-bold text-on-accent"
          >
            FC
          </span>
          <strong className="font-display text-base">{t('app.name')}</strong>
        </span>
        <LanguageSelect />
      </header>
      <main className="flex flex-1 flex-col items-center gap-8 px-4 pt-10 pb-16">
        <p className="max-w-md text-center text-sm text-muted">{t('app.tagline')}</p>
        <div className="h-fit w-full max-w-sm rounded-2xl border border-line bg-surface p-7 shadow-sm">
          <Outlet />
        </div>
      </main>
    </div>
  );
}

export function AuthTitle({ children }: { children: ReactNode }) {
  return <h1 className="mb-6 text-2xl font-semibold tracking-tight">{children}</h1>;
}

export function BackToSignIn() {
  const { t } = useTranslation();
  return (
    <p className="mt-6 text-sm">
      <Link to="/sign-in" className={linkClass}>
        {t('auth.backToSignIn')}
      </Link>
    </p>
  );
}
