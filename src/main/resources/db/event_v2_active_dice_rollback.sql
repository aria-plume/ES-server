-- 首选回退程序但保留兼容增量列；有CORE_4至CORE_7副本时更旧程序不兼容，禁止直接降级。
-- 以下结构回退仅允许停写、备份后且从未创建CORE_4至CORE_7或通用待判定的环境。
DELIMITER $$
CREATE PROCEDURE rollback_event_v2_active_dice()
BEGIN
 IF EXISTS(SELECT 1 FROM game_engine_state WHERE batch_id IN('CORE_4_ACTIVE_DICE_SWEETIE','CORE_5_QUESTS_038_042','CORE_6_QUEST_049','CORE_7_QUEST_014','CORE_8_DECK_LIFECYCLE','CORE_9_PUBLIC_SHOP'))
    OR EXISTS(SELECT 1 FROM pending_game_check WHERE business_type IS NOT NULL OR player_quest_id IS NULL OR quest_id IS NULL)
    OR EXISTS(SELECT 1 FROM game_player_runtime WHERE sweetie_chain_check_id IS NOT NULL) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='STOP: active-dice history exists; preserve schema and restore an audited backup instead';
 END IF;
 ALTER TABLE pending_game_check DROP business_type,DROP business_source_id,DROP preparation_json,DROP personal_turn_no,DROP authorization_round,DROP free_reroll_used,DROP paid_reroll_used;
 ALTER TABLE pending_game_check MODIFY player_quest_id BIGINT NOT NULL,MODIFY quest_id BIGINT NOT NULL;
 ALTER TABLE game_player_runtime DROP sweetie_chain_check_id,DROP sweetie_chain_personal_turn;
END$$
DELIMITER ;
CALL rollback_event_v2_active_dice();
DROP PROCEDURE rollback_event_v2_active_dice;
