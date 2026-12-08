# 18. Every platform through forwarded notification e-mails

- Status: accepted
- Date: 2026-12-08
- Supersedes: [ADR 0014](0014-platform-account-connections.md); the Freelancer.com part of
  [ADR 0012](0012-platforms-without-api-via-forwarded-notification-emails.md); the public API jobs of
  [ADR 0007](0007-module-boundaries-and-data-ownership.md); the message reading through platform APIs of
  [ADR 0013](0013-unified-messages-with-two-levels-of-detail.md); the proposal decisions from connected accounts of
  [ADR 0015](0015-platform-notification-feed.md)

## Context

After ADR 0017, Freelancer.com was the only platform read through an API: a server-side job sync with one personal
access token, and per-workspace OAuth connections for messages and bid decisions. The OAuth app never passed
Freelancer.com's review (it requires a verified payment card and rejects apps that serve a single user), so the
connections never worked in production, and the personal access token expires every 30 days.

Freelancer.com e-mails its users a daily digest of projects matching their skills, and notifications about messages
and bids, like every other platform. Keeping one platform on an API meant a second integration style with its own
scheduling, token storage, encryption key, public job catalog and screens, for one platform.

## Decision

- **Every platform is read from the notification e-mails its users forward** (ADR 0012). The application never
  accesses a platform, through an API or otherwise.
- The API integration is **removed**: the job sync, the account connections with their message and bid reads, the
  stored tokens and their key, and the connected accounts screen. Should an integration through an API become worth
  it again, it is written against the API of that time.
- **Every job is private** to the workspace that forwarded it; there is no shared job catalog, and a job is matched
  only against the filter of its owner.
- The platform strategies (ADR 0010, ADR 0017) are the mail sources and mail parsers of each platform.

## Consequences

- One integration path for all platforms: no OAuth reviews, token renewal, encryption key or scheduler to operate.
- What the application shows is limited to what the e-mails carry, and only what the user has switched on and
  forwards; Freelancer.com needs a forwarding rule like the other platforms.
- Messages arrive with notice detail (ADR 0013); a message is `full` only when its e-mail carries the whole text.
- Proposal decisions arrive only as far as the platforms' e-mails report them, once parsers read them; until then
  they appear as notices (ADR 0015).
- Nothing requires a confirmed e-mail address any more: the requirement protected the platform tokens of connected
  accounts.
