-- 仅用于第一阶段后、部署新代码前的回滚。
-- 新代码已创建 room_id/room_member_id 为空的数据后，不得直接执行本脚本。
SET NAMES utf8mb4;

DROP PROCEDURE IF EXISTS rollback_room_game_decoupling_phase1;
DELIMITER $$
CREATE PROCEDURE rollback_room_game_decoupling_phase1()
BEGIN
    DECLARE null_session_room_count INT DEFAULT 0;
    DECLARE null_player_member_count INT DEFAULT 0;

    SELECT COUNT(*) INTO null_session_room_count
    FROM game_session
    WHERE room_id IS NULL;
    SELECT COUNT(*) INTO null_player_member_count
    FROM game_player
    WHERE room_member_id IS NULL;

    IF null_session_room_count > 0 OR null_player_member_count > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = '旧关联字段已有 NULL，不能直接恢复旧版外键';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.KEY_COLUMN_USAGE
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'game_session'
          AND COLUMN_NAME = 'room_id'
          AND REFERENCED_TABLE_NAME = 'room'
    ) THEN
        ALTER TABLE game_session
            ADD CONSTRAINT fk_game_session_room
            FOREIGN KEY (room_id) REFERENCES room(id)
            ON DELETE RESTRICT ON UPDATE CASCADE;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.KEY_COLUMN_USAGE
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'game_player'
          AND COLUMN_NAME = 'room_member_id'
          AND REFERENCED_TABLE_NAME = 'room_member'
    ) THEN
        ALTER TABLE game_player
            ADD CONSTRAINT fk_game_player_room_member
            FOREIGN KEY (room_member_id) REFERENCES room_member(id)
            ON DELETE RESTRICT ON UPDATE CASCADE;
    END IF;

    ALTER TABLE game_session MODIFY COLUMN room_id BIGINT NOT NULL;
    ALTER TABLE game_player MODIFY COLUMN room_member_id BIGINT NOT NULL;

    IF EXISTS (
        SELECT 1 FROM information_schema.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE()
          AND TABLE_NAME = 'room_member'
          AND INDEX_NAME = 'uk_room_member_character'
    ) THEN
        ALTER TABLE room_member DROP INDEX uk_room_member_character;
    END IF;
END$$
DELIMITER ;

CALL rollback_room_game_decoupling_phase1();
DROP PROCEDURE rollback_room_game_decoupling_phase1;

