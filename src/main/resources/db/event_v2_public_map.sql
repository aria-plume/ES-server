-- 增量结构迁移，仅解除运行格子对地图副本的依赖；不写任何配置或运行记录。
-- MySQL 8/InnoDB；DDL 自动提交，必须先备份、停写并执行只读预检。
DELIMITER $$
CREATE PROCEDURE migrate_public_map_runtime()
BEGIN
 IF COALESCE((SELECT ENGINE FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_cell_runtime'),'')<>'InnoDB'
 OR (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_cell_runtime')<>3
 OR (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_cell_runtime' AND COLUMN_NAME IN('game_id','cell_id') AND COLUMN_TYPE='bigint' AND IS_NULLABLE='NO')<>2
 OR (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_cell_runtime'
     AND COLUMN_NAME IN('game_id','cell_id','investigation_available') AND IS_NULLABLE='NO')<>3
 OR COALESCE((SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY ORDINAL_POSITION) FROM information_schema.KEY_COLUMN_USAGE
     WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_cell_runtime' AND CONSTRAINT_NAME='PRIMARY'),'')<>'game_id,cell_id'
 OR (SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_cell_runtime'
     AND REFERENCED_TABLE_NAME IS NOT NULL)<>2
 OR (SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='game_cell_runtime'
     AND CONSTRAINT_NAME='fk_cell_runtime_copy' AND REFERENCED_TABLE_NAME='game_copy_cell'
     AND ((COLUMN_NAME='game_id' AND REFERENCED_COLUMN_NAME='game_id') OR (COLUMN_NAME='cell_id' AND REFERENCED_COLUMN_NAME='source_id')))<>2 THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='STOP: unexpected game_cell_runtime structure; inspect preflight';
 END IF;
 IF EXISTS(SELECT 1 FROM game_cell_runtime r LEFT JOIN game_session s ON s.id=r.game_id LEFT JOIN map_cell c ON c.id=r.cell_id
     WHERE s.id IS NULL OR c.id IS NULL OR s.map_config_id IS NULL OR s.map_config_id<>c.map_id)
 OR EXISTS(SELECT 1 FROM game_engine_state WHERE batch_id='CORE_10_PUBLIC_MAP') THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='STOP: orphan, cross-map or experimental game requires manual review';
 END IF;
 ALTER TABLE game_cell_runtime DROP FOREIGN KEY fk_cell_runtime_copy,
  ADD CONSTRAINT fk_cell_runtime_game FOREIGN KEY(game_id) REFERENCES game_session(id) ON DELETE RESTRICT,
  ADD CONSTRAINT fk_cell_runtime_public_cell FOREIGN KEY(cell_id) REFERENCES map_cell(id) ON DELETE RESTRICT;
END$$
DELIMITER ;
CALL migrate_public_map_runtime();
DROP PROCEDURE migrate_public_map_runtime;
