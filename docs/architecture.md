# Architecture

The system design as currently agreed. Implementation status is tracked in the [README](../README.md#features).

## Goals

- One inbox for freelance work across several platforms: new jobs, messages and platform notifications, with push
  notifications on the phone ([ADR 0011](adr/0011-product-focus-one-inbox.md)).
- AI assistance (job scoring, proposal drafting, price suggestions) with predictable cost (planned).
- Web and mobile clients on top of one backend.
- A codebase that demonstrates production-grade practices: clear module boundaries, tests, CI, documentation.

## System context

```mermaid
flowchart LR
    user([Freelancer])
    web[Web app<br/>React]
    mobile[Mobile app<br/>Expo]
    api[API<br/>Spring Boot]
    db[(PostgreSQL)]
    redis[(Redis)]
    claude[Claude API]
    sites[Platforms<br/>Freelancer.com, Upwork, Fiverr, Bionluk, Arc.dev]
    mailbox[User's mailbox]

    user --> web & mobile
    web & mobile -->|REST / JSON| api
    api --> db & redis
    api --> claude
    sites -->|notification e-mails| mailbox
    mailbox -->|forwarding rule, SMTP to the inbound domain| api
```

## Platform integration strategy

Every platform is read from the notification e-mails the user forwards to the workspace's inbox address
([ADR 0012](adr/0012-platforms-without-api-via-forwarded-notification-emails.md),
[ADR 0018](adr/0018-every-platform-through-forwarded-notification-emails.md)); the application never accesses a
platform. Fiverr, Bionluk and Arc.dev forbid automated access in their terms, Upwork grants API keys only to accounts
with substantial platform activity, and Freelancer.com reviews every OAuth app; e-mail works for every user without
any of that. Replies and proposals happen on the platform.

| Platform | What its e-mails bring |
|---|---|
| Freelancer.com | A daily digest of projects matching the user's skills, messages, bid updates |
| Upwork | Job alerts (only for Freelancer Plus members), messages, interview invitations, proposal and contract updates |
| Fiverr | A seller marketplace without a job board: messages, orders and buyer briefs |
| Bionluk | Messages and notices; only the buyer requests it e-mails reach the feed |
| Arc.dev | Matching jobs |

Patterns in the `platform` module (reasons in [ADR 0010](adr/0010-architecture-style-and-platform-patterns.md)):

- **Capability ports (interface segregation):** `MailSource` (the domains a platform sends its e-mails from and its
  site) and `PlatformMailParser` (one kind of its e-mails).
- **Strategy + registry:** every adapter is a strategy for its port; `PlatformRegistry` selects it by `PlatformCode`
  and assigns each forwarded mail to the platform of the most specific matching sender domain. A platform's adapters
  live in its own package (`adapter.out.<platform>`), so adding a platform changes that package; outside it, a new
  platform needs only its `PlatformCode` constant, its name in the translations and its entry in the clients'
  platform list (`platforms` in `@fcc/api-client`). A test and the type check fail until the name and the entry
  exist.
- **Anti-corruption layer and chain of parsers:** a `PlatformMailParser` reads one kind of notification e-mail of a
  platform into the canonical models (`JobListing`, `PlatformMessage`, `PlatformNotification`). A platform has any
  number of parsers; the first one that understands a mail reads it, and a mail no parser understands is shown as a
  notice. The raw mail is kept, so an improved parser can read it again. Parsers read the plain-text part, which
  Outlook's **Redirect to** replaces with text it renders from the HTML part; Outlook keeps the HTML part itself. So a
  parser understands both the platform's own text and Outlook's rendering, or falls back to the HTML part (read with
  jsoup). Freelancer.com's project digest (contests in it are skipped) and Upwork's job alerts have their parsers;
  the parsers for the other mails are (planned).

### Forwarded platform e-mails

- Each workspace has an inbox address (`/api/v1/mail-inbox`) whose local part is a random secret on the inbound
  domain (`INBOUND_MAIL_DOMAIN`); it can be replaced, and mail to a replaced address is dropped. The response also
  names the platforms read from e-mail with their sender domains, so the forwarding instructions of the clients need
  no change when a platform is added.
- The API receives mail for the inbound domain itself, over SMTP (`platform.adapter.in.smtp`,
  [ADR 0019](adr/0019-receive-forwarded-mail-over-smtp.md)). It applies no SPF, DKIM or DMARC policy, as a forwarded
  mail fails them by nature; the secret address decides who may deliver, and mail to an address no workspace has is
  refused at `RCPT`.
- SMTP is the only way mail comes in ([ADR 0020](adr/0020-smtp-as-the-only-way-mail-comes-in.md)); tests and local
  development deliver over SMTP too.
- The sender's domain names the platform (its `MailSource`). Every mail is stored once per Message-ID with its raw
  message (`platform.inbound_mails`) and listed for the workspace (`/api/v1/inbound-mails`) as `processed`,
  `unrecognized` (platform known, no parser understands the mail) or `unknown_sender`.
- The platform's mail parsers read the mail in the same transaction. Each job in it is published as a
  `JobDiscovered` event with the workspace as its owner, so it becomes a private job of that workspace and is matched
  only against its job filter; each message is published as a `MessageReceived` event and each notification as a
  `NotificationReceived` event for the workspace. An `unrecognized` mail is published as a notice: its subject, the
  start of its text and the platform's site ([ADR 0015](adr/0015-platform-notification-feed.md)). A redelivered mail
  publishes nothing. A parser that fails leaves the mail `unrecognized` instead of rejecting it, and the stored raw
  message can be read again.
- An account security mail that no parser understands (password reset, sign-in from a new device, verification code,
  card authentication; recognized by its subject) is dropped without being stored or shown, whatever its sender: such
  mails arrive with the forwarded platform mails and carry links or codes that give access to the user's account.
- `job` turns each `JobDiscovered` event into a job of the workspace, unique per platform listing and owner. Only a
  newer platform update changes a job, so repeated events are harmless; a new job publishes `JobPublished`.

### New-job notifications

- Each workspace has one **job filter** (`matching`, `/api/v1/job-filter`): keywords and platforms. A job matches
  when it is on a chosen platform and its title, description or skills contain a keyword as a whole word or phrase,
  ignoring case. A filter without keywords matches nothing, so nobody is notified before choosing keywords.
- `matching` checks every `JobPublished` against the filter of the job's owner and publishes `JobMatched` when it
  matches.
- `notification` pushes each match to the phones of the workspace (`/api/v1/devices`, one per Expo push token, with
  the app language for the texts) through the Expo Push Service, which forwards to FCM and APNs. The log
  `notification.job_notifications` makes repeated events harmless. Tokens the service reports as unregistered are
  removed; delivery receipts are not read. Push is best effort: a failed push is logged, not retried.

### Messages

Reasons in [ADR 0013](adr/0013-unified-messages-with-two-levels-of-detail.md).

- `platform` delivers every message read from a forwarded e-mail as a `MessageReceived` event in the canonical
  `PlatformMessage` form. Its level of detail is `notice` (what the notification showed, possibly nothing), or `full`
  when the e-mail carries the whole message.
- `messaging` keeps one conversation per workspace and platform conversation, and each message once per conversation.
  The messages of one conversation are applied one after the other under a row lock. The conversation's summary
  (other party, link, preview, level of detail) follows its newest message.
- Every new inbound message counts as unread until the conversation is opened in a client
  (`POST /api/v1/conversations/{id}/read`); the platform's own read state is not used.
- A new inbound message publishes `MessageArrived`; `notification` pushes it to the workspace's phones like a job
  alert (log `notification.message_notifications`, Android channel `messages`).
- Replies are written on the platform: the clients link to the conversation there.

### Notifications

Reasons in [ADR 0015](adr/0015-platform-notification-feed.md).

- `platform` delivers every notification as a `NotificationReceived` event in the canonical `PlatformNotification`
  form, read from [forwarded e-mails](#forwarded-platform-e-mails). The kind is `proposal_shortlisted`,
  `proposal_awarded`, `proposal_rejected`, `proposal_revoked` (decisions on the user's proposals, once a parser reads
  them) or `notice`; clients translate the kind, a notice carries the platform's own text.
- `notification` keeps each notification once per workspace and platform id (`notification.notifications`) and lists
  the feed newest first (`/api/v1/notifications`). Unread state is kept by the application
  (`POST /api/v1/notifications/{id}/read`, `POST /api/v1/notifications/read` for all).
- A new notification is pushed to the workspace's phones like a job alert (Android channel `notifications`); a
  repeated event finds the notification stored and pushes nothing.

## Backend modules

| Module | Responsibility |
|---|---|
| `identity` | Users, workspaces, authentication (JWT access + refresh tokens). |
| `profile` | The freelancer's profile: free text the user writes about their experience, projects and rates, the input of proposal drafts ([ADR 0021](adr/0021-profile-written-by-the-user.md)). |
| `platform` | Inbox addresses for forwarded e-mails and the per-platform mail sources and parsers. The only module that knows platform specifics. |
| `job` | The jobs of each workspace, read from its forwarded e-mails: normalized listings and de-duplication. |
| `messaging` | The inbox: conversations and messages from every platform, per workspace, with unread state. |
| `matching` | Per-workspace job filters, rule-based pre-filtering and fit scores; re-scores when the profile or filters change. |
| `proposal` | Proposal drafts for a job, written by the language model on the user's request from the job, the profile and an optional pasted listing and note; the user edits and copies them and submits on the platform ([ADR 0022](adr/0022-proposal-drafts-with-claude-on-request.md)). Proposal outcomes from the platforms' e-mails (planned). |
| `ai` | Claude behind the `LanguageModel` API, paid by each user's own Anthropic API key, stored encrypted ([ADR 0023](adr/0023-each-user-brings-their-own-claude-api-key.md)): structured answers with the configured model and effort per task, cached prompt prefixes, server-side fallback on a declined request, and token usage per call and workspace. |
| `notification` | The notification feed (proposal decisions, platform notices), the phones registered for push, and delivery of new jobs, messages and notifications: push (mobile), e-mail and in-app. |
| `shared` | Cross-cutting kernel: IDs (including `WorkspaceId`), platform codes, money, pagination, error model, HTTP client settings. Kept deliberately small. |

Each module follows the hexagonal layout described in `CLAUDE.md` (`domain` / `application` / `adapter`).

The product ends at the proposal outcome: work on won projects (milestones, delivery, earnings) stays on the
platform.

## Data ownership

- Every user-owned record belongs to a **workspace** (`WorkspaceId`), not directly to a user. A user has exactly one
  workspace; the indirection lets agencies and teams be added without a schema migration.
- Jobs, messages, notifications, scores, filters, proposals and AI usage are always per workspace: everything comes
  from the e-mails a workspace forwarded, and data from one user's mail is never shown to another user.

## Authentication

Owned by the `identity` module; details and reasons in [ADR 0008](adr/0008-authentication.md).

- Sign-up and sign-in with e-mail and password. Passwords are hashed with Argon2id. Responses never reveal whether an
  e-mail address is registered.
- Sign-up creates the user and their workspace and sends a link to confirm the e-mail address; unverified users can
  sign in and use the application.
- **Access token:** RS256-signed JWT, valid for 15 minutes, carrying the user id (`sub`) and workspace id (`wid`).
  Every module reads it through Spring Security's resource-server support; controllers receive the caller as an
  `AuthenticatedUser`.
- **Refresh token:** opaque random value, stored only as a SHA-256 hash, valid for 30 days, rotated on every use.
  Reusing an already rotated token revokes its whole token family (one family per signed-in device).
- **Web:** requests from an allowed origin (`fcc.identity.web-origins`) get the refresh token as the `fcc_refresh`
  cookie (`HttpOnly`, `Secure`, `SameSite=Strict`, path `/api/v1/auth`), never in the body; the access token is kept
  in memory only. Other browser origins are rejected by CORS. **Mobile:** requests without an `Origin`
  get the refresh token in the response body and send it back in the body; mobile stores both tokens with
  `expo-secure-store`.
- E-mail verification and password reset use single-use, hashed, expiring tokens; requesting a new link invalidates
  the earlier one. A password reset revokes every refresh token of the user.
- Attempt limits (Redis, answered with 429 `identity.too_many_attempts`): after 10 failed sign-ins within 15 minutes
  an e-mail address cannot sign in until the window ends; password reset requests are limited to 3 per address and
  hour, verification e-mail resends to 3 per user and hour. Unknown addresses are counted too, so a refusal reveals
  nothing. All `POST /api/v1/auth/**` requests are limited per client IP address
  (`fcc.identity.auth-requests-per-ip-per-minute`, default 20). Behind a reverse proxy the client address comes from
  the `X-Forwarded-For` header of a proxy on a private network (`server.forward-headers-strategy: native`).
- Outgoing e-mail goes through the `IdentityMailer` port; locally it is caught by Mailpit. Sign-in with Google (planned)
  attaches to the same user via the e-mail address.

## API conventions

Reasons in [ADR 0009](adr/0009-api-contract.md).

- **Contract:** code-first. springdoc generates the OpenAPI document from controllers and DTOs; it is committed as
  `packages/api-client/openapi.json` and CI fails when it differs from the code. Clients use types generated from
  it with `openapi-typescript` and call the API through `openapi-fetch` / `openapi-react-query`.
- **Paths:** `/api/v1/<plural-resource>`, kebab-case. Additive changes stay in `v1`; clients ignore unknown fields.
  A breaking change introduces `v2` for the affected resources.
- **Authentication:** `Authorization: Bearer <access token>` (see [Authentication](#authentication)).
- **IDs:** UUIDv7 generated by the application, exposed as strings. Domain code wraps them in typed IDs (`JobId`).
- **JSON:** camelCase properties; timestamps as ISO 8601 UTC (`2026-11-19T18:30:00Z`); dates as `2026-11-19`;
  money as `{"amount": "1250.00", "currency": "USD"}` with a decimal string and an ISO 4217 code.
- **Lists:** cursor pagination everywhere. Request `?limit=20&cursor=<opaque>` (default 20, maximum 100); response
  `{"items": [...], "nextCursor": "<opaque>" | null}`. Cursors are keyset positions, not offsets.
- **Errors:** RFC 9457 `application/problem+json` with a stable `code` (`<module>.<reason>`, for example
  `identity.invalid_token`). Validation errors use `code: "validation.failed"` and an `errors` array
  of `{"field", "code"}` (`validation.not_blank`, ...). Clients translate `code`; `detail` is English text for
  developers and is never shown to users.
- **Idempotency:** endpoints with external side effects accept an `Idempotency-Key` header.

## Core flow: from new job to proposal

```mermaid
sequenceDiagram
    participant S as Inbound mail
    participant P as platform
    participant J as job
    participant M as matching
    participant A as ai
    participant R as proposal
    participant N as notification

    S->>P: forwarded e-mail with new listings
    P->>J: JobDiscovered (event)
    J->>J: normalize, de-duplicate per workspace
    J->>M: JobPublished (event)
    M->>M: rule-based pre-filter (the owner's filter)
    M->>N: JobMatched (event), notify
    Note over R: The user asks for a draft of one job (202, status pending)
    R->>R: ProposalDraftRequested (event), written in the background
    R->>A: profile + job (+ pasted listing, note)
    A-->>R: draft text + suggested bid + language
    Note over R: The client polls until the draft is ready
    Note over R: The user submits the approved draft on the platform
    P-->>R: ProposalStatusChanged (event) from a forwarded e-mail
```

## AI cost strategy

1. **The user's own key.** Every call is billed to the API key the user saved; the operator pays for none.
2. **On request only.** The model is called when the user asks for a draft; nothing is scored or drafted
   automatically.
3. **Prompt caching.** The instructions and the freelancer profile form a stable, cached prefix; only the job text
   varies.
4. **Model and effort per task** are configuration (`fcc.ai.model`, `fcc.ai.efforts.<task>`), not code.
5. **Usage tracking.** Every call stores its tokens (input, output, cache writes and reads) in `ai.usage`, so cost
   reports and limits per workspace are possible.

## Internationalization

- UI languages: English (default/fallback) and Turkish; more can be added by adding a locale folder.
- Shared translation resources in `packages/i18n`, used by web and mobile.
- The API is language-neutral: it returns stable error codes; clients translate them. Server-generated text that
  reaches users (e.g. notification emails) uses Spring `MessageSource` with the user's preferred locale.
- AI-generated proposals are written in the language of the job post unless the user overrides it.

## Deployment

The application ships as two container images, independent of the hosting provider:

- **API** (`apps/api/Dockerfile`): the Spring Boot jar, extracted into layers, on a Java 25 JRE, running as a non-root
  user. It needs PostgreSQL 18, Redis 8 and an SMTP server, and is configured only through environment variables (the
  production settings are listed in `apps/api/.env.example`). Flyway migrates the database on start.
- **Web** (`apps/web/Dockerfile`): nginx serves the built app and forwards `/api` to the API (`API_URL`), so the web
  app and the API share one origin, as with the Vite proxy in development: no CORS, and the `SameSite=Strict` refresh
  cookie works. Built assets are cached for a year (their names carry a content hash), `index.html` is revalidated.

`infra/compose.app.yaml` runs both images on the local infrastructure. CI builds both images on every change.

### Production

One host runs `infra/compose.prod.yaml` behind Cloudflare ([ADR 0016](adr/0016-single-host-deployment-behind-cloudflare.md)):

```mermaid
flowchart LR
    browser([Browsers, phones]) -->|HTTPS app subdomain| edge[Cloudflare]
    platforms([Forwarded platform mail]) -->|SMTP, port 25: MX of the inbound subdomain| api
    edge -->|tunnel| cloudflared
    subgraph host [Host: infra/compose.prod.yaml]
        cloudflared --> web[web nginx] --> api[API]
        api --> postgres[(PostgreSQL)] & redis[(Redis)]
        backup[daily pg_dump] --> postgres
    end
    api -->|SMTP| relay[SMTP relay]
```

- **Host:** a Hetzner Cloud arm64 server running Ubuntu with Docker. SSH accepts keys only, the firewall allows only
  SSH (Docker publishes the SMTP port past it), the app runs as an unprivileged user in the `docker` group, and security updates install unattended.
- **Ingress:** a Cloudflare Tunnel; its public hostname (the app subdomain) points to `http://web:80`. The host
  publishes no HTTP ports. Cloudflare appends the client address to `X-Forwarded-For`, which the API trusts behind its
  internal proxies.
- **Mail in:** `INBOUND_MAIL_DOMAIN` is a subdomain with an A record (not proxied) for the host and an MX record
  naming itself; the host publishes port 25 to the API's SMTP server, which greets with that name.
- **Mail out:** an SMTP relay with SPF and DKIM on a sending subdomain (`SPRING_MAIL_*`, `FCC_IDENTITY_MAIL_FROM`).
- **Settings:** `infra/.env` for the stack (app subdomain, database password, tunnel token) and `apps/api/.env` for the
  API, both only on the host.
- **Backups:** a daily `pg_dump` into `infra/backups/`, kept for 14 days; off-site copies (planned).
- **Releases:** `git push prod main` to a bare repository on the host (`~/fcc.git`), whose `post-receive` hook
  (`infra/deploy/post-receive`) checks out `main` into `~/fcc`, rebuilds and replaces the changed images, and prunes old
  ones. Set up once with `git init --bare ~/fcc.git` and the hook copied to `~/fcc.git/hooks/`; the remote and host
  name stay out of the repository.
- **Monitoring:** `/health` on the app subdomain returns the API's health status (database and Redis included), for
  an external uptime monitor that alerts by e-mail.

## Quality gates

- CI on every pull request: build, unit + integration tests of the API and the clients, module boundary
  verification, lint, type-check, container images.
- Code coverage reported for the API (JaCoCo); no fixed vanity threshold, but new code is expected to be tested.
- Dependency updates through Dependabot.
