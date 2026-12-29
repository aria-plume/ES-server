-- 仅在程序已停写且新表从未承载历史时允许结构回退；有任意记录立即拒绝，禁止清空再删表。
DELIMITER $$
CREATE PROCEDURE rollback_core9_theft_v1()
BEGIN
 IF EXISTS(SELECT 1 FROM game_theft LIMIT 1) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='THEFT_HISTORY_PROTECTED';
 END IF;
 DROP TABLE game_theft;
END$$
DELIMITER ;
CALL rollback_core9_theft_v1();
DROP PROCEDURE rollback_core9_theft_v1;
