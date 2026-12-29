# 任务决斗及任务释放 Boss 事件接入

后续调查批已为 INVESTIGATE / RESOLVE_INVESTIGATION_CARD 接入调查来源释放事件及卡片状态；本页的验证数字与未覆盖范围保留为当批历史记录。最新边界与测试见 [调查及调查卡事件接入](调查及调查卡事件接入说明.md)。

日期：2026-10-10。本批仅接入 QUEST_DUEL 与 QUEST_RELEASE_BOSS。沿用原行动事务、先锁对局、GameOperationEventScope 单 FIFO、同步分发、requestId 原响应重放和最终响应合并。不迁移新的正式任务目标，不修改房间、地图、玩家主动掷骰交互及任务玩法。

## 真实变化与事件

| 实际事实 | 事件 | 关键身份和数据 | 边界 |
|---|---|---|---|
| 决斗实际消耗满社交 | SOCIAL_SPENT | 来源任务实例/配置，支付前后社交，实际负变化；source=QUEST_DUEL_PAYMENT | 零变化不发布；仍使用原资源事件分发 |
| 胜者实际获得对手声望 | PRESTIGE_GAINED | 受影响玩家为胜者，实际声望前后值；source=QUEST_DUEL_TRANSFER | 不将任务奖励混入转移量 |
| 对手实际失去声望 | PRESTIGE_SPENT | 受影响玩家为对手，实际前后值和负变化 | 与上一条关联同一个操作；最多转移2，只有实际转移才发布 |
| 两次判定后的决斗结果 | QUEST_DUEL_RESOLVED | playerQuestId、questId、questCode；attackerPlayerId、defenderPlayerId；双方属性、attackerCheckLogId、defenderCheckLogId、最终数值、stolenPrestige | resultType=SUCCESS/FAILURE/DRAW；明确仅审计 |
| 任务真正新增反派实例 | QUEST_BOSS_RELEASED | 来源任务实例/配置，gameBossId、bossId、bossCode、releasedByPlayerId、实际status；source=QUEST_RELEASE_BOSS | 仅created=true发布；明确仅审计 |
| 判定及任务完成引发的真实奖励/完成 | 前批资源、ITEM_ACQUIRED、候选及QUEST_COMPLETED等 | 沿用原权威奖励入口、真实受影响玩家与来源任务实例 | 不由本批服务重复计算或发布 |

所有事实仍使用 game_event_log。原操作的 operationId、actionType、actorUserId、轮次、turnSeq、stateVersion 和连续 eventSequence 保留。防守方支出/奖励的 playerId 是防守方，actorUserId 仍是原请求者；不能把双方变化都归给操作者。

请求参数无效、不是同格目标、跨局、没有进行中任务、资源不足或事务失败，不留下决斗失败/成功事件和幂等成功记录。平局保持原规则：发起者没有获胜，不转移声望、不推进原决斗任务；审计单独标记 DRAW，现有HTTP结果仍为 QUEST_DUEL_FAIL。

## 唯一记录与发布位置

- QuestDuelActionServiceImpl：实际社交支付后入缓冲；两次原 performCheck 完成后重新读取双方资源，保存实际声望转移和结果，再保留 triggerQuest(QUEST_DUEL)。支付和转移写入必须影响1行，零费用/零转移不进行虚假写入。
- GameCheckLogMapper.selectLatestByContext：在对局锁内按 gameId、playerId、当前版本及 QUEST_DUEL_ATTACK/DEFENSE 独立来源定位最终判定日志，校验返回结果与日志一致。不是扫描全局最近记录，不解析日志文本。
- GameCheckServiceImpl：仍独占原最终 game_check_log 写入及 GameCheckCompletedEvent 发布；本批没有再发布这些判定、CHECK_SUCCESS 或 CHECK_RESOLVED。新结果事件只引用双方真实日志。本批不把自动重掷逐次事件化，不改变自动判定算法或重掷规则。
- BossRuntimeServiceImpl.releaseBossResult：返回内部 BossReleaseResult(boss, created)，插入必须影响1行、生成主键并能读到属于本局及正确配置的实例；即时效果后重读最终详情。已有实例返回created=false，不重新执行即时效果。
- QuestReleaseBossActionServiceImpl：仅对真实新增实例加入 QUEST_BOSS_RELEASED，随后保留原 RELEASE_BOSS 任务结算。原显式选择已释放Boss的任务请求仍拒绝，不改变玩法。
- QuestActionEvents.record：结构化快照进入原操作缓冲；Handler不重复发布。
- QuestRewardItemEventService.flush / StructuredGameEventServiceImpl：仍是原事务内唯一实际发布与分发路径；任务奖励保持前批唯一入口。

