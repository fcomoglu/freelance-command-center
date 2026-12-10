# 19. Receive forwarded mail over SMTP

- Status: accepted; keeping the webhook is superseded by [ADR 0020](0020-smtp-as-the-only-way-mail-comes-in.md)
- Date: 2026-12-10
- Supersedes: the mail routing service of [ADR 0016](0016-single-host-deployment-behind-cloudflare.md) as the way
  production receives forwarded mail

## Context

Forwarded platform e-mails reached the API through Cloudflare Email Routing and an Email Worker that posts them to
the inbound mail webhook. Email Routing enforces the sender's DMARC policy. A forwarded mail cannot pass it: it
comes from the user's mailbox, not from the platform's servers, so SPF fails, and Outlook's **Redirect to** rewrites
the message, so the platform's DKIM signature breaks too. Upwork, Fiverr and Arc.dev publish `p=reject`, so every
mail of theirs was refused (`550 5.7.1 DMARC checks failed`); only platforms with a lax policy got through. Email
Routing has no setting to skip the check.

## Decision

- The API runs an **SMTP server** (`platform.adapter.in.smtp`, SubEthaSMTP) next to the webhook. The inbound domain
  is a subdomain whose MX record points to the host; the host publishes port 25 to the API.
- It applies **no SPF, DKIM or DMARC policy**. Who may deliver is decided by the inbox address, a random secret
  (ADR 0012): mail to an address no workspace has is refused at `RCPT`, before its data is sent.
- It accepts at most a few recipients and the configured message size, limits concurrent connections, and answers
  a mail it cannot store with a temporary failure, so the forwarding server retries it.
- The webhook stays for deployments that receive mail through a routing service and for local tests with `curl`.

## Consequences

- Mail from every platform arrives, whatever its DMARC policy and however the user's mailbox forwards it.
- The host publishes a port: its address is public through the MX record, and like every mail server it is probed
  by spam senders, which are refused at `RCPT`. Changing the inbound domain changes every inbox address, so users
  update their forwarding rule once.
- The server offers no STARTTLS: forwarding servers fall back to plain SMTP, so mail travels unencrypted between the
  user's mailbox and the host. Adding a certificate is possible later without changing the design.
