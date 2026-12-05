-- 仅停写、备份且无CORE_7及后续批次历史时可回退结构；不能删除资格记录后强行回退。
DELIMITER $$
CREATE PROCEDURE rollback_empty_quest014_stay()
BEGIN
 IF EXISTS(SELECT 1 FROM game_engine_state WHERE batch_id IN('CORE_7_QUEST_014','CORE_8_DECK_LIFECYCLE','CORE_9_PUBLIC_SHOP'))
 OR EXISTS(SELECT 1 FROM game_quest_runtime WHERE stay_state_json IS NOT NULL) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='STOP: complete-stay history exists; preserve schema';
 END IF;
 ALTER TABLE game_quest_runtime DROP COLUMN stay_state_json;
END$$
DELIMITER ;
CALL rollback_empty_quest014_stay();
DROP PROCEDURE rollback_empty_quest014_stay;
