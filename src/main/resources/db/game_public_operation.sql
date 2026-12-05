-- 停写并备份后单次执行；独立公共展示源，不导入配置、不重建旧局。
ALTER TABLE game_session ADD COLUMN public_operation_seq BIGINT NOT NULL DEFAULT 0;
CREATE TABLE game_public_operation (
 game_id BIGINT NOT NULL,
 operation_seq BIGINT NOT NULL,
 operation_id VARCHAR(36) NOT NULL,
 flow_id VARCHAR(36) NULL,
 actor_player_id BIGINT NULL,
 operation_type VARCHAR(48) NOT NULL,
 origin VARCHAR(16) NOT NULL,
 dedup_key VARCHAR(160) NULL,
 request_hash CHAR(64) NULL,
 payload_json JSON NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY(game_id,operation_seq),
 UNIQUE KEY uk_public_request(game_id,actor_player_id,dedup_key),
 KEY idx_public_flow(game_id,flow_id,operation_seq),
 CONSTRAINT fk_public_operation_game FOREIGN KEY(game_id) REFERENCES game_session(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE game_public_state (
 game_id BIGINT NOT NULL,
 operation_seq BIGINT NOT NULL DEFAULT 0,
 state_json JSON NOT NULL,
 PRIMARY KEY(game_id),
 CONSTRAINT fk_public_state_game FOREIGN KEY(game_id) REFERENCES game_session(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
