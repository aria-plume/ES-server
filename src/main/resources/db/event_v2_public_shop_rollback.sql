-- 优先保留兼容结构；出现新批次或公共货架后禁止回退，不能删历史绕过。
DELIMITER $$
CREATE PROCEDURE rollback_empty_public_shop()
BEGIN
 IF EXISTS(SELECT 1 FROM game_engine_state WHERE batch_id IN('CORE_9_PUBLIC_SHOP'))
 OR EXISTS(SELECT 1 FROM shop_shelf WHERE cell_id IS NULL) THEN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='STOP: public shop history exists; preserve schema';
 END IF;
 ALTER TABLE shop_shelf DROP CHECK ck_public_shop_slot;
 ALTER TABLE shop_shelf DROP INDEX uk_public_shop_slot;
 ALTER TABLE shop_shelf DROP INDEX uk_shop_card_once;
 ALTER TABLE shop_shelf DROP COLUMN public_slot_no;
 ALTER TABLE shop_shelf MODIFY cell_id BIGINT NOT NULL;
END$$
DELIMITER ;
CALL rollback_empty_public_shop();
DROP PROCEDURE rollback_empty_public_shop;
