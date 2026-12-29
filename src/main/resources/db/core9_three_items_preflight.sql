-- 仅只读核对本批模板，不执行迁移、补卡、清理或运行数据回填。
SELECT id,item_name,item_type,special_effect_id,buy_price,sell_price,deck_copy_count,
       attr_strength_delta,attr_speed_delta,attr_social_delta,attr_charm_delta,attr_magic_delta,attr_mind_delta,
       attribute_duration_type,attribute_duration_value,purchasable,enabled
FROM item_config WHERE id IN(1006,1019,1022) ORDER BY id;

-- 1006买3卖2；1019买2卖0、力量速度社交各+2且TURN/1；1022买2卖1；各2张。
SELECT table_name FROM information_schema.tables
WHERE table_schema=DATABASE() AND table_name IN('game_theft','game_runtime_effect','game_pending_reward','game_quest_deck','game_quest_runtime');
