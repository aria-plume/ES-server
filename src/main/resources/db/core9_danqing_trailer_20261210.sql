-- 仅修正110丹青力量与1015拖车描述；不重导种子、不回填局内副本、不调整其他字段。
-- 先运行同名preflight，经批准后显式设置@core9_numeric_database和@core9_numeric_stopped_write=1。
SET NAMES utf8mb4;
DELIMITER $$
CREATE PROCEDURE apply_core9_numeric_20261210()
BEGIN
 DECLARE locked_rows BIGINT DEFAULT 0;
 DECLARE old_text TEXT DEFAULT '装备后负重+1，如果你没有伙伴，每回合开始前，可选择将任意移动点和负重相互转换';
 DECLARE new_text TEXT DEFAULT '装备后负重+2，如果你没有伙伴，每回合开始前，可选择将任意移动点和负重相互转换';
 DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
 IF @core9_numeric_database IS NULL OR BINARY @core9_numeric_database<>BINARY DATABASE()
    OR COALESCE(@core9_numeric_stopped_write,0)<>1 THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='CORE9_NUMERIC_ENVIRONMENT_NOT_APPROVED';
 END IF;
 IF EXISTS(SELECT 1 FROM information_schema.TRIGGERS WHERE TRIGGER_SCHEMA=DATABASE()
           AND EVENT_OBJECT_TABLE IN('character_config','item_config')) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='CORE9_NUMERIC_TEMPLATE_TRIGGER_REQUIRES_REVIEW';
 END IF;
 START TRANSACTION;
 SELECT COUNT(*) INTO locked_rows FROM character_config WHERE id=110 OR code='INITIAL_DAN_QING' FOR UPDATE;
 IF locked_rows<>1 OR (SELECT COUNT(*) FROM character_config WHERE id=110 AND code='INITIAL_DAN_QING'
    AND name='丹青' AND character_type='INITIAL' AND attr_strength IN(1,2)
    AND attr_speed=2 AND attr_social=4 AND attr_charm=2 AND attr_magic=2 AND attr_mind=3
    AND skill_effect_id='CHARACTER_DAN_QING_WIN_TARGET_22_PRESTIGE' AND enabled=1)<>1 THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='CORE9_NUMERIC_DAN_QING_CONFLICT';
 END IF;
 SELECT COUNT(*) INTO locked_rows FROM item_config WHERE id=1015 FOR UPDATE;
 IF locked_rows<>1 OR (SELECT COUNT(*) FROM item_config WHERE id=1015 AND item_name='拖车'
    AND item_type='EQUIPMENT' AND buy_price=3 AND sell_price=2 AND deck_copy_count=2
    AND special_effect_id='TRAILER_LOAD_PLUS_1_NO_PARTNER_SWAP' AND effect_type IS NULL
    AND effect_attribute IS NULL AND effect_value IS NULL AND effect_config IS NULL AND enabled=1
    AND (BINARY description=BINARY old_text OR BINARY description=BINARY new_text))<>1 THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='CORE9_NUMERIC_TRAILER_CONFLICT';
 END IF;
 UPDATE character_config SET attr_strength=1,updated_at=updated_at
 WHERE id=110 AND code='INITIAL_DAN_QING' AND attr_strength=2;
 UPDATE item_config SET description=new_text,updated_at=updated_at
 WHERE id=1015 AND BINARY description=BINARY old_text;
 COMMIT;
END$$
DELIMITER ;
CALL apply_core9_numeric_20261210();
DROP PROCEDURE apply_core9_numeric_20261210;
-- 成功后重复只读preflight核验。任一步报错即停止；不得删表、盲重导seed或更新game_copy_*。
