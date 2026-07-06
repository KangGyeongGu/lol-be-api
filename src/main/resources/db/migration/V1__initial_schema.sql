-- =============================================================
-- V1: 전체 스키마
-- =============================================================

CREATE TABLE users (
                       id             UUID             PRIMARY KEY DEFAULT gen_random_uuid(),
                       kakao_id       VARCHAR(255)     NOT NULL,
                       nickname       VARCHAR(20)      NOT NULL,
                       language       VARCHAR(20)      NOT NULL CHECK (language IN ('JAVA', 'PYTHON', 'CPP', 'JAVASCRIPT')),
                       score          INTEGER          NOT NULL DEFAULT 0,
                       coin           INTEGER          NOT NULL DEFAULT 3000 CHECK (coin >= 0),
                       active_game_id UUID,
                       created_at     TIMESTAMPTZ      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                       updated_at     TIMESTAMPTZ      NOT NULL DEFAULT CURRENT_TIMESTAMP,

                       CONSTRAINT uq_users_kakao_id UNIQUE (kakao_id),
                       CONSTRAINT uq_users_nickname UNIQUE (nickname)
);

CREATE TABLE room (
                      id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                      room_name    VARCHAR(30) NOT NULL,
                      game_type    VARCHAR(20) NOT NULL CHECK (game_type IN ('NORMAL', 'RANKED')),
                      language     VARCHAR(20) NOT NULL CHECK (language IN ('JAVA', 'PYTHON', 'CPP', 'JAVASCRIPT')),
                      max_players  INT         NOT NULL CHECK (max_players BETWEEN 2 AND 6),
                      host_user_id UUID        NOT NULL,
                      created_at   TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                      updated_at   TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                      CONSTRAINT fk_room_host FOREIGN KEY (host_user_id) REFERENCES users(id)
);

