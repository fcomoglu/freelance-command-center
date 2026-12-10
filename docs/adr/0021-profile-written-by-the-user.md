# 21. Profile written by the user

- Status: accepted
- Date: 2026-12-11
- Supersedes: the imported, read-only profile of [ADR 0011](0011-product-focus-one-inbox.md)

## Context

[ADR 0011](0011-product-focus-one-inbox.md) ruled out a hand-edited profile: the profile that AI features need was to
be imported from the connected platform accounts. Since [ADR 0018](0018-every-platform-through-forwarded-notification-emails.md)
the product connects to no platform account, so there is nothing to import from. Proposal drafts still need to know
who the freelancer is: their experience, notable projects and rates.

## Decision

- The `profile` module holds one free-text profile per workspace, written by the user (at most 8,000 characters).
- The text is not structured into fields. Freelancers already keep this in a CV and on the platforms; copying it in
  is cheaper than filling in a form, and a language model reads free text as well as fields.
- An empty text means no profile. Features that use the profile still work without it, with a hint to add one.
- The profile is never sent to a platform.

## Consequences

- Web has a Profile page; mobile shows the profile in Settings.
- The profile is the stable part of AI prompts, so it can be cached as a prompt prefix.
- Keeping the profile current is the user's job; the product does not compare it with the platform profiles.
