# CORE_9现有卡勘误接口交接

2026-12-10另有已批准的窄范围数值勘误：110丹青基础力量1、1015拖车装备固有负重+2。见[配置增量及小专项结果](CORE_9丹青拖车数值勘误.md)。下文保留2026-12-06批次原范围和记录，不能据此覆盖其他卡面或技能规则；未部署、不改客户端。

日期：2026-12-06。范围仅017、018、021/022、1018；1017只回归。本地实现，尚未部署，Godot未修改。无新增接口、响应字段或表，不扩卡，不开放1008提琴。配置增量与业务JAR必须由后续另行审核发布；本批不打包或联系运维。

仅支持EVENT_V2 / CORE_9_PUBLIC_SHOP，不开发旧批次兼容或回填。地图标签是公共地图配置；任务/道具展示文字仍服从本局冻结副本，既有副本及历史回执不批量改写，新建副本读取修正后的模板。

## 017暖炉夜

继续使用公共地图1的 `PONYVILLE_BUILDING` 标签。可提交七格为A2暮光城堡、A4甜苹果园、A6友谊学院、A7云宝家、A13方糖屋、A16时装店、A18小蝶家。A9集市、A10市政厅及普通格不符合。

`GET /api/v1/games/{gameId}/map` 的 `data.cells[].interactionTags` 是字符串数组；任务查询的当前位置条件和 `SUBMIT_QUEST_ITEM` 执行均使用同一标签。动作中没有按格子主键补例外，不改道路、物品费用或奖励。任务达标只锁定为READY_TO_SUBMIT；仍通过SUBMIT_QUEST正式领奖。

## 018共度难关

正式 `questName` 为“共度难关”；`locationText` 为“韵律之树（B22）”。公共地图B22仍叫韵律之树，规则标签仍为 `TREE_OF_HARMONY`。B16旧城堡不是目标。

任务板 `data.offers[]` 与个人任务 `data.quests[]` 的这些展示字段来自配置副本；任务更新沿用现有DTO，只在实际存在的字段中表达名字和条件，不虚构新的locationText字段。叙述中“到达谐律之树”保留，不全局改词、不重绘牌面。携伴、到达、达标锁定、手动提交与奖励规则不变。

## 021/022满社交

唯一资格：本人当前个人回合内，在准备扣费前没有实际花过社交点。依据当前对局、玩家、turn_seq、事件metadata.personalTurnNo、SOCIAL_SPENT的真实负变化及source判断；TURN_REFRESH下调不是行动支出。零费用无支出事件，回滚操作没有已提交事实；上回合和他人支出不污染。额外个人回合重新判断。

不比较剩余社交与有效六维、不从余额差推导支出。花过后补满仍不可判定；本回合接任务实际扣1社交，所以本回合不能再判定。允许时只扣当前实际剩余社交，一次扣清，不按面板值扣。

沿用以下协议：

| 入口 | 实际资格/费用字段 |
|---|---|
| player-view | `data.engineState.availableActions[]`中QUEST_FULL_SOCIAL_CHECK的available、reason、reasonText；没有新增独立错误码字段 |
| GET checks/preview | `data.canStart`、`unavailableReasonCode`、`unavailableReason`；合法预览的`socialCost`为实际剩余点 |
| POST actions | actionType=QUEST_FULL_SOCIAL_CHECK；payload保留questId、可选playerQuestId、attributeType、diceProtocol=SERVER_DICE_V1 |
| actions准备回执 | `data.pendingCheck.socialCost`为本次基础扣费；`remainingSocial`为扣后值；首点仍读currentRoll |
| confirm及旧roll | 只结算已准备判定，不再收原费用；原requestId按完整原请求体重放原回执 |

预览不扣费、不出点。022任选属性未选时，若其他资格满足，`canStart=false`且`unavailableReasonCode=ATTRIBUTE_REQUIRED`；保留socialCost、attributeOptions，attributeType和attributeValue为null。它不是“本回合花过社交”。021是固定MIND。

若本回合已支出：预览返回统一成功包装，但data.canStart=false、unavailableReasonCode=RESOURCE_NOT_ENOUGH、unavailableReason=“本个人回合已实际花过社交点，不能发起满社交判定”；这个拒绝投影沿用现有行为，socialCost、属性与stateVersion可能省略，不补null。正式准备则返回原RESOURCE_NOT_ENOUGH业务错误，资源、版本、待骰和幂等成功记录均不改变。阶段、待骰、暂停及FIFO限制仍照旧检查。

1017使用后六维即时+1，不补当前速度/社交：例如原3/3社交用药后为3/4，若未花社交仍可判定且仅扣3；先从3速度走一步剩2，用药后面板4但剩余仍2。下一个有效个人回合才按正常刷新使用药剂加成。不为满社交判定增加补点逻辑。

## 1018马蹄铁

仅玩家可见itemName从“蹄铁”改为“马蹄铁”。itemId=1018、价格、实卡数量、装备类型、原图映射和团队力量+2不变。客户端应按已有稳定身份映射卡图，不以显示名变更创建新卡。

## 配置交付与边界

结构迁移：无。需要单独审核的最小配置增量：

1. `src/main/resources/db/core9_card_errata_20261206_preflight.sql`只读核对。
2. `src/main/resources/db/core9_card_errata_20261206.sql`仅给地图1的A2/A6/A7补标签、改018两项文字、改1018名称。

脚本以map_id和cell_code及原名称/标签核验，不硬编码格子主键；要求显式确认库名和停写。已有正确值重复执行跳过，不重复拼标签。保留其他标签、updated_at以及其他所有配置字段；既有局内副本不更新。目标身份或原文冲突时整笔事务回滚并停止，不能重导formal_map_seed/quest_test_seed来升级。

SQL使用原生MySQL客户端的DELIMITER和临时存储过程，执行身份需有创建/执行/删除该过程的权限。失败可能保留该命名过程定义；须先检查错误及实际数据，不能--force忽略错误。过程内DML有回滚保护，DDL不在回滚承诺内。成功会删除过程。已提交后的回退须按本次实际前值审核；不能无条件删除原本就有的标签或回写旧局副本。

完整真实HTTP与服务级投影见[隔离样例](CORE_9现有卡勘误_隔离样例.md)，测试结果和未验证项见[验收记录](CORE_9现有卡勘误_验收记录.md)。本批不修改公开观战、伙伴、胜利或任务结算体系。

需要用户决策的点：本轮未发现。
