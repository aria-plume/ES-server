-- 所有服务实例均升级并验证稳定后，才允许执行第三阶段。
SET NAMES utf8mb4;

DROP PROCEDURE IF EXISTS drop_legacy_room_links;
DELIMITER $$
CREATE PROCEDURE drop_legacy_room_links()
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'game_session'
          AND COLUMN_NAME = 'room_id'
    ) THEN
        ALTER TABLE game_session DROP COLUMN room_id;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'game_player'
          AND COLUMN_NAME = 'room_member_id'
    ) THEN
        ALTER TABLE game_player DROP COLUMN room_member_id;
    END IF;
END$$
DELIMITER ;

CALL drop_legacy_room_links();
DROP PROCEDURE drop_legacy_room_links;

