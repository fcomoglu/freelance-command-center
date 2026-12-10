# 20. SMTP as the only way mail comes in

- Status: accepted
- Date: 2026-12-10
- Supersedes: the inbound mail webhook kept by [ADR 0019](0019-receive-forwarded-mail-over-smtp.md)

## Context

ADR 0019 moved production to the API's own SMTP server and kept the inbound mail webhook, with its Cloudflare Email
Worker, as an alternative for deployments behind a mail routing service and for local tests. Nothing uses it any
more: the routing service it was built for refuses the very mails the application exists to read, and tests and
local development can deliver over SMTP as a mailbox does. Keeping it meant a second entry point with its own shared
secret, security filter chain, Worker code and deployment.

## Decision

- The webhook (`POST /api/v1/inbound-mail`), its security filter chain, the shared secret (`INBOUND_MAIL_SECRET`)
  and the Email Worker are **removed**. Mail reaches the application only through its SMTP server.
- Integration tests and local development deliver mail over SMTP; the server runs locally on port 2525.

## Consequences

- One way in, which tests exercise exactly as production uses it, and one secret less to operate.
- A deployment that cannot publish an SMTP port needs a new adapter; the use case behind it stays the same.
