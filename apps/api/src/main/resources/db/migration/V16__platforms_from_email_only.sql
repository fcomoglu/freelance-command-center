-- Every platform is read from the notification e-mails users forward (ADR 0018): the job sync and the platform account
-- connections go, with their tokens and proposal statuses.
DROP TABLE platform.proposal_statuses;
DROP TABLE platform.connection_attempts;
DROP TABLE platform.connections;
DROP TABLE platform.job_sync_states;
DROP TABLE platform.raw_job_listings;

-- Every job belongs to the workspace that forwarded it; the public jobs of the job sync go, and so do its undelivered
-- listings, which have no owner and can no longer be read.
DELETE FROM event_publication
WHERE completion_date IS NULL
    AND event_type = 'com.freelancecommandcenter.platform.api.JobDiscovered'
    AND serialized_event NOT LIKE '%"owner":{%';
DELETE FROM job.jobs WHERE owner_workspace_id IS NULL;
ALTER TABLE job.jobs ALTER COLUMN owner_workspace_id SET NOT NULL;
ALTER TABLE job.jobs DROP CONSTRAINT jobs_listing_key;
ALTER TABLE job.jobs ADD CONSTRAINT jobs_listing_key UNIQUE (owner_workspace_id, platform, external_id);

-- Keyset pagination of a workspace's feed, with and without a platform filter.
DROP INDEX job.jobs_feed_idx;
DROP INDEX job.jobs_platform_feed_idx;
CREATE INDEX jobs_feed_idx ON job.jobs (owner_workspace_id, posted_at DESC, id DESC);
CREATE INDEX jobs_platform_feed_idx ON job.jobs (owner_workspace_id, platform, posted_at DESC, id DESC);

-- A job is matched only against the filter of its owner, which is found by its key.
DROP INDEX matching.job_filters_platforms_idx;
