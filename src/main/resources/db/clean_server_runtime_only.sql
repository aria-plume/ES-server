-- 服务器安全清理脚本：只清对局运行数据，不清玩家账号，不清任何配置表。
-- 保留：app_user、character_config、map_cell、map_edge、quest_config、item_config、
--      partner_config、boss_config、work_config、quest_point_config、investigation_config 等配置。

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP PROCEDURE IF EXISTS `clean_runtime_table_if_exists`;
DELIMITER //
CREATE PROCEDURE `clean_runtime_table_if_exists`(IN table_name_value VARCHAR(64))
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.TABLES
        WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = table_name_value
    ) THEN
        SET @delete_sql = CONCAT('DELETE FROM `', table_name_value, '`');
        PREPARE delete_stmt FROM @delete_sql;
        EXECUTE delete_stmt;
        DEALLOCATE PREPARE delete_stmt;

        SET @auto_increment_sql = CONCAT('ALTER TABLE `', table_name_value, '` AUTO_INCREMENT = 1');
        PREPARE auto_increment_stmt FROM @auto_increment_sql;
        EXECUTE auto_increment_stmt;
        DEALLOCATE PREPARE auto_increment_stmt;
    END IF;
END//
DELIMITER ;

CALL `clean_runtime_table_if_exists`('game_action_log');
CALL `clean_runtime_table_if_exists`('game_check_log');
CALL `clean_runtime_table_if_exists`('pending_game_check');
CALL `clean_runtime_table_if_exists`('game_event_log');
CALL `clean_runtime_table_if_exists`('game_investigation_card');
CALL `clean_runtime_table_if_exists`('game_boss_pending_effect');
CALL `clean_runtime_table_if_exists`('game_boss_runtime_counter');
CALL `clean_runtime_table_if_exists`('game_boss_runtime_marker');
CALL `clean_runtime_table_if_exists`('game_boss_progress_marker');
CALL `clean_runtime_table_if_exists`('game_boss');
CALL `clean_runtime_table_if_exists`('steal_attempt_record');
CALL `clean_runtime_table_if_exists`('game_map_effect_state');
CALL `clean_runtime_table_if_exists`('player_effect_state');
CALL `clean_runtime_table_if_exists`('player_shop_refresh_credit');
CALL `clean_runtime_table_if_exists`('player_reserved_shop_item');
CALL `clean_runtime_table_if_exists`('pending_turn_start_effect');
CALL `clean_runtime_table_if_exists`('game_player_turn_bonus');
CALL `clean_runtime_table_if_exists`('player_item_discard_turn');
CALL `clean_runtime_table_if_exists`('player_item');
CALL `clean_runtime_table_if_exists`('game_item_card');
CALL `clean_runtime_table_if_exists`('player_partner_offer');
CALL `clean_runtime_table_if_exists`('partner_bond_trigger_log');
CALL `clean_runtime_table_if_exists`('game_partner_card');
CALL `clean_runtime_table_if_exists`('player_partner');
CALL `clean_runtime_table_if_exists`('player_quest_check_progress');
CALL `clean_runtime_table_if_exists`('player_quest');
CALL `clean_runtime_table_if_exists`('player_quest_offer');
CALL `clean_runtime_table_if_exists`('game_quest_discard');
CALL `clean_runtime_table_if_exists`('shop_shelf');
CALL `clean_runtime_table_if_exists`('game_player');
CALL `clean_runtime_table_if_exists`('game_session');
CALL `clean_runtime_table_if_exists`('room_member');
CALL `clean_runtime_table_if_exists`('room');

DROP PROCEDURE IF EXISTS `clean_runtime_table_if_exists`;

SET FOREIGN_KEY_CHECKS = 1;

SELECT 'clean_server_runtime_only done' AS message;
