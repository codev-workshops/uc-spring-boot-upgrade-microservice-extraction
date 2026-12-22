-- PostgreSQL port of db/migration/sqlite/V3__harden_tag_schema.sql: same end state and data rules.
-- Flyway runs this script in a single transaction: if any statement fails, nothing is applied.
-- Column names are unchanged, so application code written against V1 keeps working during rollout.
-- Rollback: db/rollback/U3__harden_tag_schema.sql

-- 1. Normalise tag names: strip surrounding spaces, tabs, line breaks and non-breaking spaces,
--    which produced logical duplicates and invisible tags.
UPDATE tags SET name = btrim(name, chr(32) || chr(9) || chr(10) || chr(11) || chr(12) || chr(13) || chr(160));

-- 2. Keep one link per (article, tag name), pointing at the canonical tag (lowest id per name).
--    Links to missing articles/tags and to blank tags are dropped; articles without tags are untouched.
CREATE TABLE article_tags_v3_migration AS
SELECT DISTINCT AT.article_id AS article_id, canonical.id AS tag_id
FROM article_tags AT
JOIN articles A ON A.id = AT.article_id
JOIN tags T ON T.id = AT.tag_id
JOIN (SELECT name, min(id) AS id FROM tags GROUP BY name) canonical ON canonical.name = T.name
WHERE length(T.name) > 0;

-- 3. Merge duplicates into the canonical row, drop blank tags, then add UNIQUE / CHECK constraints.
DELETE FROM tags T
WHERE length(T.name) = 0
   OR T.id <> (SELECT min(C.id) FROM tags C WHERE C.name = T.name);
ALTER TABLE tags
  ADD CONSTRAINT tags_name_key UNIQUE (name),
  ADD CONSTRAINT tags_name_check
    CHECK (length(btrim(name, chr(32) || chr(9) || chr(10) || chr(11) || chr(12) || chr(13) || chr(160))) > 0);

-- 4. Rebuild the junction table with a composite primary key and foreign keys.
DROP TABLE article_tags;
create table article_tags (
  article_id varchar(255) not null REFERENCES articles(id) ON DELETE CASCADE,
  tag_id varchar(255) not null REFERENCES tags(id) ON DELETE CASCADE,
  primary key (article_id, tag_id)
);
INSERT INTO article_tags (article_id, tag_id)
SELECT article_id, tag_id FROM article_tags_v3_migration;
DROP TABLE article_tags_v3_migration;

-- The primary key covers lookups by article; this covers lookups by tag.
CREATE INDEX idx_article_tags_tag_id ON article_tags(tag_id);
