-- No-op on SQLite, which ignores varchar lengths. Keeps version history aligned with
-- db/migration/postgresql/V4__unbounded_text_columns.sql.
SELECT 1;
