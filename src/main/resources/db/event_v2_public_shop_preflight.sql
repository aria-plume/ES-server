-- 只读检查，必须先人工确认目标库身份，不得以隔离测试代替运行库验收。
SELECT DATABASE(),@@hostname,@@port,@@version,@@default_storage_engine;
SELECT COLUMN_NAME,IS_NULLABLE,GENERATION_EXPRESSION FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='shop_shelf';
SELECT INDEX_NAME,NON_UNIQUE,GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS columns_in_order FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='shop_shelf' GROUP BY INDEX_NAME,NON_UNIQUE;
SELECT CONSTRAINT_NAME,COLUMN_NAME,REFERENCED_TABLE_NAME,REFERENCED_COLUMN_NAME FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='shop_shelf' ORDER BY CONSTRAINT_NAME,ORDINAL_POSITION;
SELECT item_card_id,COUNT(*) AS duplicate_count,GROUP_CONCAT(game_id ORDER BY game_id) AS game_ids FROM shop_shelf WHERE item_card_id IS NOT NULL GROUP BY item_card_id HAVING COUNT(*)>1;
SELECT s.id,s.game_id,s.item_card_id FROM shop_shelf s LEFT JOIN game_item_card c ON c.id=s.item_card_id AND c.game_id=s.game_id WHERE s.item_card_id IS NOT NULL AND (c.id IS NULL OR c.card_status<>'SHELF' OR c.shop_shelf_id IS NULL OR c.shop_shelf_id<>s.id OR c.item_id<>s.item_id);
SELECT game_id,batch_id,phase FROM game_engine_state ORDER BY game_id;
SELECT id,item_name,deck_copy_count,buy_price,sell_price FROM item_config WHERE id IN(1003,1005,1013,1017,1018) ORDER BY id;
SELECT id,map_id,cell_code,cell_name,interaction_tags FROM map_cell WHERE FIND_IN_SET('SHOP',REPLACE(COALESCE(interaction_tags,''),' ',''))>0 ORDER BY map_id,id;
