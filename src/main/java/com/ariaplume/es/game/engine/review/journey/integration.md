# 行旅任务接线（未审核 UNREVIEWED_LOCAL）

- @Service JourneyQuests implements ReviewModule，key=journey，无新 action。使用原 fact：QUEST_ACCEPTED、ARRIVE_CELL、TURN_ENTERED、TURN_COMPLETED、QUEST_COMPLETED。仅经 QuestPackSupport.advance 发送正增量，普通任务均须原 SUBMIT_QUEST 手动提交。
- 已静态核对总成：EngineFacts 同步传 resultType；QuestPackRules.freeze 将 030 的 required_max_turns_after_accept 置零，064 的 reward_prestige 置零。EngineQuests 对本批使用独立事实校验，跳过 002 原 EVERFREE 地点限制，达标冻结 packEvidence，END 达标下个本人回合才可提交。QUEST_ACCEPTED 按本人唯一在手同码实卡及本回合核验。QUEST_COMPLETED 用 playerQuestId、questId、questCode、rewardSuppressed，核对实际冻结依据。
- 已静态核对调查组：InvestigationReviewService.rule 在 059 的原调整上相加 JourneyQuests 的 public int investigationDelta(long game,long player,long cellId)，只加一次，预览、冻结、确认同源。059 仍由原 partnerquests 处理。

## 本地判定口径（未审核）

来源：桌游二代扩展与补丁1.53.xlsx 的任务和道具页、本局准入副本及本轮约定。实例状态放在 game_runtime_effect，source_code=QUEST_JOURNEY，按 game/player/playerQuestId 隔离，不新增表。接取记录执行号水位，后续只认本次操作本人成功的 POSITION、TURN_ENTRY、TURN_COMPLETION 真实执行号。放弃、终止、转移停用旧追踪，新领取不沿用；提交后只读归档，072 抑制时不转移、不减难。

- 002：地图 cell_code 的 A/B 数字区码包含建筑。接取时在 A 或之后经过 A 算起点，进入 B 的实际落点核对 HAND / EQUIPPED 实卡的有效分类为乐器，无须格名、全程同一件或消耗。B 内换格不算新进入；进 B 无乐器需重新从 A 出发。
- 030：接取回合不计；其后两个本人回合内，只计 MOVE、FOREST_MOVE 成功变格。铁路、原地、瞬移和跨缝技能不算。每步用有效最低心灵决定 8 / 12，保留 steps、targetSteps、lowestMind 证据；低心灵满 8 时 details.forceComplete=true，原链冻结实际步数，不补虚假四步。第二回合 TURN_COMPLETED 尚未达标才调用 EngineQuests.terminate(...,false,"TIME_LIMIT_EXPIRED")，不扣主动放弃费用。
- 053 TREE_OF_HARMONY、060 EQUALITY_TOWN：均 -3，按 014 的完整个人回合口径，须接取后的本人回合进入时已在该格，直到真实结束未离开。054 ROYAL_CITY -2，055 GRIFFONSTONE、056 YAKYAKISTAN、057 HIPPOGRIFF_KINGDOM、058 DRAGON_LANDS 均 -4，凭实际抵达。主动提交后按本人具体 cellId 永久生效，重复同格取最强一项，不叠加。
- 064：本人实际抵达时按全场折合声望（含本人）取最高，同格另一玩家并列可选，按 turn_order、id 固定一人，不因后来分数变化重选。基础奖励 basePrestige=0。提交时用 EngineOpponentTargets 和实际余额复核，受保护或声望为零则说明原因，不改选、不补发；否则同一事务严格转移 1 声望，来源 QUEST_JOURNEY_PHOTO。它是独立转移，不计为模板声望奖励。

## 读取与验证

player-view.engineState.partnerReview.journey：quests 按实例列出实际状态；002 的 originCellId / hasInstrument；030 的 acceptedTurn / deadlineTurn / currentTurn / counting / steps / targetSteps；停留的 entryTurn / entryCellId / eligible；064 达标时 targetPlayerId。investigationDeltas 按格返回已生效负数，lastPhoto、lastRace 按已有归档显示结果。只读不写入。

JourneyPackTest 仅 4 项交总成隔离 H2：002 进入非 EVERFREE 的 B 建筑及 054 提交后减难；030 低心灵第八步与原请求重放、任务和目标明细均 8/8；060 离开再回及 030 第二回合超期；064 并列与提交重放。前置使用原隔离建局、实卡夹具和位置入口，不改模板。未覆盖全部地点、072 抑制、保护、牌转移、离线及超时排列。本组只做静态自查，不代表 H2 已通过。
