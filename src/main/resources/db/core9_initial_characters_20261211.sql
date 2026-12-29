-- 仅配置差量，无结构迁移。不导入整套seed、不回填game_copy_*或旧实例。
-- 先只读preflight并停写；另行批准后设置本次真实库名和停写确认，禁止直接在运行库试跑。
SET NAMES utf8mb4;
DELIMITER $$
CREATE PROCEDURE apply_core9_initial_characters_20261211()
BEGIN
 DECLARE rows_found BIGINT DEFAULT 0;
 DECLARE chance_text TEXT DEFAULT '本局两次，已出点待确认时本次最终数值+4；重投清除本轮加成';
 DECLARE egg_text TEXT DEFAULT '前两次成功使用铁路免金币，每相邻站仍消耗1行动值';
 DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
 IF @core9_characters_database IS NULL OR BINARY @core9_characters_database<>BINARY DATABASE()
    OR COALESCE(@core9_characters_stopped_write,0)<>1 THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='CORE9_CHARACTERS_ENVIRONMENT_NOT_APPROVED';
 END IF;
 IF EXISTS(SELECT 1 FROM information_schema.TRIGGERS WHERE TRIGGER_SCHEMA=DATABASE() AND EVENT_OBJECT_TABLE='character_config') THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='CORE9_CHARACTERS_TRIGGER_REQUIRES_REVIEW';
 END IF;
 START TRANSACTION;
 SELECT COUNT(*) INTO rows_found FROM character_config WHERE id IN(101,106) OR code IN('INITIAL_CHANCE_DICE','INITIAL_EGG_WHITE') FOR UPDATE;
 IF rows_found<>2 OR (SELECT COUNT(*) FROM character_config WHERE id=101 AND code='INITIAL_CHANCE_DICE'
    AND name='机遇骰子' AND character_type='INITIAL' AND enabled=1 AND skill_effect_id='CHARACTER_CHANCE_DICE_CHECK_RESULT_PLUS_3'
    AND (BINARY skill_text=BINARY '把判定结果+3（一局两次）' OR BINARY skill_text=BINARY chance_text))<>1
 OR (SELECT COUNT(*) FROM character_config WHERE id=106 AND code='INITIAL_EGG_WHITE'
    AND name IN('蛋清','蛋黄') AND character_type='INITIAL' AND enabled=1 AND skill_effect_id='CHARACTER_EGG_WHITE_FREE_RAILWAY_2'
    AND (BINARY skill_text=BINARY '你前两次使用铁路时免费' OR BINARY skill_text=BINARY egg_text))<>1 THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='CORE9_CHARACTERS_TEMPLATE_CONFLICT';
 END IF;
 UPDATE character_config SET skill_text=chance_text,updated_at=updated_at
 WHERE id=101 AND BINARY skill_text<>BINARY chance_text;
 UPDATE character_config SET name='蛋黄',skill_text=egg_text,updated_at=updated_at
 WHERE id=106 AND (BINARY name<>BINARY '蛋黄' OR BINARY skill_text<>BINARY egg_text);
 COMMIT;
END$$
DELIMITER ;
CALL apply_core9_initial_characters_20261211();
DROP PROCEDURE apply_core9_initial_characters_20261211;
-- 已正确时核验后不改；异常即停止。失败遗留过程先审查，不盲重跑或绕过保护。
