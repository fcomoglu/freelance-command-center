-- The ai module owns the ai schema; other modules never read these tables directly.
CREATE SCHEMA ai;

-- The tokens of every language model call, for cost reports and limits per workspace.
CREATE TABLE ai.usage (
    id                 uuid PRIMARY KEY,
    workspace_id       uuid        NOT NULL,
    task               text        NOT NULL,
    model              text        NOT NULL,
    input_tokens       bigint      NOT NULL,
    output_tokens      bigint      NOT NULL,
    cache_write_tokens bigint      NOT NULL,
    cache_read_tokens  bigint      NOT NULL,
    created_at         timestamptz NOT NULL
);

CREATE INDEX usage_workspace_idx ON ai.usage (workspace_id, created_at);

-- The proposal module owns the proposal schema.
CREATE SCHEMA proposal;

-- One draft per job and workspace; each request writes a new revision of it.
CREATE TABLE proposal.drafts (
    id               uuid PRIMARY KEY,
    workspace_id     uuid        NOT NULL,
    job_id           uuid        NOT NULL,
    status           text        NOT NULL,
    revision         integer     NOT NULL,
    full_description text        NOT NULL,
    note             text        NOT NULL,
    text             text        NOT NULL,
    bid_type         text,
    bid_amount       numeric(12, 2),
    bid_currency     text,
    language         text,
    failure          text,
    updated_at       timestamptz NOT NULL,
    version          bigint      NOT NULL,
    UNIQUE (workspace_id, job_id)
);
