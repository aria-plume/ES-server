-- 未执行回退脚本。仅适用于从未成功建立任何 V2 对局、全部新表为空的窗口。
-- 有任何新局历史时禁止执行：应停写、保留备份并另行审核兼容回退。
DELIMITER $$
CREATE PROCEDURE rollback_empty_engine_v2()
BEGIN
 DECLARE finished INT DEFAULT 0;
 DECLARE table_value VARCHAR(128);
 DECLARE tables_cursor CURSOR FOR
 SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME IN
 ('game_copy_cell','game_copy_edge','game_copy_character','game_copy_partner','game_copy_partner_attribute',
 'game_copy_partner_skill','game_copy_partner_recruit','game_copy_item','game_copy_quest','game_copy_quest_objective',
 'game_copy_investigation','game_copy_treasure','game_copy_boss','game_copy_work','game_copy_quest_point',
 'game_engine_state','game_player_runtime','game_phase_execution','game_pending_reward','game_extra_turn_qualification',
 'game_runtime_effect','game_quest_deck','game_quest_runtime','game_cell_runtime','game_final_result',
 'game_partner_activation','game_effect_definition');
 DECLARE CONTINUE HANDLER FOR NOT FOUND SET finished=1;
 -- 先回退本批连接结构，避免稍后删除索引时被连接外键中断，留下部分结构。
 IF EXISTS(SELECT 1 FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_player_connection')
 OR EXISTS(SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_player_runtime' AND COLUMN_NAME='connection_grace_until') THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='请先审核并回退CORE_1连接结构';
 END IF;
 OPEN tables_cursor;
 read_loop: LOOP
   FETCH tables_cursor INTO table_value;
   IF finished=1 THEN LEAVE read_loop; END IF;
   SET @row_count=0;
   SET @query=CONCAT('SELECT COUNT(*) INTO @row_count FROM `',table_value,'`');
   PREPARE rollback_count FROM @query; EXECUTE rollback_count; DEALLOCATE PREPARE rollback_count;
   IF @row_count>0 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='V2 tables contain history; rollback refused'; END IF;
 END LOOP;
 CLOSE tables_cursor;
 IF EXISTS(SELECT 1 FROM pending_game_check WHERE source_type='V2_QUEST' OR quest_point_id IS NULL) THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='V2 or nullable-point check history exists; rollback refused';
 END IF;
 DROP TABLE IF EXISTS game_phase_execution;
 DROP TABLE IF EXISTS game_pending_reward;
 DROP TABLE IF EXISTS game_extra_turn_qualification;
 DROP TABLE IF EXISTS game_runtime_effect;
 DROP TABLE IF EXISTS game_quest_deck;
 DROP TABLE IF EXISTS game_quest_runtime;
 DROP TABLE IF EXISTS game_cell_runtime;
 DROP TABLE IF EXISTS game_final_result;
 DROP TABLE IF EXISTS game_partner_activation;
 DROP TABLE IF EXISTS game_effect_definition;
 DROP TABLE IF EXISTS game_player_runtime;
 DROP TABLE IF EXISTS game_engine_state;
 DROP TABLE IF EXISTS game_copy_quest_objective;
 DROP TABLE IF EXISTS game_copy_partner_recruit;
 DROP TABLE IF EXISTS game_copy_partner_skill;
 DROP TABLE IF EXISTS game_copy_partner_attribute;
 DROP TABLE IF EXISTS game_copy_edge;
 DROP TABLE IF EXISTS game_copy_character;
 DROP TABLE IF EXISTS game_copy_partner;
 DROP TABLE IF EXISTS game_copy_item;
 DROP TABLE IF EXISTS game_copy_quest;
 DROP TABLE IF EXISTS game_copy_investigation;
 DROP TABLE IF EXISTS game_copy_treasure;
 DROP TABLE IF EXISTS game_copy_boss;
 DROP TABLE IF EXISTS game_copy_work;
 DROP TABLE IF EXISTS game_copy_quest_point;
 DROP TABLE IF EXISTS game_copy_cell;
 IF EXISTS(SELECT 1 FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_player' AND INDEX_NAME='uk_engine_player_game_id') THEN
   ALTER TABLE game_player DROP INDEX uk_engine_player_game_id;
 END IF;
 IF EXISTS(SELECT 1 FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='player_quest' AND INDEX_NAME='uk_engine_quest_game_id') THEN
   ALTER TABLE player_quest DROP INDEX uk_engine_quest_game_id;
 END IF;
 IF EXISTS(SELECT 1 FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='player_partner' AND INDEX_NAME='uk_engine_partner_game_id') THEN
   ALTER TABLE player_partner DROP INDEX uk_engine_partner_game_id;
 END IF;
 ALTER TABLE pending_game_check MODIFY quest_point_id BIGINT NOT NULL;
END$$
DELIMITER ;
CALL rollback_empty_engine_v2();
DROP PROCEDURE rollback_empty_engine_v2;
