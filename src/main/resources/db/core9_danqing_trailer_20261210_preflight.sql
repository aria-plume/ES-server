-- 只读核对：审核目标库身份、两张卡的唯一身份和当前值；不更新配置或局内副本。
SET NAMES utf8mb4;
SELECT DATABASE() AS database_name,@@hostname AS server_host,@@port AS server_port;
SELECT id,code,name,character_type,attr_strength,attr_speed,attr_social,attr_charm,attr_magic,attr_mind,
       skill_effect_id,enabled,updated_at
FROM character_config WHERE id=110 OR code='INITIAL_DAN_QING';
SELECT id,item_name,item_type,buy_price,sell_price,deck_copy_count,description,special_effect_id,
       effect_type,effect_attribute,effect_value,effect_config,enabled,updated_at
FROM item_config WHERE id=1015;
SELECT TRIGGER_NAME,EVENT_OBJECT_TABLE,ACTION_TIMING,EVENT_MANIPULATION
FROM information_schema.TRIGGERS
WHERE TRIGGER_SCHEMA=DATABASE() AND EVENT_OBJECT_TABLE IN('character_config','item_config');
-- 允许旧/新值：丹青力量2/1，其余五维2/4/2/2/3；拖车描述+1/+2。
-- 效果身份仍为TRAILER_LOAD_PLUS_1_NO_PARTNER_SWAP，历史标识不是数值解析入口。
-- 运行负重由新程序的统一常量2执行；effect_value原为NULL，保持不变。
