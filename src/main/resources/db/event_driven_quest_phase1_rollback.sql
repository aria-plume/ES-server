-- 仅回退本阶段新增结构。执行前必须先备份；不会自动恢复已由新框架推进的业务数据。
DROP TABLE IF EXISTS `quest_event_consumption`;
DROP TABLE IF EXISTS `player_quest_objective_progress`;
DROP TABLE IF EXISTS `quest_event_objective_config`;
DROP TABLE IF EXISTS `game_request_dedup`;
ALTER TABLE `game_event_log`
    DROP INDEX `idx_game_event_operation`,
    DROP COLUMN `origin`,
    DROP COLUMN `event_sequence`,
    DROP COLUMN `change_amount`,
    DROP COLUMN `change_type`,
    DROP COLUMN `result_type`,
    DROP COLUMN `object_code`,
    DROP COLUMN `object_id`,
    DROP COLUMN `object_type`,
    DROP COLUMN `action_type`,
    DROP COLUMN `actor_user_id`,
    DROP COLUMN `operation_id`;
