-- 仅在停写、备份且新连接表完全没有记录时允许结构回退。
-- 有任何连接历史时拒绝删除；需保留数据另行审核兼容方案。禁止边报错边继续。
DELIMITER $$
CREATE PROCEDURE rollback_empty_core1_connections()
BEGIN
 IF EXISTS(SELECT 1 FROM game_player_connection LIMIT 1) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='连接历史非空，禁止自动回退';
 END IF;
 IF EXISTS(SELECT 1 FROM game_event_log WHERE action_type='CONNECTION_STATE_CHANGED' AND event_type IN('PLAYER_CONNECTED','PLAYER_DISCONNECTED') LIMIT 1) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='连接事件历史非空，禁止自动回退';
 END IF;
 DROP TABLE game_player_connection;
 ALTER TABLE game_player_runtime DROP COLUMN connection_grace_until;
 ALTER TABLE game_player MODIFY disconnected_at DATETIME NULL;
END$$
DELIMITER ;
CALL rollback_empty_core1_connections();
DROP PROCEDURE rollback_empty_core1_connections;
