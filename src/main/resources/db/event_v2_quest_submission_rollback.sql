-- 只读保护门槛：下列查询必须为0，且已停写、备份；否则禁止直接降级到会自动领奖的旧程序。
SELECT COUNT(*) AS rollback_blocking_instances FROM player_quest WHERE status='READY_TO_SUBMIT';
-- 若存在新协议记录（含已完成/放弃）也必须评估历史回执兼容，优先前向修复或整库与JAR一致恢复。
SELECT COUNT(*) AS protocol_history FROM game_quest_runtime
 WHERE JSON_EXTRACT(settlement_json,'$.submissionProtocolVersion')=1;
-- 两项均为0才能回退。过程二次强校验，禁止绕过门槛或改写新协议历史。
DELIMITER $$
CREATE PROCEDURE rollback_empty_quest_submission()
BEGIN
 IF EXISTS(SELECT 1 FROM player_quest WHERE status='READY_TO_SUBMIT')
 OR EXISTS(SELECT 1 FROM game_quest_runtime WHERE JSON_EXTRACT(settlement_json,'$.submissionProtocolVersion')=1) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='QUEST_SUBMISSION_HISTORY_PRESENT';
 END IF;
 ALTER TABLE player_quest DROP INDEX uk_quest_active_instance,
 MODIFY active_quest_id BIGINT GENERATED ALWAYS AS
 (CASE WHEN status IN('IN_PROGRESS','READY_TO_SETTLE') THEN quest_id ELSE NULL END) VIRTUAL,
 ADD UNIQUE KEY uk_quest_active_instance(game_id,player_id,active_quest_id);
END$$
DELIMITER ;
CALL rollback_empty_quest_submission();
DROP PROCEDURE rollback_empty_quest_submission;
