# 17. Upwork through forwarded notification e-mails

- Status: accepted
- Date: 2026-12-08
- Supersedes: the Upwork part of [ADR 0012](0012-platforms-without-api-via-forwarded-notification-emails.md)

## Context

ADR 0012 kept Upwork on its official GraphQL API. Upwork reviews every request for an API key, and it rejected this
application's request. Its published requirements include at least $25,000 of lifetime activity on Upwork (earnings,
spend or both) and a described use case; an individual freelancer's account rarely meets the activity requirement,
and every installation of the product would face the same review.

Upwork e-mails its users the same kinds of notifications as the platforms of ADR 0012: job alerts for saved searches,
messages, and updates on proposals and contracts.

## Decision

- Upwork is read from its **forwarded notification e-mails**, like Fiverr, Bionluk and Arc.dev (ADR 0012). The
  application never accesses upwork.com.
- The Upwork API integration is **removed**: the server-side job sync, the account connections with their message and
  proposal reads, and the stored server token. Should API access become possible, a new integration is written
  against the API of that time.
- Every platform read from e-mail has its own **mail source** adapter (its sender domains and site) next to its mail
  parsers, selected through `PlatformRegistry` like the API capabilities (ADR 0010). Moving a platform between its API
  and its e-mails, or adding one, changes only the platform's adapters.

## Consequences

- Upwork works for every user without an API review.
- Upwork jobs are private jobs of the workspace (ADR 0012) and only those Upwork e-mails the user, such as the alerts
  of saved searches; there is no shared Upwork job feed.
- Upwork messages arrive with notice detail (ADR 0013), and proposal decisions only as far as the e-mails report them.
- Until its parsers are written, every Upwork e-mail appears as a notice (ADR 0015).
- No Upwork GraphQL queries, token rotation or API key permissions to maintain.
