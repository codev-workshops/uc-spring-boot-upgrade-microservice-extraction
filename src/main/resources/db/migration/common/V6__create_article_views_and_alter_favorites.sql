create table article_views (
  article_id varchar(255) not null,
  user_id varchar(255) null,
  viewed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

create index idx_article_views_article_id on article_views (article_id);

create table article_favorites_new (
  article_id varchar(255) not null,
  user_id varchar(255) not null,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  primary key(article_id, user_id)
);

insert into article_favorites_new (article_id, user_id)
select article_id, user_id from article_favorites;

drop table article_favorites;

alter table article_favorites_new rename to article_favorites;
