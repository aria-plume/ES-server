# 规则组 005 / 008 / 024 / 028 / 029 / 063（未审核 UNREVIEWED_LOCAL）

- 唯一服务 `review.contracts.ContractQuests implements ReviewModule`，key=`contracts`，无新动作。只通过 `@Lazy QuestPackSupport.advance(game,player,playerQuestId,units,details)` 推进；不另发奖励。总成登记六张牌；005 目标 12，其他 1；原 SUBMIT_QUEST。勿让原 CHECK_RESOLVED / QUEST_RESOURCE_PAID / ARRIVE_CELL / RESOURCE_EXCHANGED 再直接推进本组目标。
- 总成：`@Lazy ContractQuests` 的 `public int difficultyDelta(long game,long player)` 仅在有难度的判定准备、预览时计入 reviewDifficultyModifier，和已有修正相加，禁止在查询/重投/确认时按当前任务重算既有骰窗。方向骰、无阈值对抗等不加难度。已见 EngineChecks 和 EngineTheft.valid/target 接入。心灵由本组直接在 EngineAttributes 的团队层加入，最高和最低同时生效。视图为 partnerReview.contracts.{reviewStatus,mindDelta,difficultyDelta}，只取本人 HELD 且 IN_PROGRESS 的实卡。
- 005 只消费本人 CHECK_RESOLVED，含成功、失败、有效超时结算；需要原 checkId、checkLogId、effectiveDice、authorizationRound。由 game_phase_execution 的 CONTRACT_CHECK:<checkId> 记录本人本局已消费的判定，不计原始骰、加值、重投前点数或纯方向骰。008 消费攻击者 THEFT_STARTED，必须传真实 theftId 并已绑定 attacker_check_id，未传不猜。063 仅认当前操作的实际 ARRIVE_CELL 和 positionExecutionId。
- 024 走原 PAY_QUEST_RESOURCE，仅 SHOP 实付 2 金币，以 COINS_SPENT 核对实例和实扣。028、029 已见总成本局副本改为 RESOURCE_EXCHANGE，依次 LAS_PEGASUS、HIGH_CLASS_PLACE；原 PAY_QUEST_RESOURCE 禁用。已见开发2号在成交后发 RESOURCE_EXCHANGED，依赖 direction、groups、coinsChange、prestigeChange，沿用 EngineFacts 的 cellId 和 resultType。仅在对应地点 EXCHANGE 正向成交后推进，每笔一次，兼容 070。028 覆盖 baseCoins=0，二者均为 2 声望、1 随机道具。
- 共享事实需要在原操作 scope 和事务内同步转发，保留同局本人来源。若角色或伙伴属性修正依赖任务，勿从任务查询回调属性计算。无新表、无客户端授权字段、无旧 Boss 任务。

暂定口径：008 在扣费且攻击判定已建立时达标，不等胜负，也不再因失败重复计数。005 不论胜负计最终有效骰面，063 需真实移动到暮光城堡，站在城堡接取不算。各项只冻结常规奖励，不在 QUEST_COMPLETED 另发，不越过 072 抑制。

交总成在独立 H2 副本执行 `ContractPackTest` 三项：重投改点与真实抵达、实付失败回滚与发动偷窃、双向兑换及提交后实卡队首。本组仅静态核对，不运行测试。未覆盖转移、断线兜底、并行判定与 070/072 多卡组合。
