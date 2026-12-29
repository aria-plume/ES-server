# 062 魔法对决接线（UNREVIEWED_LOCAL，未审核）

仅本地。总成注入 @Lazy com.ariaplume.es.game.engine.review.duel.QuestDuel，key=questDuel；以下签名均 public 实例方法。只注册 OFFICIAL_QUEST_062，PUBLIC，目标 1，达标由 QuestPackSupport.advance 推进，未恢复旧反派任务。

1. 原 /actions：QUEST_DUEL 仅传 questInstanceId、targetPlayerId、attributeType。发起者扣满社交一次，先入防方 OPTIONAL / QUEST_DUEL_ATTRIBUTE。PendingDispatcher 按 kind + source 精确注册 PendingHandling resolve(PendingRequest r)。原 RESOLVE_TURN_START_EFFECT 仅队首本人可提交 rewardId + cardId 或 rewardId + abandon=true。分组在 PendingContext.afterClose 里同时 prepare + serverDice.begin 两次；勿由总成再次 begin。只回本人 pendingCheck，另一方从 player-view 恢复。
2. 选属性默认 MAGIC（主动放弃、离线托管或 120 秒到期）。EngineMaintenance.advance 对正常头 head 的 offline 判断加 || duel.attributeDue(head)，签名 boolean attributeDue(Map<String,Object> head)，仍经 resolveOfflineHead；防止未选无限占用。EngineGameFacade、EngineQueries 可用 String actionBlock(long game,long player,String action) 禁止此队首期间插入整理等其他操作，防方仅 RESOLVE_TURN_START_EFFECT；普通回合、他人代操作、技能资格均不放宽。
3. EngineCheckContext.damage 放行 businessType=QUEST_DUEL，sourceType=V2_QUEST_DUEL，action/trigger=QUEST_DUEL，businessSourceId=任务持有实例，questId/playerQuestId 均 null。valid 在状态、版本及 damage 校验后、限制当前行动人之前对该业务直接 return duel.validCheck(c)。public boolean ownsCheck(PendingGameCheck c) 匹配持久化双方 checkId、玩家、任务实例，损坏准备 JSON 仍能取消。public boolean validCheck(PendingGameCheck c) 另验快照、原始属性、身份、局、回合、位置、MIDDLE、任务/实卡、个人回合；须与外层 context.valid 的版本、轮次、截止校验配合。
4. EngineChecks.finish 映射 V2_QUEST_DUEL 日志为 QUEST_DUEL，pending.complete 和 record 后仅调用一次 void checkResolved(PendingGameCheck c)，不走 V2_QUEST 或伙伴特殊判定。保持 EnginePendingVersions.increment 在合法时同步另一方，不能在第一方完成即解除绑定。EngineRerolls.confirmationReason 与 boss.ownsCheck 同分支加入 duel.ownsCheck；防方本人可确认，仍按原本人回合重投/技能规则，不允许冒用。
5. ReviewRuntime.foreignCheck 将 duel.ownsCheck 加入判断；一方已确认也不得 END/其他普通行动绕过。EngineMaintenance.advance 最后离线自动 END 前必须 !review.waitingCheck(gameId)。保留 EngineCheckFacade.maintain 对单条超时原 fallback，按真实 checkId 一条条完成；未决的连接变更走 EnginePendingVersions，不重建。EngineCheckFacade.cancel 在原取消事务及 scope 内调用 void checkCancelled(PendingGameCheck c) 关闭同组未决另一方，禁止凭损坏判定转移声望。若另有维护取消路径同样调用。无其他新路由。
6. 归属内测试 DuelPackTest，交总成统一纯内存 H2 执行，本组不跑 Maven 或测试。

## 本人视图与临时规则（未审核）

- player-view.engineState.partnerReview.questDuel：reviewStatus=UNREVIEWED_LOCAL。本人持有 062 时返回 questInstanceId、attributes、socialCost、canStart、unavailableReason、targets[]（targetPlayerId、canExecute、unavailableReason）。仅同格非本人可选，沿用 EngineOpponentTargets 保护及 EngineSocialCosts 满社交定义，余额须正，发起时仅扣发起方一次。仍以原 availableActions 及锁内复验为准。
- 双方通过 duel.stage 恢复 WAITING_ATTRIBUTE / CHECKING / SETTLED / CANCELLED。防方选择前不显示攻击属性，也不生成骰。防方按本人队首的 attributeType 选 cardId，1 至 6 依次为 STRENGTH、SPEED、SOCIAL、MAGIC、CHARM、MIND。放弃仅表示使用默认 MAGIC，托管或超时同样处理。队首时限与待骰时限独立。
- 双方待骰由 game_runtime_effect 内的实例、实卡、回合、位置、队首、属性和成对 checkId 绑定；CHECKING 只返回 ownCheckId 及双方确认状态。只向本人原判定路径提交自己的 requestId、当前 stateVersion 和 authorizationRound，另一方操作后刷新；重连不重扣、不重出点。单人判定 success 非胜负，双方完成后才比较最终值。
- 结果 outcome 为 ATTACKER_WON、DEFENDER_WON 或 TIE。胜者从败者转移 min(2,实际声望)，非系统奖励，原 SUBMIT_QUEST 不重复转移；平局无转移。攻胜以 QuestPackSupport.advance 真实事实锁定，仍待本人主动提交；守胜/平局用原非自愿终止，任务实卡离栏，不另扣放弃费。损坏取消按 CHECK_CANCELLED 关闭双方绑定，任务失效，不转移、不退已付社交。
- 4 个用例：攻胜且守方后确认（含权限、版本、幂等、低余额与真实提交），默认魔法守胜且攻方超时，平局，准备快照损坏取消。测试仅夹具设置面板、余额、位置、时间或损坏条件；平局临时固定服务端随机源后还原。未覆盖真实断线重连、全技能组合、HTTP 和 MySQL。
