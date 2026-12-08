# Local setup

How to run the application locally against the real platforms and on a phone. The basic quick start is in the
[README](../README.md#getting-started); the full command list is in [CLAUDE.md](../CLAUDE.md#commands).

## Platform credentials

The job sync reads each platform with credentials from `apps/api/.env` (see `apps/api/.env.example`); a platform
without credentials is left out.

- **Freelancer.com:** generate a personal access token at https://accounts.freelancer.com/settings/develop and set
  `FREELANCER_ACCESS_TOKEN`. It is valid for 30 days.

## Platform account connections

Users connect their own Freelancer.com account (Connected accounts in the web app) to read its messages and the
decisions on its bids. This needs an OAuth app, reviewed by Freelancer.com before it works:

1. At https://accounts.freelancer.com, open "Develop with Freelancer.com" and create an application with the advanced
   scopes `fln:project_manage` (bids are only read) and `fln:messaging`, and the redirect endpoint
   `<web address>/connections/freelancer/callback` (locally `http://localhost:5173/connections/freelancer/callback`).
2. Once it is approved, set `FREELANCER_CLIENT_ID` and `FREELANCER_CLIENT_SECRET`, and `PLATFORM_TOKEN_KEY` to 32
   random bytes in base64 (`openssl rand -base64 32`), which encrypts the stored tokens. Keep the key: tokens stored
   under another key cannot be read, and every account must be connected again.

## Mobile app

The mobile app calls `http://localhost:8080` (Android emulator: `http://10.0.2.2:8080`). On a physical device, set
`EXPO_PUBLIC_API_URL` to your computer's LAN address, e.g. `EXPO_PUBLIC_API_URL=http://192.168.1.20:8080`.

### Push notifications on Android

Job alerts reach the phone through the Expo Push Service and Firebase Cloud Messaging. Expo Go cannot receive them;
the app needs a development build with your own Expo and Firebase projects:

1. Create a free Expo account, then in `apps/mobile`: `npx eas-cli@latest login` and
   `npx eas-cli@latest init --id <project id>` after creating a project on expo.dev (or let `init` create one). Set
   `EAS_PROJECT_ID` to the project id; for EAS builds add it as an EAS environment variable
   (`npx eas-cli@latest env:create`).
2. In a Firebase project, add an Android app with the package `com.freelancecommandcenter.app` and download its
   `google-services.json` (git-ignored). Add it as the EAS file environment variable `GOOGLE_SERVICES_JSON`
   (`npx eas-cli@latest env:create`); for local builds set `GOOGLE_SERVICES_JSON` to the path of the file.
3. Create a service account key in Firebase (Project settings, Service accounts) and upload it as the FCM V1 key:
   `npx eas-cli@latest credentials` (Android, Google Service Account, push notifications).
4. Build and install the development build: `npx eas-cli@latest build --profile development --platform android`,
   then open the install link on the phone.
5. Start Metro with `npm run mobile:start`, open the app, and turn on notifications under Settings.

## Forwarded platform e-mails

Upwork, Fiverr, Bionluk and Arc.dev are read from their notification e-mails
([ADR 0012](adr/0012-platforms-without-api-via-forwarded-notification-emails.md),
[ADR 0017](adr/0017-upwork-through-forwarded-notification-emails.md)). Each workspace has an inbox address, shown on
the web app's **Platform e-mails** page; a forwarding rule in your mailbox sends the platforms' notification e-mails
there.

- The platform is recognized by the sender, so the rule must keep the original sender: in Outlook use **Redirect to**
  (**Forward to** sends the mail as yourself); Gmail's forwarding keeps it.
- The platforms only send what you have switched on: keep their e-mail notifications enabled, keep your gigs and
  listings active (Fiverr sends buyer briefs only for active gigs), and turn on e-mail alerts for your saved Upwork job
  searches. Fiverr has no job board, so its e-mails bring messages, orders and briefs rather than jobs.
- Jobs read from your e-mails are visible only in your workspace.
- The address domain is `INBOUND_MAIL_DOMAIN`. In production a mail routing service (Cloudflare Email Routing with an
  Email Worker, see [Production](architecture.md#production)) receives mail for that domain and posts each raw message
  to `POST /api/v1/inbound-mail` with the recipient in `X-Envelope-To` and `INBOUND_MAIL_SECRET` as bearer token.
- Locally, set `INBOUND_MAIL_SECRET` in `apps/api/.env` and post a saved `.eml` file with the `curl` command
  from [CLAUDE.md](../CLAUDE.md#commands).