CREATE TABLE room_player (
                             id                 UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                             room_id            UUID        NOT NULL,
                             user_id            UUID        NOT NULL,
                             participant_status VARCHAR(20) NOT NULL DEFAULT 'UNREADY'
                                 CHECK (participant_status IN ('READY', 'UNREADY', 'DISCONNECTED')),
                             joined_at          TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                             left_at            TIMESTAMPTZ,
                             disconnected_at    TIMESTAMPTZ,

                             CONSTRAINT fk_room_player_room FOREIGN KEY (room_id) REFERENCES room(id),
                             CONSTRAINT fk_room_player_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE UNIQUE INDEX uq_room_player_active ON room_player (room_id, user_id) WHERE left_at IS NULL;

CREATE TABLE room_kick (
                           id                UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                           room_id           UUID        NOT NULL,
                           user_id           UUID        NOT NULL,
                           kicked_by_user_id UUID        NOT NULL,
                           kicked_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                           CONSTRAINT uq_room_kick           UNIQUE (room_id, user_id),
                           CONSTRAINT fk_room_kick_room      FOREIGN KEY (room_id)           REFERENCES room(id),
                           CONSTRAINT fk_room_kick_user      FOREIGN KEY (user_id)           REFERENCES users(id),
                           CONSTRAINT fk_room_kick_kicked_by FOREIGN KEY (kicked_by_user_id) REFERENCES users(id)
);

CREATE TABLE room_host_history (
                                   id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                                   room_id      UUID        NOT NULL,
                                   from_user_id UUID,
                                   to_user_id   UUID        NOT NULL,
                                   reason       VARCHAR(20) NOT NULL CHECK (reason IN ('INITIAL', 'LEAVE', 'SYSTEM', 'MANUAL')),
                                   changed_at   TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                   CONSTRAINT fk_room_host_history_room      FOREIGN KEY (room_id)      REFERENCES room(id),
                                   CONSTRAINT fk_room_host_history_from_user FOREIGN KEY (from_user_id) REFERENCES users(id),
                                   CONSTRAINT fk_room_host_history_to_user   FOREIGN KEY (to_user_id)   REFERENCES users(id)
);

CREATE TABLE algorithm (
                           id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                           name            VARCHAR(100) NOT NULL,
                           description     TEXT,
                           time_limit_ms   INTEGER      NOT NULL DEFAULT 2000   CHECK (time_limit_ms > 0),
                           memory_limit_kb INTEGER      NOT NULL DEFAULT 262144 CHECK (memory_limit_kb > 0),
                           is_active       BOOLEAN      NOT NULL DEFAULT true,
                           created_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
                           updated_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

                           CONSTRAINT uq_algorithm_name UNIQUE (name)
);

CREATE TABLE item (
                      id           UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                      name         VARCHAR(100) NOT NULL,
                      description  TEXT,
                      icon_key     VARCHAR(100),
                      duration_sec INTEGER      NOT NULL CHECK (duration_sec > 0),
                      price        INTEGER      NOT NULL,
                      is_active    BOOLEAN      NOT NULL DEFAULT true,
                      created_at   TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
                      updated_at   TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

                      CONSTRAINT uq_item_name UNIQUE (name)
);

CREATE TABLE spell (
                       id           UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                       name         VARCHAR(100) NOT NULL,
                       description  TEXT,
                       icon_key     VARCHAR(100),
                       duration_sec INTEGER      NOT NULL CHECK (duration_sec > 0),
                       price        INTEGER      NOT NULL,
                       is_active    BOOLEAN      NOT NULL DEFAULT true,
                       created_at   TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
                       updated_at   TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

                       CONSTRAINT uq_spell_name UNIQUE (name)
);

CREATE TABLE game (
                      id                     UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                      room_id                UUID        NOT NULL,
                      game_type              VARCHAR(20) NOT NULL CHECK (game_type IN ('NORMAL', 'RANKED')),
                      stage                  VARCHAR(20) NOT NULL DEFAULT 'LOBBY'
                          CHECK (stage IN ('LOBBY', 'BAN', 'PICK', 'SHOP', 'PLAY', 'FINISHED')),
                      stage_started_at       TIMESTAMPTZ,
                      stage_deadline_at      TIMESTAMPTZ,
                      started_at             TIMESTAMPTZ,
                      finished_at            TIMESTAMPTZ,
                      final_banned_algorithm_id UUID,
                      final_picked_algorithm_id UUID,
                      created_at                TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                      CONSTRAINT uq_game_room_id                UNIQUE (room_id),
                      CONSTRAINT fk_game_room                   FOREIGN KEY (room_id)                   REFERENCES room(id),
                      CONSTRAINT fk_game_final_banned_algorithm FOREIGN KEY (final_banned_algorithm_id) REFERENCES algorithm(id),
                      CONSTRAINT fk_game_final_picked_algorithm FOREIGN KEY (final_picked_algorithm_id) REFERENCES algorithm(id)
);

CREATE TABLE game_player (
                             id                UUID             PRIMARY KEY DEFAULT gen_random_uuid(),
                             game_id           UUID             NOT NULL,
                             user_id           UUID             NOT NULL,
                             player_id         UUID             NOT NULL,
                             connection_status VARCHAR(20)      NOT NULL DEFAULT 'CONNECTED'
                                 CHECK (connection_status IN ('CONNECTED', 'DISCONNECTED', 'LEFT')),
                             score_before      INT              NOT NULL DEFAULT 0,
                             score_after       INT,
                             score_delta       INT,
                             coin_before       INTEGER,
                             final_score_value INT,
                             rank_in_game      INT,
                             solved            BOOLEAN,
                             result            VARCHAR(10)      CHECK (result IN ('WIN', 'LOSE', 'DRAW')),
                             coin_delta        INT              CHECK (coin_delta >= 0),
                             joined_at         TIMESTAMPTZ      NOT NULL DEFAULT CURRENT_TIMESTAMP,
                             left_at           TIMESTAMPTZ,
                             disconnected_at   TIMESTAMPTZ,

                             CONSTRAINT uq_game_player      UNIQUE (game_id, user_id),
                             CONSTRAINT fk_game_player_game        FOREIGN KEY (game_id)   REFERENCES game(id),
                             CONSTRAINT fk_game_player_user        FOREIGN KEY (user_id)   REFERENCES users(id),
                             CONSTRAINT fk_game_player_room_player FOREIGN KEY (player_id) REFERENCES room_player(id)
);

CREATE TABLE game_ban (
                          id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                          game_id      UUID        NOT NULL,
                          user_id      UUID        NOT NULL,
                          algorithm_id UUID        NOT NULL,
                          created_at   TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                          CONSTRAINT uq_game_ban           UNIQUE (game_id, user_id),
                          CONSTRAINT fk_game_ban_game      FOREIGN KEY (game_id)      REFERENCES game(id),
                          CONSTRAINT fk_game_ban_user      FOREIGN KEY (user_id)      REFERENCES users(id),
                          CONSTRAINT fk_game_ban_algorithm FOREIGN KEY (algorithm_id) REFERENCES algorithm(id)
);

CREATE TABLE game_pick (
                           id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                           game_id      UUID        NOT NULL,
                           user_id      UUID        NOT NULL,
                           algorithm_id UUID        NOT NULL,
                           created_at   TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                           CONSTRAINT uq_game_pick           UNIQUE (game_id, user_id),
                           CONSTRAINT fk_game_pick_game      FOREIGN KEY (game_id)      REFERENCES game(id),
                           CONSTRAINT fk_game_pick_user      FOREIGN KEY (user_id)      REFERENCES users(id),
                           CONSTRAINT fk_game_pick_algorithm FOREIGN KEY (algorithm_id) REFERENCES algorithm(id)
);

CREATE TABLE game_item_purchase (
                                    id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                                    game_id      UUID        NOT NULL,
                                    user_id      UUID        NOT NULL,
                                    item_id      UUID        NOT NULL,
                                    quantity     INTEGER     NOT NULL CHECK (quantity >= 1),
                                    unit_price   INTEGER     NOT NULL,
                                    total_price  INTEGER     NOT NULL,
                                    purchased_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                    CONSTRAINT fk_game_item_purchase_game FOREIGN KEY (game_id) REFERENCES game(id),
                                    CONSTRAINT fk_game_item_purchase_user FOREIGN KEY (user_id) REFERENCES users(id),
                                    CONSTRAINT fk_game_item_purchase_item FOREIGN KEY (item_id) REFERENCES item(id)
);

CREATE TABLE game_spell_purchase (
                                     id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                                     game_id      UUID        NOT NULL,
                                     user_id      UUID        NOT NULL,
                                     spell_id     UUID        NOT NULL,
                                     quantity     INTEGER     NOT NULL CHECK (quantity >= 1),
                                     unit_price   INTEGER     NOT NULL,
                                     total_price  INTEGER     NOT NULL,
                                     purchased_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                     CONSTRAINT fk_game_spell_purchase_game  FOREIGN KEY (game_id)  REFERENCES game(id),
                                     CONSTRAINT fk_game_spell_purchase_user  FOREIGN KEY (user_id)  REFERENCES users(id),
                                     CONSTRAINT fk_game_spell_purchase_spell FOREIGN KEY (spell_id) REFERENCES spell(id)
);

CREATE TABLE submission (
                            id                   UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                            game_id              UUID        NOT NULL,
                            user_id              UUID        NOT NULL,
                            language             VARCHAR(20) NOT NULL CHECK (language IN ('JAVA', 'PYTHON', 'CPP', 'JAVASCRIPT')),
                            source_code          TEXT        NOT NULL,
                            submitted_at         TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            submitted_elapsed_ms INTEGER     NOT NULL CHECK (submitted_elapsed_ms >= 0),
                            exec_time_ms         INTEGER     NOT NULL CHECK (exec_time_ms >= 0),
                            memory_kb            INTEGER     NOT NULL CHECK (memory_kb >= 0),
                            judge_status         VARCHAR(10) NOT NULL CHECK (judge_status IN ('AC', 'WA', 'TLE', 'MLE', 'CE', 'RE')),
                            judge_detail_json    JSONB,
                            score_value          INTEGER,

                            CONSTRAINT fk_submission_game FOREIGN KEY (game_id) REFERENCES game(id),
                            CONSTRAINT fk_submission_user FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE item_usage (
                            id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                            game_id      UUID        NOT NULL,
                            from_user_id UUID        NOT NULL,
                            to_user_id   UUID        NOT NULL,
                            item_id      UUID        NOT NULL,
                            used_at      TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                            CONSTRAINT fk_item_usage_game      FOREIGN KEY (game_id)      REFERENCES game(id),
                            CONSTRAINT fk_item_usage_from_user FOREIGN KEY (from_user_id) REFERENCES users(id),
                            CONSTRAINT fk_item_usage_to_user   FOREIGN KEY (to_user_id)   REFERENCES users(id),
                            CONSTRAINT fk_item_usage_item      FOREIGN KEY (item_id)      REFERENCES item(id)
);

CREATE TABLE spell_usage (
                             id       UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                             game_id  UUID        NOT NULL,
                             user_id  UUID        NOT NULL,
                             spell_id UUID        NOT NULL,
                             used_at  TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                             CONSTRAINT fk_spell_usage_game  FOREIGN KEY (game_id)  REFERENCES game(id),
                             CONSTRAINT fk_spell_usage_user  FOREIGN KEY (user_id)  REFERENCES users(id),
                             CONSTRAINT fk_spell_usage_spell FOREIGN KEY (spell_id) REFERENCES spell(id)
);

ALTER TABLE users
    ADD CONSTRAINT fk_users_active_game FOREIGN KEY (active_game_id) REFERENCES game(id);