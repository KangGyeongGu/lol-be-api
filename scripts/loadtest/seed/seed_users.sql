INSERT INTO users (id, kakao_id, nickname, language, score, coin)
SELECT ('00000000-0000-4000-8000-'||lpad(g::text,12,'0'))::uuid,
       'load-'||g, 'lt_'||g, 'JAVA', 0, 1000000000
FROM generate_series(1, :n) AS g
ON CONFLICT (id) DO NOTHING;
