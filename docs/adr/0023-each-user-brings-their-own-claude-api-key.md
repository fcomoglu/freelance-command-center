# 23. Each user brings their own Claude API key

- Status: accepted
- Date: 2026-12-11

## Context

[ADR 0022](0022-proposal-drafts-with-claude-on-request.md) called Claude with one API key from the server's
configuration. Sign-up is open, so every account would spend the operator's Anthropic credit, with no limit other
than the account's own.

## Decision

- Each user saves their own Anthropic API key (Profile on web, Settings on mobile). AI calls for a workspace use only
  that workspace's key; there is no server-wide key and no fallback to one.
- A key is checked with Anthropic (reading the configured model, which is free) before it is saved, so a typo shows
  at once rather than in the first draft.
- Keys are stored encrypted with AES-256-GCM under a key encryption key from the server's environment
  (`AI_KEY_ENCRYPTION_KEY`), with the workspace ID as authenticated data. The API never returns a key, only its last
  four characters; the key's text is never logged.
- Every call builds its Anthropic client for that call, so a decrypted key lives only for the request.
- Without a key encryption key the server cannot store keys, and AI features stay off.

## Consequences

- The operator pays nothing for other users' drafts; each user sees their spending in their own Claude Console.
- A user without a key sees **Create proposal**, and is asked for a key before writing.
- Losing or changing the key encryption key makes the stored keys unreadable; users then save theirs again.
- A database dump alone does not reveal any key; the dump and the server's environment together do.
