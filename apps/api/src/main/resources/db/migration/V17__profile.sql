-- The profile module owns the profile schema; other modules never read these tables directly.
CREATE SCHEMA profile;

-- One profile per workspace; a workspace without a row has an empty profile.
CREATE TABLE profile.profiles (
    workspace_id uuid PRIMARY KEY,
    text         text NOT NULL
);
