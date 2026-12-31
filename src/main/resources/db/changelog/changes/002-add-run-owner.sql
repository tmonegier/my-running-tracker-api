--liquibase formatted sql

--changeset tmonegier:002-add-run-owner
ALTER TABLE run ADD COLUMN user_id uuid;
DROP INDEX run_started_at_idx;
CREATE INDEX run_user_started_at_idx ON run (user_id, started_at DESC, id);
COMMENT ON COLUMN run.user_id IS 'Owner, an id of neon_auth.user. Null for runs saved before sign-in existed, until their phone sends them again';
--rollback DROP INDEX run_user_started_at_idx;
--rollback CREATE INDEX run_started_at_idx ON run (started_at DESC, id);
--rollback ALTER TABLE run DROP COLUMN user_id;