## 判定后的资源与响应

原决斗在两次判定之后仍使用旧玩家声望，可能覆盖 ANY_CHECK 等同步附加奖励；又将支付前满社交传入通用结算，可能把社交恢复。现在转移和奖励都使用最新数据库资源。

QuestRewardContext 的内部 conditionSocialPoints 只用于 QUEST_DUEL 的满社交条件依据；资源写入仍使用支付及附加效果后的真实社交。其他任务的条件和结算不采用该覆盖值，不添加HTTP请求字段。

真实目标查询还复现了防守方任务更新被混入发起者列表、触发“任务归属或任务记录不存在”的问题。GameOperationEventScope 增加按受影响玩家收集的内部重载，原判定监听和结构化分发使用它：双方照常结算并记录事件/日志，但请求响应的 questUpdates 只包含请求者任务。防守方刷新自己的任务查询能恢复完成目标；双方资源仍进入最终 playerViewState。没有冒用发起者身份查询对方任务，没有放宽查询归属校验。

任务更新、日志、真实资源、目标展示和声望胜利通过现有合并机制进入本次响应；展示不再次结算。事件分发产生的新奖励不能被早先资源快照覆盖。相同requestId原请求重放首次完整结果，包括当时的目标和版本；刷新后新操作用最新版本与新ID。

## 审计与推进边界

QuestGameEventDispatcherImpl 在查询目标配置之前明确跳过 QUEST_DUEL_RESOLVED、QUEST_BOSS_RELEASED。即使有人误配启用事件目标，也不能推进或再次奖励原任务。这不是依赖“目前没有配置”。

原 QUEST_DUEL 与 RELEASE_BOSS 任务触发器继续唯一推进；原判定监听、任务生命周期和奖励规则不变。资源事实继续沿用已存在的结构化分发能力，不迁移更多正式目标。接取前事实保护仍由原FIFO和markQuestAccepted处理。

## Boss 即时效果与共享服务

已读释放效果处理器：

| 反派 | 实际释放时处理 | 本批资源事件 |
|---|---|---|
| 梦魇之月 | 恐惧与永夜登记日志；真实判定在后续时机 | 无即时金币/声望/社交支付，不伪造 |
| 无序 | 混沌之王登记；创建隐藏谐律之源的待选择效果 | 同上；不把后续玩家选择或回合效果算本次支付 |
| 黑晶王 | 税收和封锁规则登记，未立即征税/扣封锁费用 | 同上 |
| 虫茧 | 渗透规则登记 | 同上 |
| 提雷克 | 团队属性运行规则登记 | 同上；不是立即修改金币/声望 |
| 星光 | 为其他有伙伴的玩家写伙伴失效效果；借技能规则登记 | 同上；隔离测试验证真实失效记录及回滚 |

当前释放处理器没有直接写入金币、声望或社交的即时增减，本批没有从日志推算资源，也没有把以后发生的奖励记为释放奖励。伙伴失效、隐藏待处理效果等非资源事实尚未全面事件化；Boss释放事实的status是即时处理后的实例状态。

共享服务另被 InvestigationRewardServiceImpl 调用。原 releaseBoss 的两个签名及GameBossVO契约保留，内部委托 typed result，插入检查对共享调用也生效，但不在公共服务发布任务释放事件。调查不会被错误标记为任务释放；调查和整个Boss系统不是本批事件覆盖范围。

