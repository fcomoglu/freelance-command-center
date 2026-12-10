-- Each workspace's own Anthropic API key, encrypted with AES-256-GCM under the server's key encryption key. The
-- workspace ID is the authenticated data, so a ciphertext cannot be moved to another workspace.
CREATE TABLE ai.api_keys (
    workspace_id uuid PRIMARY KEY,
    nonce bytea NOT NULL,
    ciphertext bytea NOT NULL,
    updated_at timestamptz NOT NULL
);
