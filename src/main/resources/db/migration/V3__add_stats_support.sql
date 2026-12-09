CREATE TABLE article_favorites_new (
  article_id varchar(255) not null,
  user_id varchar(255) not null,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  primary key(article_id, user_id)
);

INSERT INTO article_favorites_new (article_id, user_id)
SELECT article_id, user_id FROM article_favorites;

DROP TABLE article_favorites;

ALTER TABLE article_favorites_new RENAME TO article_favorites;

CREATE TABLE article_views (
  article_id varchar(255) not null,
  user_id varchar(255),
  viewed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_article_views_article_id ON article_views (article_id);
CREATE INDEX idx_article_favorites_created_at ON article_favorites (created_at);
