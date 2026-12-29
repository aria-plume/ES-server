# 心想事成之书：本地未审核 UNREVIEWED_LOCAL

仅改 `review/wish/WishBookTheft.java`、`theft/EngineTheft.java`、测试 `WishPackTest.java` 和本文。无新增动作、表、骰窗或独立结算；不改正式模板。沿用原 STEAL 资格、请求、双方权威骰、队首及幂等。

## 裁定

- 1.53 道具第 39 行与局内模板 1037 一致。心灵 -2 只由装备属性层计算。原 PLAYER_PARTNER 对应最低心灵 <= -1 档，不要求恰好 -1；冥影沿用原目标放宽，不免次数限制。其他档位、同格、冷却、闪卫等不变。
- 基础额度跟玩家：本局首次 PLAYER_PARTNER 成功照旧，持书也不耗书。成功过一次后，须有当前真实生效且本局未用过的书。装备或机器、博士使手牌生效均走 EngineItemState.equipped，复核实卡持有人、背包实例及位置；仅持有无效。模板限一张，本人至多成功两次。发起和成功确认均核验，正常待判定期间沿用原互斥。
- 第二次成功跟实卡：在原对局锁及确认事务内，写入 game_phase_execution 的 EVENT / personal_turn_no=0 / WISH_BOOK:<gameItemCardId>，result_json 标记 UNREVIEWED_LOCAL 及本次 theftId、实卡、背包实例、模板与效果。跨持有人按局和实卡查重，重装、转移或重新获得不刷新；新持有人自己的基础次数不受影响。失败、取消、只确认一方、普通偷窃均不耗；事务回滚不留记录，原请求重放不重复记，选牌或领取放弃不返还。

## 接线

- EngineTheft 已注入 WishBookTheft：目标资格和原提交共用 available(game, player)；仅 PLAYER_PARTNER 成功、当前 success=1 写入前调用 claimSuccess(game, player, theftId)。继续用 PARTNER_THEFT_SUCCESS_LIMIT，无需重复监听事实。总成及道具组需保证 1037 本局准入、真实特殊实卡与 EngineItemRules.verifyRelic，调查组负责实际发放。
- 008：绑定 attacker_check_id 后，原 THEFT_STARTED.metadata 仅补真实 theftId；由规则组消费，不在偷窃组重复推进。
- WORK、SHOP 预览仅正难度调用 EngineChecks.reviewDifficultyDelta(long game,long player)，返回 reviewDifficultyModifier；与准备一致：基础 - 眼镜 + 雷雨云 + 统一修正。校验使用判定快照的修正，不重算当前任务或装备。玩家对抗内部难度 0，展示难度仍为 null。

## 验证边界

本组仅静态核对，未编译、未运行。交总成隔离 H2 一次执行 com.ariaplume.es.game.engine.WishPackTest：3 个场景，覆盖基础优先、真实发动 ID、重装与冷却、成功双确认及重放、机器与博士手牌、失败不耗、005/063/1034 地点难度与玩家对抗预览。未专项覆盖跨玩家转手、故障注入回滚、超时托管及冥影组合。
