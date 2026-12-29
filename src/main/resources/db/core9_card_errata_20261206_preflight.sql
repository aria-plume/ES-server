-- 只读核对；不是初始化脚本。执行前由操作者确认目标环境和停写窗口。
SET NAMES utf8mb4;
SELECT DATABASE() AS target_database,@@port AS port,@@default_storage_engine AS storage_engine;
SELECT cell_code,cell_name,interaction_tags,updated_at FROM map_cell
WHERE map_id=1 AND (cell_code IN('A2','A4','A6','A7','A9','A10','A13','A16','A18','B16','B22')
 OR FIND_IN_SET('PONYVILLE_BUILDING',interaction_tags)>0) ORDER BY cell_code;
SELECT quest_code,quest_name,description,location_text,required_cell_tag,updated_at
FROM quest_config WHERE quest_code IN('OFFICIAL_QUEST_017','OFFICIAL_QUEST_018','OFFICIAL_QUEST_021','OFFICIAL_QUEST_022') ORDER BY quest_code;
SELECT id,item_name,item_type,buy_price,sell_price,deck_copy_count,attr_strength_delta,updated_at
FROM item_config WHERE id IN(1017,1018) ORDER BY id;
