# 22. Proposal drafts with Claude, on request

- Status: accepted; the server-wide API key is superseded by [ADR 0023](0023-each-user-brings-their-own-claude-api-key.md)
- Date: 2026-12-11

## Context

Writing a proposal for each interesting job is the slowest part of bidding. The product knows the job (from the
forwarded e-mail) and the freelancer (from the profile, [ADR 0021](0021-profile-written-by-the-user.md)), which is
what a first draft needs. The listing text in the e-mails is cut short, and the product never reads the platform
([ADR 0018](0018-every-platform-through-forwarded-notification-emails.md)).

## Decision

- A draft is written only when the user asks for it, for one job at a time. There is no automatic drafting or
  scoring, so cost follows use.
- The `ai` module calls Claude through the official Anthropic Java SDK behind its `LanguageModel` API. Model and
  effort per task are configuration (`fcc.ai.*`); every call's tokens are stored in `ai.usage`.
- The answer is structured output (text, suggested bid, language), validated against a schema derived from a Java
  type. The instructions and the profile form a cached prompt prefix.
- A request the model declines is retried on a fallback model chosen by the API (server-side fallbacks).
- The request returns at once and the draft is written in the background; clients poll until it is ready. A model
  call can take minutes, longer than the proxy in front of the API waits for a response.
- The user may paste the full listing text from the platform; otherwise the draft is written from the e-mail's text.
- The draft is stored per job and can be edited and rewritten. It is never sent to the platform: the user copies it
  and submits it there.
- Without an API key the feature is off and the clients hide it.

## Consequences

- Running the feature needs an Anthropic API key and is paid per use; `ai.usage` holds the data for cost reports and
  limits.
- Tests never call Claude: integration tests replace `LanguageModel` with a fake.
- A restart during writing writes the draft again, because the request event stays in the outbox until the writer
  finishes.
