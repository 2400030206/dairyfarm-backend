-- Apply once before deploying with Hibernate schema validation.
ALTER TABLE users ADD COLUMN recovery_key_hash VARCHAR(64) NULL;
