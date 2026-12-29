-- 最小配置勘误；不导入初始化数据，不更新局内副本。先运行同名 preflight。
-- 须显式设置 @core9_errata_database=当前已审核库名、@core9_errata_stopped_write=1。
SET NAMES utf8mb4;
DELIMITER $$
CREATE PROCEDURE apply_core9_card_errata_20261206()
BEGIN
 DECLARE locked_rows BIGINT DEFAULT 0;
 DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
 IF @core9_errata_database IS NULL OR BINARY @core9_errata_database<>BINARY DATABASE()
    OR COALESCE(@core9_errata_stopped_write,0)<>1 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='CORE9_ERRATA_ENVIRONMENT_NOT_APPROVED';
 END IF;
 START TRANSACTION;
 SELECT COUNT(*) INTO locked_rows FROM map_cell WHERE map_id=1 FOR UPDATE;
 SELECT COUNT(*) INTO locked_rows FROM quest_config WHERE quest_code='OFFICIAL_QUEST_018' FOR UPDATE;
 SELECT COUNT(*) INTO locked_rows FROM item_config WHERE id=1018 FOR UPDATE;
 IF (SELECT COUNT(*) FROM map_cell WHERE map_id=1 AND
       ((cell_code='A2' AND cell_name='暮光城堡' AND FIND_IN_SET('TWILIGHT_CASTLE',interaction_tags)>0)
     OR (cell_code='A6' AND cell_name='友谊学院' AND FIND_IN_SET('FRIENDSHIP_SCHOOL',interaction_tags)>0)
     OR (cell_code='A7' AND cell_name='云宝家' AND FIND_IN_SET('RAINBOW_DASH_HOUSE',interaction_tags)>0)))<>3
    OR (SELECT COUNT(DISTINCT cell_code) FROM map_cell WHERE map_id=1 AND cell_code IN('A2','A6','A7'))<>3
    OR (SELECT COUNT(*) FROM map_cell WHERE map_id=1 AND cell_code IN('A2','A6','A7'))<>3 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='CORE9_ERRATA_BUILDING_IDENTITY_CONFLICT';
 END IF;
 IF (SELECT COUNT(*) FROM map_cell WHERE map_id=1 AND cell_code IN('A4','A13','A16','A18') AND FIND_IN_SET('PONYVILLE_BUILDING',interaction_tags)>0)<>4
    OR EXISTS(SELECT 1 FROM map_cell WHERE map_id=1 AND FIND_IN_SET('PONYVILLE_BUILDING',interaction_tags)>0 AND cell_code NOT IN('A2','A4','A6','A7','A13','A16','A18')) THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='CORE9_ERRATA_BUILDING_SCOPE_CONFLICT';
 END IF;
 IF (SELECT COUNT(*) FROM map_cell WHERE map_id=1 AND cell_code='B22' AND cell_name='韵律之树' AND FIND_IN_SET('TREE_OF_HARMONY',interaction_tags)>0)<>1
    OR (SELECT COUNT(*) FROM quest_config WHERE quest_code='OFFICIAL_QUEST_018' AND quest_name IN('共渡难关','共度难关') AND location_text IN('旧城堡','韵律之树（B22）') AND required_cell_tag='TREE_OF_HARMONY')<>1
    OR (SELECT COUNT(*) FROM item_config WHERE id=1018 AND item_name IN('蹄铁','马蹄铁') AND item_type='EQUIPMENT' AND attr_strength_delta=2)<>1 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='CORE9_ERRATA_TEMPLATE_CONFLICT';
 END IF;
 UPDATE map_cell SET interaction_tags=CONCAT(interaction_tags,',PONYVILLE_BUILDING'),updated_at=updated_at
 WHERE map_id=1 AND cell_code IN('A2','A6','A7') AND FIND_IN_SET('PONYVILLE_BUILDING',interaction_tags)=0;
 UPDATE quest_config SET quest_name='共度难关',location_text='韵律之树（B22）',updated_at=updated_at
 WHERE quest_code='OFFICIAL_QUEST_018' AND (BINARY quest_name<>BINARY '共度难关' OR BINARY location_text<>BINARY '韵律之树（B22）');
 UPDATE item_config SET item_name='马蹄铁',updated_at=updated_at WHERE id=1018 AND BINARY item_name<>BINARY '马蹄铁';
 COMMIT;
END$$
DELIMITER ;
CALL apply_core9_card_errata_20261206();
DROP PROCEDURE apply_core9_card_errata_20261206;
