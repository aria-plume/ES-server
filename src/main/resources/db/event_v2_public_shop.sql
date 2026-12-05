-- 人工核对身份、备份停写后执行；保留旧批次货架，不合并、不回填。
ALTER TABLE shop_shelf MODIFY cell_id BIGINT NULL;
ALTER TABLE shop_shelf ADD public_slot_no INT GENERATED ALWAYS AS (CASE WHEN cell_id IS NULL THEN slot_no ELSE NULL END) VIRTUAL;
ALTER TABLE shop_shelf ADD UNIQUE KEY uk_public_shop_slot(game_id,public_slot_no);
ALTER TABLE shop_shelf ADD UNIQUE KEY uk_shop_card_once(item_card_id);
ALTER TABLE shop_shelf ADD CONSTRAINT ck_public_shop_slot CHECK(cell_id IS NOT NULL OR (slot_no BETWEEN 1 AND 3 AND item_card_id IS NOT NULL));
