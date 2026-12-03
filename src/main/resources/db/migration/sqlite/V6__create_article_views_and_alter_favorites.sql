create table article_views (
  article_id varchar(255) not null,
  user_id varchar(255) null,
  viewed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

create index idx_article_views_article_id on article_views (article_id);

-- SQLite disallows non-constant defaults in ALTER TABLE ADD COLUMN, so rebuild the table.
-- Populate existing rows with epoch millis to match sqlite-jdbc DateTimeHandler comparisons.
create table article_favorites_new (
  article_id varchar(255) not null,
  user_id varchar(255) not null,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  primary key(article_id, user_id)
);

insert into article_favorites_new (article_id, user_id, created_at)
select article_id, user_id, cast(strftime('%s', 'now') as integer) * 1000
from article_favorites;

drop table article_favorites;

alter table article_favorites_new rename to article_favorites;

create index idx_article_favorites_created_at on article_favorites (created_at);
