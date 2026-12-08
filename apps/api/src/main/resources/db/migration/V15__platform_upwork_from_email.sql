-- Upwork is read from forwarded e-mails (ADR 0017): the server's Upwork token and the accounts connected through the
-- Upwork API, with their tokens and proposal statuses, are no longer used.
DROP TABLE platform.oauth_refresh_tokens;
DELETE FROM platform.connection_attempts WHERE platform = 'upwork';
DELETE FROM platform.connections WHERE platform = 'upwork';
