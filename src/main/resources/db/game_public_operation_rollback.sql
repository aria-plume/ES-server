-- 保护回退：必须先停用本批轮询程序，备份本表；存在记录时禁止删除历史。
DELIMITER $$
CREATE PROCEDURE rollback_empty_public_operation()
BEGIN
 IF EXISTS(SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='game_public_operation') THEN
  IF EXISTS(SELECT 1 FROM game_public_operation LIMIT 1) THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='PUBLIC_OPERATIONS_HISTORY_PRESENT: archive and retain history; rollback stopped';
  END IF;
 END IF;
 IF EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='game_session' AND column_name='public_operation_seq') THEN
  IF EXISTS(SELECT 1 FROM game_session WHERE public_operation_seq<>0 LIMIT 1) THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='PUBLIC_OPERATION_COUNTER_PRESENT: retain history; rollback stopped';
  END IF;
 END IF;
 IF EXISTS(SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='game_public_state') THEN
  IF EXISTS(SELECT 1 FROM game_public_state LIMIT 1) THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='PUBLIC_STATE_PRESENT: retain flow state; rollback stopped';
  END IF;
 END IF;
 DROP TABLE IF EXISTS game_public_state;
 DROP TABLE IF EXISTS game_public_operation;
 IF EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='game_session' AND column_name='public_operation_seq') THEN
  ALTER TABLE game_session DROP COLUMN public_operation_seq;
 END IF;
END$$
DELIMITER ;
CALL rollback_empty_public_operation();
DROP PROCEDURE rollback_empty_public_operation;
