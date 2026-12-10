import { unwrap } from '@fcc/api-client';
import { useMutation } from '@tanstack/react-query';
import { Link, Outlet } from '@tanstack/react-router';
import { useTranslation } from 'react-i18next';

import { api } from '../api';
import {
  JobAlertsIcon,
  JobsIcon,
  MessagesIcon,
  NotificationsIcon,
  PlatformMailIcon,
  ProfileIcon,
  SignOutIcon,
} from '../components/icons';
import { LanguageSelect } from '../components/language-select';
import { Alert, Button } from '../components/ui';
import { describeError } from '../problem';

const navItems = [
  { to: '/', label: 'nav.jobs', Icon: JobsIcon },
  { to: '/messages', label: 'nav.messages', Icon: MessagesIcon },
  { to: '/notifications', label: 'nav.notifications', Icon: NotificationsIcon },
  { to: '/job-alerts', label: 'nav.jobAlerts', Icon: JobAlertsIcon },
  { to: '/profile', label: 'nav.profile', Icon: ProfileIcon },
  { to: '/platform-mail', label: 'nav.platformMail', Icon: PlatformMailIcon },
] as const;

/** The signed-in frame: a side menu on wide screens that stacks above the content on narrow ones. */
export function AppLayout() {
  const { t } = useTranslation();
  const me = api.query.useQuery('get', '/api/v1/me');
  const signOut = useMutation({ mutationFn: () => api.session.signOut() });

  return (
    <div className="flex min-h-screen flex-col lg:flex-row">
      <aside className="flex flex-col gap-6 border-b border-line bg-nav px-4 py-5 lg:sticky lg:top-0 lg:h-screen lg:w-64 lg:shrink-0 lg:border-r lg:border-b-0">
        <div className="flex items-center gap-3 px-2">
          <span
            aria-hidden="true"
            className="flex size-9 items-center justify-center rounded-xl bg-accent font-display text-sm font-bold text-on-accent"
          >
            FC
          </span>
          <strong className="font-display text-base">{t('app.name')}</strong>
        </div>
        <nav className="flex flex-wrap gap-1 lg:flex-col">
          {navItems.map(({ to, label, Icon }) => (
            <Link
              key={to}
              to={to}
              activeOptions={{ exact: to === '/' }}
              className="flex min-h-10 items-center gap-3 rounded-xl px-3 text-sm font-medium text-muted transition-colors hover:bg-subtle hover:text-ink"
              activeProps={{
                className: 'bg-accent-soft text-accent-ink hover:bg-accent-soft hover:text-accent-ink',
              }}
            >
              <Icon />
              {t(label)}
            </Link>
          ))}
        </nav>
        <div className="flex flex-wrap items-center gap-3 lg:mt-auto lg:flex-col lg:flex-nowrap lg:items-stretch">
          <LanguageSelect />
          {me.data && (
            <span className="hidden min-w-0 truncate px-1 text-xs text-muted lg:block" title={me.data.email}>
              {t('account.signedInAs', { email: me.data.email })}
            </span>
          )}
          <Button variant="secondary" loading={signOut.isPending} onClick={() => signOut.mutate()}>
            <SignOutIcon />
            <span className="ml-2">{t('account.signOut')}</span>
          </Button>
        </div>
      </aside>
      <div className="flex min-w-0 flex-1 flex-col">
        {me.data && !me.data.emailVerified && <VerifyEmailBanner />}
        <main className="flex-1 px-4 py-8 sm:px-8 lg:px-12 lg:py-10">
          <Outlet />
        </main>
      </div>
    </div>
  );
}

function VerifyEmailBanner() {
  const { t } = useTranslation();
  const resend = useMutation({
    mutationFn: () => unwrap(api.fetchClient.POST('/api/v1/me/email-verification')),
  });

  return (
    <div className="mx-4 mt-6 flex flex-col gap-2 sm:mx-8 lg:mx-12">
      <Alert tone="info">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <span>{t('account.unverified')}</span>
          {!resend.isSuccess && (
            <Button variant="secondary" loading={resend.isPending} onClick={() => resend.mutate()}>
              {t('account.resend')}
            </Button>
          )}
        </div>
      </Alert>
      {resend.isSuccess && <Alert tone="success">{t('account.resent')}</Alert>}
      {resend.isError && <Alert tone="error">{describeError(resend.error, t).message}</Alert>}
    </div>
  );
}
