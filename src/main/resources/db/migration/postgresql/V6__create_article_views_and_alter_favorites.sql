create table article_views (
  article_id varchar(255) not null,
  user_id varchar(255) null,
  viewed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

create index idx_article_views_article_id on article_views (article_id);

alter table article_favorites
  add column created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;

create index idx_article_favorites_created_at on article_favorites (created_at);
