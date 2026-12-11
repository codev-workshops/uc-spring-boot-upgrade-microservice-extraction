-- SQLite never enforced varchar lengths, so the API accepts longer values than V1 declares.
-- Widen user-supplied columns to text so PostgreSQL accepts the same input. Constraints and indexes are kept.
ALTER TABLE users
  ALTER COLUMN username TYPE text,
  ALTER COLUMN email TYPE text,
  ALTER COLUMN image TYPE text;
ALTER TABLE articles
  ALTER COLUMN slug TYPE text,
  ALTER COLUMN title TYPE text;
ALTER TABLE tags
  ALTER COLUMN name TYPE text;
