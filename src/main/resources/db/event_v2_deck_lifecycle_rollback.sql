-- 只允许停写备份、从未生成CORE_8或循环历史的环境回退；优先保留兼容增量。
DELIMITER $$
CREATE PROCEDURE rollback_empty_deck_lifecycle()
BEGIN
 IF EXISTS(SELECT 1 FROM game_engine_state WHERE batch_id IN('CORE_8_DECK_LIFECYCLE','CORE_9_PUBLIC_SHOP'))
 OR EXISTS(SELECT 1 FROM game_item_card WHERE deck_position IS NOT NULL)
 OR EXISTS(SELECT 1 FROM game_partner_card WHERE deck_position IS NOT NULL)
 OR EXISTS(SELECT 1 FROM game_investigation_card WHERE deck_position IS NOT NULL)
 OR EXISTS(SELECT 1 FROM game_quest_deck WHERE player_quest_id IS NOT NULL OR owner_player_id IS NOT NULL OR deck_position IS NULL)
 OR EXISTS(SELECT 1 FROM game_pending_reward WHERE draw_summary_json IS NOT NULL)
 OR EXISTS(SELECT 1 FROM game_quest_discard WHERE quest_card_id IS NOT NULL OR player_quest_id IS NOT NULL)
 OR EXISTS(SELECT 1 FROM player_quest GROUP BY game_id,player_id,quest_id HAVING COUNT(*)>1)
 OR EXISTS(SELECT 1 FROM player_partner GROUP BY game_id,player_id,partner_id HAVING COUNT(*)>1)
 OR EXISTS(SELECT 1 FROM game_quest_discard GROUP BY game_id,quest_id HAVING COUNT(*)>1) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='STOP: deck lifecycle history exists; preserve schema';
 END IF;
 ALTER TABLE player_quest ADD UNIQUE KEY uk_player_quest(game_id,player_id,quest_id);
 ALTER TABLE player_partner ADD UNIQUE KEY uk_player_partner_once(game_id,player_id,partner_id);
 ALTER TABLE game_quest_discard ADD UNIQUE KEY uk_game_quest_discard(game_id,quest_id);
 ALTER TABLE player_quest DROP INDEX uk_quest_active_instance,DROP INDEX idx_quest_instance_history,DROP COLUMN active_quest_id;
 ALTER TABLE player_partner DROP INDEX uk_partner_active_instance,DROP INDEX idx_partner_instance_history,DROP COLUMN active_partner_id;
 ALTER TABLE game_quest_discard DROP INDEX idx_quest_discard_history,DROP COLUMN quest_card_id,DROP COLUMN player_quest_id;
 ALTER TABLE game_pending_reward DROP COLUMN draw_summary_json;
 ALTER TABLE game_item_card DROP INDEX uk_item_deck_order,DROP COLUMN deck_position;
 ALTER TABLE game_partner_card DROP INDEX uk_partner_deck_order,DROP COLUMN deck_position;
 ALTER TABLE game_investigation_card DROP INDEX uk_treasure_deck_order,DROP COLUMN deck_position;
 ALTER TABLE game_quest_deck DROP INDEX uk_quest_deck_order,DROP INDEX uk_quest_deck_holder,DROP COLUMN owner_player_id,DROP COLUMN player_quest_id,MODIFY deck_position INT NOT NULL;
END$$
DELIMITER ;
CALL rollback_empty_deck_lifecycle();
DROP PROCEDURE rollback_empty_deck_lifecycle;
