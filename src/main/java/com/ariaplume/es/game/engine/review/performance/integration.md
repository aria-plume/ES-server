# 判定组接线（本地未审核）

交接核对：已见开发1号接入 EngineChecks 的 previewNextCheck / applyNextCheck、六卡冻结规则、非本人回合持续属性和公共 actionBlock。以下保留签名便于对照。**待集成确认：** EngineInventory.hasReceivableShopItem 的实卡过滤；如要在最终日志显示改判属性，请同时保护 049 事实（详见下文）。本组未改这些共享文件。

1. prepare 内 snapshot 信息写完、check.setPreparationJson(json(snapshot)) 前加 `performance.applyNextCheck(check, snapshot);`，public void applyNextCheck(PendingGameCheck check, Map<String,Object> snapshot)。保持 attributeType 为业务原始属性（049目标、招募、打工、技能、对抗校验均依赖它），替换 attributeValue 并冻结 originalAttributeType / effectiveAttributeType 等；方向骰不消费，重投沿用。建议在 finish 的 CheckArithmetic.resolve、completeTheft 的 new CheckLogVO 首个属性类型参数用 `PerformanceReviewService.effectiveAttribute(check)`（public static String，参数 PendingGameCheck，变量名按现场），便于最终结果/日志展示。注意049进度应以原目标为准。
2. preview 返回 out 前加 `performance.previewNextCheck(game,player,out);`，public void previewNextCheck(long game,long player,Map<String,Object> out)，只读。
3. 准入 NORMAL、BOND 真实效果均需 admitted、runtime_enabled；持续羁绊分别为 DJ_PON3+OCTAVIA（双向两个效果）、RARITY+SWEETIE_BELLE、COCO_POMMEL+RARITY、RAINBOW_DASH+SCOOTALOO（主动）、ZECORA 只须自身，非伙伴占栏，独行由本组按有效身份过滤。其余按原模板招募。无需新待办。保留 USE_PARTNER_SKILL 原入口；本组只额外登记 SELL_FASHION（ReviewModule），原 SHOP_SELL_ITEM 不涉及暗牌。

务必注意：EngineQuests 的049还会比对 CHECK_RESOLVED 的 metadata.attributeType，所以 EngineChecks.record 写 data.put("attributeType", ...) 时用 pendingCheck != null ? pendingCheck.getAttributeType() : result.getAttributeType() 保留原业务属性，另放 effectiveAttributeType=result.getAttributeType()。如不调整 record，前述 finish 也请保留原类型，明确通过 preparation.effectiveAttributeType 展示实际属性。原商店动作名为 SHOP_SELL_ITEM，时装不走此普通物品分支。

EngineAttributes.detail 已允许持续羁绊 BOND_COCO_RARITY_SKILL_SOCIAL_COST_MINUS_1 在非本人回合也有团队力量+2（飞板璐本人回合限制由自身处理器判断）。

黑晶王：本组已在地图目标、方向骰落点和两种购买提交中调用 BossReviewService.blocks / forbiddenShopCard。请开发1号在 EngineInventory.hasReceivableShopItem 两处 anyMatch 同步排除 boss.forbiddenShopCard(game,player,n(row,"item_card_id"))；行动级 actionBlock 由公共查询和提交统一接入。
