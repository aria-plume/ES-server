-- 增量结构；先运行只读前置检查并备份。不得在应用启动时自动执行，不改任何对局副本。
ALTER TABLE game_player_runtime ADD connection_grace_until DATETIME(6) NULL;
-- 原字段秒精度会舍入租约到期时刻；保留值，只提升精度，不另建离线时间字段。
ALTER TABLE game_player MODIFY disconnected_at DATETIME(6) NULL;

CREATE TABLE game_player_connection (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 game_id BIGINT NOT NULL,
 player_id BIGINT NOT NULL,
 client_instance_id VARCHAR(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
 connection_id VARCHAR(36) NOT NULL,
 last_heartbeat_at DATETIME(6) NOT NULL,
 expires_at DATETIME(6) NOT NULL,
 closed_at DATETIME(6) NULL,
 UNIQUE KEY uk_connection_attempt (game_id,player_id,client_instance_id),
 UNIQUE KEY uk_connection_identity (connection_id),
 KEY idx_connection_player (game_id,player_id,expires_at),
 CONSTRAINT fk_connection_player FOREIGN KEY (game_id,player_id) REFERENCES game_player(game_id,id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 仅给迁移前的运行局一次首次接入宽限；若生产配置不是45秒，审核时同步替换此常量。
-- 已离线玩家仍保留原disconnected_at；此字段不将其恢复在线。
UPDATE game_player_runtime r JOIN game_session s ON s.id=r.game_id
SET r.connection_grace_until=TIMESTAMPADD(SECOND,45,CURRENT_TIMESTAMP(6))
WHERE r.connection_grace_until IS NULL AND s.status='RUNNING';
