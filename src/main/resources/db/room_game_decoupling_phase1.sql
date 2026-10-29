-- 房间与对局解耦第一阶段：兼容迁移，不删除旧字段和历史数据。
SET NAMES utf8mb4;

SELECT 'before_counts' AS section_name;
SELECT 'room' AS table_name, COUNT(*) AS row_count FROM room
UNION ALL SELECT 'room_member', COUNT(*) FROM room_member
UNION ALL SELECT 'game_session', COUNT(*) FROM game_session
UNION ALL SELECT 'game_player', COUNT(*) FROM game_player
UNION ALL SELECT 'game_action_log', COUNT(*) FROM game_action_log
UNION ALL SELECT 'game_check_log', COUNT(*) FROM game_check_log
UNION ALL SELECT 'game_event_log', COUNT(*) FROM game_event_log;

SELECT 'legacy_room_preview' AS section_name;
SELECT id, room_name, status, current_game_id
FROM room
WHERE status IN ('FINISHED', 'CLOSED')
ORDER BY id;

SELECT 'game_player_duplicate_preview' AS section_name;
SELECT game_id, user_id, COUNT(*) AS duplicate_count
FROM game_player
GROUP BY game_id, user_id
HAVING COUNT(*) > 1;

SELECT 'room_character_duplicate_preview' AS section_name;
SELECT room_id, selected_character_id, COUNT(*) AS duplicate_count
FROM room_member
WHERE selected_character_id IS NOT NULL
GROUP BY room_id, selected_character_id
HAVING COUNT(*) > 1;

DROP PROCEDURE IF EXISTS migrate_room_game_decoupling_phase1;
DELIMITER $$
CREATE PROCEDURE migrate_room_game_decoupling_phase1()
BEGIN
    DECLARE duplicate_game_players INT DEFAULT 0;
    DECLARE duplicate_room_characters INT DEFAULT 0;
    DECLARE constraint_name_value VARCHAR(128);

    SELECT COUNT(*) INTO duplicate_game_players
    FROM (
        SELECT game_id, user_id
        FROM game_player
        GROUP BY game_id, user_id
        HAVING COUNT(*) > 1
    ) duplicates;
    IF duplicate_game_players > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'game_player 存在重复 (game_id,user_id)，迁移已停止';
    END IF;

    SELECT COUNT(*) INTO duplicate_room_characters
    FROM (
        SELECT room_id, selected_character_id
        FROM room_member
        WHERE selected_character_id IS NOT NULL
        GROUP BY room_id, selected_character_id
        HAVING COUNT(*) > 1
    ) duplicates;
    IF duplicate_room_characters > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'room_member 存在重复角色占用，迁移已停止';
    END IF;

    SET constraint_name_value = NULL;
    SELECT CONSTRAINT_NAME INTO constraint_name_value
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'game_session'
      AND COLUMN_NAME = 'room_id'
      AND REFERENCED_TABLE_NAME = 'room'
    LIMIT 1;
    IF constraint_name_value IS NOT NULL THEN
        SET @sql_text = CONCAT('ALTER TABLE game_session DROP FOREIGN KEY `', constraint_name_value, '`');
        PREPARE statement_handle FROM @sql_text;
        EXECUTE statement_handle;
        DEALLOCATE PREPARE statement_handle;
    END IF;

    SET constraint_name_value = NULL;
    SELECT CONSTRAINT_NAME INTO constraint_name_value
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'game_player'
      AND COLUMN_NAME = 'room_member_id'
      AND REFERENCED_TABLE_NAME = 'room_member'
    LIMIT 1;
    IF constraint_name_value IS NOT NULL THEN
        SET @sql_text = CONCAT('ALTER TABLE game_player DROP FOREIGN KEY `', constraint_name_value, '`');
        PREPARE statement_handle FROM @sql_text;
        EXECUTE statement_handle;
        DEALLOCATE PREPARE statement_handle;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'game_session'
          AND COLUMN_NAME = 'room_id'
          AND IS_NULLABLE = 'NO'
    ) THEN
        ALTER TABLE game_session MODIFY COLUMN room_id BIGINT NULL;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'game_player'
          AND COLUMN_NAME = 'room_member_id'
          AND IS_NULLABLE = 'NO'
    ) THEN
        ALTER TABLE game_player MODIFY COLUMN room_member_id BIGINT NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'game_player'
          AND INDEX_NAME = 'uk_game_player_user'
    ) THEN
        ALTER TABLE game_player
            ADD CONSTRAINT uk_game_player_user UNIQUE (game_id, user_id);
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'room_member'
          AND INDEX_NAME = 'uk_room_member_character'
    ) THEN
        ALTER TABLE room_member
            ADD CONSTRAINT uk_room_member_character UNIQUE (room_id, selected_character_id);
    END IF;
END$$
DELIMITER ;

CALL migrate_room_game_decoupling_phase1();
DROP PROCEDURE migrate_room_game_decoupling_phase1;

-- 旧 FINISHED 房间恢复为可复用大厅；CLOSED 仅预览，不在迁移中自动删除。
UPDATE room_member rm
INNER JOIN room r ON r.id = rm.room_id
SET rm.ready_status = 'NOT_READY',
    rm.selected_character_id = NULL
WHERE r.status = 'FINISHED'
  AND rm.left_at IS NULL;

UPDATE room
SET status = 'WAITING',
    current_game_id = NULL
WHERE status = 'FINISHED';

SELECT 'after_counts' AS section_name;
SELECT 'room' AS table_name, COUNT(*) AS row_count FROM room
UNION ALL SELECT 'room_member', COUNT(*) FROM room_member
UNION ALL SELECT 'game_session', COUNT(*) FROM game_session
UNION ALL SELECT 'game_player', COUNT(*) FROM game_player
UNION ALL SELECT 'game_action_log', COUNT(*) FROM game_action_log
UNION ALL SELECT 'game_check_log', COUNT(*) FROM game_check_log
UNION ALL SELECT 'game_event_log', COUNT(*) FROM game_event_log;

