-- 服务端选角截止时间：持久化后可在重启及多实例环境中安全恢复处理。
SET NAMES utf8mb4;

DROP PROCEDURE IF EXISTS ensure_room_character_selection_deadline;
DELIMITER $$
CREATE PROCEDURE ensure_room_character_selection_deadline()
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'room'
          AND COLUMN_NAME = 'character_selection_deadline'
    ) THEN
        ALTER TABLE room
            ADD COLUMN character_selection_deadline DATETIME(6) NULL
            AFTER current_game_id;
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'room'
          AND INDEX_NAME = 'idx_room_character_selection_deadline'
    ) THEN
        ALTER TABLE room
            ADD INDEX idx_room_character_selection_deadline
                (status, character_selection_deadline);
    END IF;
END$$
DELIMITER ;

CALL ensure_room_character_selection_deadline();
DROP PROCEDURE ensure_room_character_selection_deadline;

-- 兼容迁移时已经处于选角阶段的房间：部署后立即交给扫描器处理。
UPDATE room
SET character_selection_deadline = CURRENT_TIMESTAMP(6)
WHERE status = 'CHARACTER_SELECTING'
  AND current_game_id IS NULL
  AND character_selection_deadline IS NULL;

SELECT id, status, current_game_id, character_selection_deadline
FROM room
WHERE status = 'CHARACTER_SELECTING'
ORDER BY id;
