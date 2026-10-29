-- 只读核对，不修改运行库；本批没有新增表列，也不全局改写ROUND配置。
SELECT id,item_name,item_type,deck_type,buy_price,sell_price,deck_copy_count,enabled,
       attr_strength_delta,attr_speed_delta,attr_social_delta,attr_charm_delta,attr_magic_delta,attr_mind_delta,
       attribute_duration_type,attribute_duration_value,special_effect_id,effect_config,
       (item_type='CONSUMABLE' AND deck_type='SHOP' AND buy_price=2 AND sell_price=1 AND deck_copy_count=2
        AND enabled=1 AND purchasable=1 AND attr_strength_delta=1 AND attr_speed_delta=1
        AND attr_social_delta=1 AND attr_charm_delta=1 AND attr_magic_delta=1 AND attr_mind_delta=1
        AND attribute_duration_type IN('ROUND','TURN') AND attribute_duration_value=2
        AND special_effect_id IS NULL AND effect_type IS NULL AND effect_attribute IS NULL AND effect_value IS NULL
        AND (effect_config IS NULL OR effect_config='TEAM_ALL_ATTRIBUTES:+1:DURATION_2_ROUNDS')) AS rule_matches
FROM item_config WHERE id=1017;

SHOW COLUMNS FROM game_runtime_effect;
SHOW INDEX FROM game_runtime_effect;
SHOW COLUMNS FROM game_player_runtime;
SELECT batch_id,COUNT(*) AS games FROM game_engine_state GROUP BY batch_id;
-- 未来部署前还需核验已有EVENT_V2、事件/074和心跳迁移；不得补写旧局副本、牌池或效果。
