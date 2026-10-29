-- 只读前置检查，不修改配置、对局、账号或副本；052使用现有结构，不需要新增表/列。
-- 运行库执行本文件须由运维在统一部署时审核；本批未执行。
SELECT id,quest_code,quest_name,trigger_type,progress_mode,target_count,required_cell_tag,
       quest_pool_type,reward_coins,reward_prestige,reward_item_count,enabled,
       (trigger_type='SHOP_SPEND_COINS' AND progress_mode='RESOURCE_AMOUNT_SUM' AND target_count=5
        AND required_cell_tag='CRYSTAL_MARKET' AND quest_pool_type='PUBLIC'
        AND reward_coins=0 AND reward_prestige=3 AND reward_item_count=1 AND enabled=1) AS rule_matches
FROM quest_config WHERE quest_code='OFFICIAL_QUEST_052';

SELECT map_id,id,cell_code,cell_name,interaction_tags
FROM map_cell
WHERE FIND_IN_SET('SHOP',interaction_tags)>0 AND FIND_IN_SET('CRYSTAL_MARKET',interaction_tags)>0;

-- 实际开局还会检查可达性，以及实卡数量大于本图全部商店初始货架容量。
SELECT id,item_name,buy_price,deck_copy_count,enabled FROM item_config WHERE id IN(1003,1005,1013,1018);
SELECT batch_id,engine_version,COUNT(*) AS games FROM game_engine_state GROUP BY batch_id,engine_version;
-- 不执行任何旧局副本补卡。已有CORE_1仍保留自己的admission_json与19张牌池。
