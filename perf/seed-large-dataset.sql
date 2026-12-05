-- Synthetic load for profiling: 2,000 users, 50,000 articles (3 tags each), 200,000 favorites,
-- 100,000 comments; johndoe (user-1, password123) follows 200 users.
-- Run after the app has applied Flyway migrations: psql -U realworld -d realworld -f perf/seed-large-dataset.sql
INSERT INTO users (id, username, email, password, bio, image)
SELECT 'perf-user-' || g, 'perfuser' || g, 'perfuser' || g || '@example.com',
       '$2a$10$AbglDchyhkogGBIxNoHdN.pBDK86VNXtF.Vh6N72G9s1rjw7z2b4u', 'bio ' || g, ''
FROM generate_series(1, 2000) g;

INSERT INTO tags (id, name)
SELECT 'perf-tag-' || g, 'perftag' || g FROM generate_series(1, 50) g;

INSERT INTO articles (id, user_id, slug, title, description, body, created_at, updated_at)
SELECT 'perf-article-' || g, 'perf-user-' || (1 + g % 2000), 'perf-article-' || g, 'Perf article ' || g,
       'description ' || g, repeat('body ' || g || ' ', 50),
       now() - (g || ' minutes')::interval, now() - (g || ' minutes')::interval
FROM generate_series(1, 50000) g;

INSERT INTO article_tags (article_id, tag_id)
SELECT 'perf-article-' || g, 'perf-tag-' || (1 + (g + k * 17) % 50)
FROM generate_series(1, 50000) g, generate_series(0, 2) k;

INSERT INTO article_favorites (article_id, user_id, created_at)
SELECT DISTINCT 'perf-article-' || (1 + (g::bigint * 7919) % 50000), 'perf-user-' || (1 + (g::bigint * 104729 + g / 50000) % 2000),
       now() - ((g % 20000) || ' minutes')::interval
FROM generate_series(1, 200000) g
ON CONFLICT DO NOTHING;

INSERT INTO comments (id, body, article_id, user_id, created_at, updated_at)
SELECT 'perf-comment-' || g, 'comment ' || g, 'perf-article-' || (1 + g % 50000),
       'perf-user-' || (1 + (g * 31) % 2000), now() - (g || ' seconds')::interval, now()
FROM generate_series(1, 100000) g;

INSERT INTO follows (user_id, follow_id)
SELECT 'user-1', 'perf-user-' || g FROM generate_series(1, 200) g;

ANALYZE;
