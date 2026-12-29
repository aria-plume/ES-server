-- 只读前置核对，不补卡、不修改模板、不初始化或清理运行数据。
SET NAMES utf8mb4;
SELECT DATABASE() AS database_name, @@version AS mysql_version;
SELECT id,item_name,item_type,buy_price,sell_price,deck_type,deck_copy_count,purchasable,enabled,
       attr_strength_delta,attr_speed_delta,attr_social_delta,attr_charm_delta,attr_magic_delta,attr_mind_delta,
       attribute_duration_type,attribute_duration_value,special_effect_id,effect_type,effect_attribute,effect_value,effect_config
FROM item_config WHERE id IN (1003,1004,1005,1007,1008,1009,1010,1011,1012,1013,1014,1015,1016,1017,1018,1020,1023,1025,1027,1030,1031) ORDER BY id;
SELECT COUNT(*) AS admitted_templates,SUM(deck_copy_count) AS expected_physical_cards
FROM item_config WHERE id IN (1003,1004,1005,1007,1008,1009,1010,1011,1012,1013,1014,1015,1016,1017,1018,1020,1023,1025,1027,1030,1031) AND enabled=1 AND purchasable=1 AND deck_type='SHOP';
-- 以下字段必须已存在且能读取；缺失时停止，不以整份初始化脚本补齐。
SELECT id,game_id,player_id,item_id,item_card_id,source_shelf_slot_id,buy_price,status FROM player_reserved_shop_item WHERE 1=0;
SELECT id,game_id,player_id,source_code,source_key,payload_json,starts_personal_turn,expires_personal_turn,status FROM game_runtime_effect WHERE 1=0;
SELECT id,game_id,player_id,kind,source_type,source_id,status,candidates_json FROM game_pending_reward WHERE 1=0;
SELECT id,game_id,business_type,business_source_id,preparation_json,authorization_round FROM pending_game_check WHERE 1=0;
