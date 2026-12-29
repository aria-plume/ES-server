-- 只读：仅核对本批初始角色与既有持久化结构，不写模板或局内副本。
SELECT DATABASE() AS database_name,@@port AS server_port,@@datadir AS data_directory;
SELECT id,code,name,character_type,attr_strength,attr_speed,attr_social,attr_charm,attr_magic,attr_mind,
       skill_name,skill_text,skill_effect_id,enabled
FROM character_config WHERE character_type='INITIAL' ORDER BY id;
SELECT TABLE_NAME,COLUMN_NAME,COLUMN_TYPE,IS_NULLABLE
FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE()
 AND ((TABLE_NAME='game_player_runtime' AND COLUMN_NAME IN('skill_used','personal_turn_no'))
 OR (TABLE_NAME='game_runtime_effect' AND COLUMN_NAME IN('source_code','source_key','payload_json','starts_personal_turn','expires_personal_turn','status'))
 OR (TABLE_NAME='pending_game_check' AND COLUMN_NAME IN('preparation_json','authorization_round','state_version')))
ORDER BY TABLE_NAME,ORDINAL_POSITION;
SELECT TRIGGER_NAME,EVENT_OBJECT_TABLE FROM information_schema.TRIGGERS
WHERE TRIGGER_SCHEMA=DATABASE() AND EVENT_OBJECT_TABLE='character_config';
-- 正式10角色必须完整且启用；101稳定技能编码PLUS_3不改名，执行语义已核定+4。
-- 丹青力量1、拖车+2属于此前独立勘误，本脚本不重做；此处不访问账号凭据。
