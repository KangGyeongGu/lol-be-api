-- Bulk-seed N deterministic virtual users for load testing (idempotent).
--
-- Deterministic UUID: user index g (1..N) -> '00000000-0000-4000-8000-' || lpad(g,12).
-- k6 mints JWTs with sub = the SAME formula (uuidForIndex), so tokens and DB rows
-- agree without exporting any user list. PLAY-entry persists FKs (game_player,
-- purchase) -> users(id), so the rows MUST exist before any game is started.
--
-- Usage: psql ... -v n=5000 -f seed_users.sql   (n defaults via run.sh)
INSERT INTO users (id, kakao_id, nickname, language, score, coin)
SELECT ('00000000-0000-4000-8000-'||lpad(g::text,12,'0'))::uuid,
       'load-'||g, 'lt_'||g, 'JAVA', 0, 1000000000
FROM generate_series(1, :n) AS g
ON CONFLICT (id) DO NOTHING;
