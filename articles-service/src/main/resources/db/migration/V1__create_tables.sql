-- Articles bounded context. user_id columns hold monolith user IDs and are not FK-enforced.
create table articles (
  id varchar(255) primary key,
  user_id varchar(255),
  slug varchar(255) UNIQUE,
  title varchar(255),
  description text,
  body text,
  created_at TIMESTAMP NOT NULL,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

create index idx_articles_user_id on articles (user_id);

create table article_favorites (
  article_id varchar(255) not null,
  user_id varchar(255) not null,
  primary key(article_id, user_id)
);

create index idx_article_favorites_user_id on article_favorites (user_id);

create table tags (
  id varchar(255) primary key,
  name varchar(255) not null
);

create table article_tags (
  article_id varchar(255) not null,
  tag_id varchar(255) not null
);

create index idx_article_tags_article_id on article_tags (article_id);
create index idx_article_tags_tag_id on article_tags (tag_id);
