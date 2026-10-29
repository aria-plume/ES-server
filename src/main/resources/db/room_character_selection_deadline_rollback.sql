-- 仅在回滚到不读取该字段的旧程序后执行。
SET NAMES utf8mb4;

DROP PROCEDURE IF EXISTS rollback_room_character_selection_deadline;
DELIMITER $$
CREATE PROCEDURE rollback_room_character_selection_deadline()
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'room'
          AND INDEX_NAME = 'idx_room_character_selection_deadline'
    ) THEN
        ALTER TABLE room DROP INDEX idx_room_character_selection_deadline;
    END IF;

    IF EXISTS (
        SELECT 1
        FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'room'
          AND COLUMN_NAME = 'character_selection_deadline'
    ) THEN
        ALTER TABLE room DROP COLUMN character_selection_deadline;
    END IF;
END$$
DELIMITER ;

CALL rollback_room_character_selection_deadline();
DROP PROCEDURE rollback_room_character_selection_deadline;
