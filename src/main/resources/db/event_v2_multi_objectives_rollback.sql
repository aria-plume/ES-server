-- 停写并备份后人工运行；不得删除已有049目标或进度来强行回退。
DELIMITER $$
CREATE PROCEDURE rollback_empty_multi_objectives()
BEGIN
 IF EXISTS(SELECT 1 FROM game_engine_state WHERE batch_id IN('CORE_6_QUEST_049','CORE_7_QUEST_014','CORE_8_DECK_LIFECYCLE','CORE_9_PUBLIC_SHOP'))
 OR EXISTS(SELECT 1 FROM game_copy_quest_objective WHERE source_id IS NULL) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='STOP: multi-objective history exists; preserve schema';
 END IF;
 ALTER TABLE game_copy_quest_objective DROP INDEX uk_copy_quest_objective_logical;
 ALTER TABLE game_copy_quest_objective MODIFY source_id BIGINT NOT NULL;
END$$
DELIMITER ;
CALL rollback_empty_multi_objectives();
DROP PROCEDURE rollback_empty_multi_objectives;
