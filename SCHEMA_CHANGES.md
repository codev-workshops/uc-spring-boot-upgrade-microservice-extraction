# Schema changes

PostgreSQL in the application, in-memory SQLite in tests, managed by Flyway. Vendor-neutral scripts live in `src/main/resources/db/migration/common`; scripts that need vendor-specific SQL have one copy per database in `db/migration/{vendor}` and `db/seed/{vendor}`, where Spring Boot replaces `{vendor}` with `postgresql` or `sqlite` from the JDBC URL (`spring.flyway.locations`). Both copies of a version must produce the same schema and data. Seed data is only applied outside the `test` profile, so tests run every schema migration on an empty database. The SQLite scripts are unchanged from before the PostgreSQL move, so their Flyway checksums still validate.

| Version | Script | Purpose |
|---|---|---|
| V1 | `db/migration/common/V1__create_tables.sql` | Initial tables |
| V2 | `db/seed/{vendor}/V2__seed_data.sql` | Sample users, articles, tags (dev only) |
| V3 | `db/migration/{vendor}/V3__harden_tag_schema.sql` | Constrain tags and the article/tag junction table |
| V4 | `db/migration/{vendor}/V4__unbounded_text_columns.sql` | PostgreSQL: widen user-supplied `varchar` columns to `text` (SQLite never enforced the lengths); no-op on SQLite |

## ERD (after V3)

```mermaid
erDiagram
    users ||--o{ articles : writes
    users ||--o{ comments : writes
    users ||--o{ follows : "follows / is followed"
    users ||--o{ article_favorites : favorites
    articles ||--o{ article_favorites : "favorited by"
    articles ||--o{ comments : has
    articles ||--o{ article_tags : "tagged with"
    tags ||--o{ article_tags : "applied to"

    users {
        varchar id PK
        varchar username UK
        varchar email UK
        varchar password
        text bio
        varchar image
    }
    articles {
        varchar id PK
        varchar user_id
        varchar slug UK
        varchar title
        text description
        text body
        timestamp created_at
        timestamp updated_at
    }
    tags {
        varchar id PK
        varchar name UK "NOT NULL, CHECK non-blank"
    }
    article_tags {
        varchar article_id PK,FK
        varchar tag_id PK,FK
    }
    article_favorites {
        varchar article_id PK
        varchar user_id PK
    }
    follows {
        varchar user_id
        varchar follow_id
    }
    comments {
        varchar id PK
        text body
        varchar article_id
        varchar user_id
        timestamp created_at
        timestamp updated_at
    }
```

## V3 — tag schema hardening

Before (V1) and after (V3) for the two tables V3 changes:

```sql
-- Before (V1)
create table tags (
  id varchar(255) primary key,
  name varchar(255) not null
);
create table article_tags (
  article_id varchar(255) not null,
  tag_id varchar(255) not null
);

-- After (V3)
create table tags (
  id varchar(255) primary key,
  name varchar(255) not null UNIQUE CHECK (length(trim(name, char(32, 9, 10, 11, 12, 13, 160))) > 0)
);
create table article_tags (
  article_id varchar(255) not null REFERENCES articles(id) ON DELETE CASCADE,
  tag_id varchar(255) not null REFERENCES tags(id) ON DELETE CASCADE,
  primary key (article_id, tag_id)
);
CREATE INDEX idx_article_tags_tag_id ON article_tags(tag_id);
```

V1 already stored tags in their own `tags` table with an `article_tags` junction table, but without constraints, so duplicate tag names, duplicate links and orphan links were possible. V3:

1. Trims surrounding spaces, tabs, line breaks and non-breaking spaces from tag names.
2. Merges tags with the same name into the one with the lowest id and re-points their links.
3. Drops blank tags, duplicate links, and links to missing articles or tags. Articles without tags are untouched.
4. Gives `tags` a `UNIQUE(name)` and a non-blank `CHECK` (SQLite rebuilds the table; PostgreSQL uses `ALTER TABLE ADD CONSTRAINT`), and rebuilds `article_tags` with `PRIMARY KEY(article_id, tag_id)` and `ON DELETE CASCADE` foreign keys.
5. Adds `idx_article_tags_tag_id` for lookups by tag (the primary key covers lookups by article).

**Transactions:** Flyway runs each migration in one transaction on both databases, so a failure leaves the V2 schema and data untouched.

**Backward compatibility:** table and column names are unchanged, so code written against V1 keeps reading and writing. Inserting a duplicate tag name or duplicate link now fails instead of silently creating bad data.

**Foreign keys:** PostgreSQL always enforces them; SQLite (tests) only with `PRAGMA foreign_keys = ON`, which this app does not set. `MyBatisArticleRepository.remove` and `MyBatisTagRepository.remove` delete `article_tags` rows explicitly, and articles are inserted before their links, so the code is correct with or without enforcement.

**Rollback:** `db/rollback/U3__harden_tag_schema.sql` restores the V1 table shapes (keeping V4's `text` tag name) and removes the V3 and V4 history rows, so Flyway reapplies both on the next start. It is outside the Flyway locations (undo migrations need Flyway Teams), so run it manually. Merged tags stay merged and dropped rows are not restored.