## HTTP兼容

不新增HTTP路径、请求字段或响应字段；内部 created 和 conditionSocialPoints 不外露。仍POST /api/v1/games/{gameId}/actions，Bearer认证。以下ID是示意，须使用本局实际任务/玩家/配置身份。

```json
{"playerId":2,"stateVersion":1,"requestId":"duel-001","actionType":"QUEST_DUEL","payload":{"questId":901,"targetPlayerId":4,"attributeType":"MAGIC","targetAttributeType":"MIND"}}
```

```json
{"playerId":2,"stateVersion":2,"requestId":"release-001","actionType":"QUEST_RELEASE_BOSS","payload":{"questId":903,"bossId":21}}
```

bossId仍可省略，沿用原服务选择未释放且启用Boss的规则。决斗仍由服务端执行两次原自动判定，不转成客户端主动掷骰。平局沿用QUEST_DUEL_FAIL；Boss沿用QUEST_RELEASE_BOSS。读取questUpdates、objectives、logs、playerViewState及原可用行动字段；对手用自己的查询刷新任务。

错误继续使用原 PARAM_INVALID、ACTION_NOT_AVAILABLE、RESOURCE_NOT_ENOUGH、版本错误、REQUEST_ID_CONFLICT。写入异常整体回滚，不返回成功事实。原样网络重试复用完整原请求和ID，即使旧版本已变化仍返回首次结果；改内容复用同ID仍冲突。

## 验证

本次修改前实际全量基线：306项，305通过、1失败，0错误/跳过，归档 target/verification-quest-duel-boss-baseline。唯一失败为 ItemSpecialEffectCoverageTest.everyOfficialSpecialEffectHasAHandler，缺少 SOMBRA_CRYSTAL_HEART、STORYBOOK_AFTER_QUEST_MAGIC_REVEAL、WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE；本批不补占位处理器、不删除断言。

防守方任务归属错误的修复前实际失败证据单独保存于 target/verification-quest-duel-boss-ownership-beforefix；不是引用历史报告或将此问题隐藏在mock查询下。

本次最终实际结果（不是引用前批报告）：

| 验证 | 结果 | 报告 |
|---|---|---|
| H2隔离Mapper/事务及聚焦单元回归 | 262项全部通过，0失败/错误/跳过 | target/verification-quest-duel-boss-h2 |
| 独立MySQL8.0.46/InnoDB | 213项全部通过（本批所在事务夹具144，074/待判定回归69） | target/verification-quest-duel-boss-mysql |
| 完整测试 | 343项：342通过、1失败，0错误/跳过 | target/verification-quest-duel-boss-full |

对照本次修改前306项实际基线，新增37项，没有新增最终失败。全量Maven返回非零，唯一失败仍是上列三个道具处理器覆盖缺口，不能称全量通过。开发中发现的测试适配错误及防守方目标归属问题已修正后重跑；没有删原断言或补占位处理器。

覆盖包括：实际社交费用及零费用，成功/失败/平局和0/1/2/5声望的实际转移；双方真实判定日志身份/不同受影响玩家及连续顺序；双方ANY_CHECK道具/资源奖励不被覆盖、各自真实目标查询；新Boss/已有实例/原签名兼容、真实星光即时效果、插入零行/缺主键/缺详情；误配审计目标不推进；事件分发奖励进入响应/胜利及后续失败回滚；原样并发重试和旧版本重放；晚期事件SQL失败回滚判定、Boss、即时效果、道具、双方资源、任务、目标消费、弃牌、版本与幂等，随后原请求可重试。原074、判定维护/取消版本联动、分页及既有支付/刷新/交换回归在聚焦和全量测试中执行。

执行命令（使用JDK17，JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8）：

