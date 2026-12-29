-- 只读核对：四张已有公共模板及本批所复用的结构。不是安装/补卡/回填脚本。
-- 不重导seed；缺失或不符应停止发布并报告，不对旧局补副本或实卡。
SELECT id,item_name,item_type,item_category,buy_price,sell_price,deck_type,deck_copy_count,
       attr_mind_delta,special_effect_id,enabled,purchasable,
       CASE
       WHEN id=1001 AND item_type='EQUIPMENT' AND attr_mind_delta=-1 AND buy_price=3 AND sell_price=2
            AND special_effect_id='TALISMAN_STEAL_CHECK_PLUS_2' THEN 'EXPECTED'
       WHEN id=1002 AND item_type='EQUIPMENT' AND attr_mind_delta=-1 AND buy_price=3 AND sell_price=2
            AND special_effect_id='BLACK_STONE_STEAL_DISABLE_TARGET' THEN 'EXPECTED'
       WHEN id=1021 AND item_type='CONSUMABLE' AND attr_mind_delta=0 AND buy_price=1 AND sell_price=0
            AND special_effect_id='MASK_STEAL_FAIL_CANCEL_PENALTY' THEN 'EXPECTED'
       WHEN id=1028 AND item_type='EQUIPMENT' AND attr_mind_delta=1 AND buy_price=3 AND sell_price=2
            AND special_effect_id='BOW_MIND_GTE_5_UNTARGETABLE' THEN 'EXPECTED'
       ELSE 'STOP_CONFIG_MISMATCH' END AS identity_check
FROM item_config WHERE id IN(1001,1002,1021,1028) ORDER BY id;
SELECT COUNT(*) AS expected_four_templates,
       SUM(CASE WHEN deck_type='SHOP' AND deck_copy_count=2 AND enabled=1 AND purchasable=1
                     AND attr_strength_delta=0 AND attr_speed_delta=0 AND attr_social_delta=0
                     AND attr_charm_delta=0 AND attr_magic_delta=0
                     AND attribute_duration_type IS NULL AND attribute_duration_value IS NULL
                     AND effect_type IS NULL AND effect_attribute IS NULL AND effect_value IS NULL
                     AND effect_config IS NULL THEN 1 ELSE 0 END) AS expected_four_rules
FROM item_config WHERE id IN(1001,1002,1021,1028);
SELECT TABLE_NAME,COLUMN_NAME,COLUMN_TYPE,IS_NULLABLE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA=DATABASE() AND
 ((TABLE_NAME='game_theft' AND COLUMN_NAME IN('status','result_json','selection_reward_id','active_game_id'))
  OR (TABLE_NAME='pending_game_check' AND COLUMN_NAME IN('preparation_json','modifier'))
  OR (TABLE_NAME='game_pending_reward' AND COLUMN_NAME IN('kind','source_type','candidates_json','status')))
ORDER BY TABLE_NAME,ORDINAL_POSITION;
