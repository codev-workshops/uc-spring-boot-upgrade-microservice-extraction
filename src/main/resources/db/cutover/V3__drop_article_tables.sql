-- Migration: drop article-owned tables after articles-service cutover
-- Ticket:    articles-service extraction (see AGENTS.md "Cutover order")
-- Applied only when the `cutover` profile adds classpath:db/cutover to Flyway's locations,
-- after article data has been migrated into articles-service. comments.article_id remains a
-- plain cross-service ID (no foreign key) referencing articles-service.

DROP TABLE IF EXISTS article_favorites;
DROP TABLE IF EXISTS article_tags;
DROP TABLE IF EXISTS tags;
DROP TABLE IF EXISTS articles;

CREATE INDEX IF NOT EXISTS idx_comments_article_id ON comments (article_id);