```powershell
.\mvnw.cmd -q '-Dtest=PartnerRecruitEventTransactionTest,Quest074LifecycleDatabaseTest,QuestTerminationServiceImplTest,QuestGameEventDispatcherImplTest,GameOperationEventScopeTest,ItemSecondaryEventTransactionTest,PendingCheckServiceImplTest,Quest052EventDatabaseIntegrationTest' test
# 只使用已核验的独立实例，不填写运行库地址。
$env:ES_PENDING_ISOLATED_MYSQL_URL='jdbc:mysql://127.0.0.1:33317/'
.\mvnw.cmd -q '-Dtest=PartnerRecruitEventTransactionTest,Quest074LifecycleDatabaseTest' test
Remove-Item Env:ES_PENDING_ISOLATED_MYSQL_URL
.\mvnw.cmd -q '-Dspring.sql.init.mode=never' '-Des.room.character-selection.initial-delay-ms=3600000' '-Des.game.pending-check.initial-delay-ms=3600000' test
```

独立实例已核验端口33317、MySQL8.0.46及InnoDB，并正常关闭。22个本批源码、映射、测试和文档文件通过UTF-8严格解码检查。

隔离夹具执行真实行动事务代理、幂等账本、判定最终日志/同步监听、任务触发器、目标查询、Boss及即时效果Mapper和事件SQL。判定准备数值/骰点固定以稳定覆盖胜负和平局；部分地点/条件/技能与视图使用明确隔离替代，不代表全部卡牌技能重新验证。事件CHECK约束注入后比对双方资源、任务/目标进度、消费、实卡、Boss、即时效果、弃牌、版本、事件和幂等，验证真正整笔回滚，不只是方法抛异常。

未对运行服务进行HTTP联调，不启动运行服务、不部署；完整测试中的既有地图MockMvc只读本机配置，禁用SQL初始化及后台扫描。MySQL使用127.0.0.1:33317独立实例和随机隔离schema，不连接运行库造数据；H2结果不等同于MySQL或HTTP验证，也不代表生产完整外键及配置验证。

## 修改与部署前提

源码/映射（相对src/main/java/com/ariaplume/es）：

- history/constant/GameEventTypes.java；history/service/GameOperationEventScope.java；history/service/impl/StructuredGameEventServiceImpl.java。
- quest/event/QuestGameEventDispatcherImpl.java；quest/event/QuestActionEvents.java；quest/listener/QuestCheckCompletedListener.java。
- quest/service/impl/QuestDuelActionServiceImpl.java；quest/service/impl/QuestReleaseBossActionServiceImpl.java；quest/service/impl/QuestTriggerServiceImpl.java；quest/service/result/QuestRewardContext.java。
- game/mapper/GameCheckLogMapper.java；src/main/resources/mapper/game/GameCheckLogMapper.xml（新增只读定位查询）。
- boss/service/BossRuntimeService.java；boss/service/impl/BossRuntimeServiceImpl.java；boss/service/result/BossReleaseResult.java（新增内部结果）。
- src/test/java/com/ariaplume/es/partner/action/PartnerRecruitEventTransactionTest.java（复用原隔离设施与原断言）。
- 文档：本说明、前两批任务事件交接、事件框架进度、两份API文档。

QuestGameActionHandler、HTTP DTO、骰子服务、初始化与迁移SQL没有修改。不新增数据库表/列，不追加本批迁移或DDL回退脚本。新增事件名/metadata使用现有结构，新增Mapper查询不改变数据库结构。

未清理运行数据、执行运行库迁移、打包上传、部署或运行HTTP联调。统一部署前仍须备份并核对history_event_schema、event_driven_quest_phase1、fix_phase2/preflight、pending_game_check_schema、quest_074_continuous_lifecycle两列及既有回退方案；同时核对game_boss的uk_game_boss_once(game_id,boss_id)唯一约束。不能把测试夹具当作迁移或宣称运行库已迁移。

回退本批仅回退对应程序制品，保留此前其他改动及历史事件；没有本批DDL回退。剩余未全面接入：Boss其他行动/调查释放、主动伙伴/角色技能、偷窃、回合、自动判定逐次重掷事件、Boss即时非资源状态及其他未迁移任务。本批不是整个事件框架或全部任务完成。
