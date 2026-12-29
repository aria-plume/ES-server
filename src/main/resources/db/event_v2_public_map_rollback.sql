-- 仅停写并回退应用后评估。新局不生成副本，缺任一历史映射即拒绝回退，禁止补造副本。
DELIMITER $$
CREATE PROCEDURE rollback_public_map_runtime()
BEGIN
 IF (SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_cell_runtime'
     AND ((CONSTRAINT_NAME='fk_cell_runtime_game' AND COLUMN_NAME='game_id' AND REFERENCED_TABLE_NAME='game_session' AND REFERENCED_COLUMN_NAME='id')
       OR (CONSTRAINT_NAME='fk_cell_runtime_public_cell' AND COLUMN_NAME='cell_id' AND REFERENCED_TABLE_NAME='map_cell' AND REFERENCED_COLUMN_NAME='id')))<>2
 OR (SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_cell_runtime' AND REFERENCED_TABLE_NAME IS NOT NULL)<>2 THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='STOP: unexpected public map runtime constraints';
 END IF;
 IF EXISTS(SELECT 1 FROM game_cell_runtime r LEFT JOIN game_copy_cell c ON c.game_id=r.game_id AND c.source_id=r.cell_id WHERE c.id IS NULL) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='STOP: public map runtime history exists; preserve schema';
 END IF;
 ALTER TABLE game_cell_runtime DROP FOREIGN KEY fk_cell_runtime_game,DROP FOREIGN KEY fk_cell_runtime_public_cell,
  ADD CONSTRAINT fk_cell_runtime_copy FOREIGN KEY(game_id,cell_id) REFERENCES game_copy_cell(game_id,source_id) ON DELETE RESTRICT;
END$$
DELIMITER ;
CALL rollback_public_map_runtime();
DROP PROCEDURE rollback_public_map_runtime;
