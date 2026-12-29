# CORE_9 伙伴招募与遣散

本地新架构交接，尚未部署：[伙伴系统解耦V1](伙伴系统解耦V1_接口交接.md)。逐方式支付与队伍生命周期拆分，动态身份/容量、通用伙伴主动登记和判定续接不代表扩卡。2026-12-16后续仅开放天琴故事书持有、飞板璐滑板支付、甜贝儿蝴蝶结支付，见[六伙伴特殊招募](CORE_9六伙伴特殊招募_接口交接.md)；仍只六位正式伙伴，不开羁绊或技能。原解耦验收与本轮分开。

2026-12-15内部实现调整：[统一技能分发与奖励调整V1](CORE_9统一技能分发与奖励调整V1_接口及验收.md)。原HTTP契约、费用、候选及ACTIVE时序不变；本地未部署，未修改客户端。

2026-12-13公共表现增量，本地未部署：大麦实际兑现/打工加奖、天琴实多翻、起司派实减费、飞板璐实刷新用PARTNER_EFFECT_APPLIED独立事件；甜贝儿仍只有REROLL_AUTHORIZED，新增来源卡身份而非再发一条飞卡。原资格/次数/费用和伙伴状态不变，见[专项](公共操作同步_技能接取购买_接口交接.md#伙伴实际效果)、[服务级样例](公共操作同步_技能接取购买_隔离样例.md)。不新开羁绊，未改Godot。

新偷窃V1本地扩展，未部署：成功偷伙伴只选ACTIVE/PENDING_ACTIVE真实实例，同一实卡先转入待领奖；明确领取后建立本人PENDING_ACTIVE实例，不触发招募付款或招募类任务。满栏只走原合法整理/独立遣散（仍2社交），不自动替换；放弃只弃已选卡、不退原主。原招募契约不变，见[偷窃选择/领取专项](CORE_9新偷窃_接口交接.md#成功选卡与正式领取)。

2026-12-07历史批次说明：[八种道具](CORE_9八种道具接入_接口交接.md)当时未开放滑板招募，历史证据保持不变。当前三条新增替代方式以[2026-12-16专项](CORE_9六伙伴特殊招募_接口交接.md)为准，仍由recruitConditions逐方式canExecute决定，不根据道具已入池自行推断。

2026-12-05 本地纠正：大麦 `APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1` 是既有打工加成，虽原配置分类为 BOND，新局本人候选 `skills[].runtime_enabled` 为 true，公开候选 `face.skills[]` 包含同一 effect_id；不表示新开放羁绊或技能按钮。其他未开放羁绊仍禁用，PENDING_ACTIVE 仍不加钱。接口、支付和状态时序不变；[隔离样例及验证边界](CORE_9正式版清理_四项修正验收.md)。未部署、Godot 未修改。

公共展示以[轮询专项定稿](公共操作同步_接口交接.md)为准：每秒单请求增量补读，首次/失效才恢复轻量流程，player-view仅带游标。仅四类投骰和关联奖励公开，正式领取才是实得；无推送接口，不改变本文件原业务权限或费用。本批未部署，不改Godot。


状态：本地实现，隔离验收，**尚未部署**。后端文档，不代表 Godot 已接入。

2026-12-03 新增[公共操作同步](公共操作同步_接口交接.md)本地候选：已翻候选通过独立公共源全局可读，但逐方式资格、手牌杂物支付、独立遣散、本人FIFO权限及费用均不变；不能用明牌代别人招募。领取/放弃只记实际变化，原请求重放不重复发布。本批公共同步未部署，不覆盖此前伙伴版本独立部署记录。

## 2026-11-27 HTTP样例勘误（不改业务）

[修正样例](服务端权威投骰_隔离HTTP样例.md)保留四业务actions完整请求/统一响应。首次出点读取`data.pendingCheck.currentRoll.effectiveDice`；reroll/draw的data直接是PendingCheckVO，授权WAITING_DRAW时currentRoll省略，draw之后才有新点；confirm是最终结算结构。红方技能后读取`data.playerViewState.engineState.pendingCheck`或刷新GET /checks/pending的data。旧workPrepared/questPrepared不是完整actions，旧forestAfterReroll实际为draw后，不能按旧键名猜层级。

仅新增隔离HTTP取样、断言及交接，原发布JAR无需重打，历史证据不覆盖，未部署或线上验收。

## 2026-11-27 服务端权威投骰候选（未部署）

本轮四业务的新UI协议见 [服务端权威投骰交接](服务端权威投骰_接口交接.md) 和 [真实隔离HTTP样例](服务端权威投骰_隔离HTTP样例.md)。新能力serverDiceVersion=1，准备显式选择SERVER_DICE_V1，服务端出点后confirm不上传dice；甜贝儿先reroll再draw，旧实例继续旧roll。森林无属性难度、铁路不投骰；招募只产生FIFO候选，不自动入队。伙伴招募/遣散/待生效、任务提交及已有玩法保持。本地候选尚未部署或线上验收，不修改Godot。

## 请求入口与版本

所有路径均需 `Authorization: Bearer <accessToken>`。

| 路径 | 字段及用途 |
| --- | --- |
| `GET /api/v1/games/{gameId}/player-view` | 有 `data.engineState.partnerRecruitmentVersion=1` 才启用本版。查看 `stateVersion`、`engineState.pendingReward`。本人是队首所属玩家时，才有私有候选、方式和选物实例。 |
| `GET /api/v1/games/{gameId}/partners?playerId={playerId}` | 仅本人可读，`data.stateVersion` 与列表同快照；`data.dismissal` 是整组资格，每个 `partners[i].dismissal` 是该实例资格。 |
| `GET /api/v1/games/{gameId}/available-actions?playerId={playerId}` | `DISMISS_PARTNER` 的 `available` 表示是否至少有一位能遣散；费用、原因码及实例取 `/partners`，不以客户端计数代替。 |
| `POST /api/v1/games/{gameId}/actions` | 保持外层 `playerId`、`stateVersion`、`requestId`、`actionType`、`payload` 和 `Result` 包装。 |

ID、版本和 `conditionIndex` 为 JSON 整数，ID 为正；`conditionIndex` 从 1 开始，使用服务端返回值，不从数组下标计算。配置中未准入的行若没有可提交编号，`conditionIndex=null` 且灰态。网络结果未知时原样重试同路径、同 ID、同请求体（包括旧版本）；版本冲突后刷新，重新确认后用新 ID。旧回执不覆盖更高版本的状态。

## 逐方式资格

`recruitConditions[]` 仍保留旧配置键；新增键如下。以每行 `canExecute` 控制按钮，不使用旧候选级 `canExecute`（其旧含义兼容原子替换）。`conditionSatisfied` 包含方式、条件、资源；`requiresOrganization` 表示方式满足但伙伴栏仍满。满栏时，前端用 `/partners` 判断能否独立整理。

| 字段 | 类型 |
| --- | --- |
| `conditionIndex`、`method`、`displayText` | 整数或 null、稳定字符串、中文方式标签 |
| `conditionSatisfied`、`requiresOrganization`、`canExecute` | 布尔 |
| `unavailableReasonCode`、`unavailableReason` | 字符串或 null |
| `cost` | 对象，`prestige`、`coins`、`social`、`itemQuantity` 为非负整数。是当前真实应付，不是客户端输入；即使灰态也可用于展示。 |
| `requirements` | 对象，`lowestEquivalentPrestige` 为布尔；`item` 可空，否则包含可空的 `itemId`、`itemCategory`，以及 `quantity`（整数）、`consumed`（布尔）。 |
| `eligibleItems` | 数组，只有杂物方式会列出可提交手牌，其他方式为 `[]`。每项含 `playerItemId`、`itemId`、`gameItemCardId`（正整数）、`itemName`（字符串）、`location`（字符串，固定 `HAND`）。 |
| `ineligibleItems` | 只读数组，仅杂物方式会列出符合类别的已装备道具，其他方式为 `[]`。身份和名称字段与可选列表相同；`location` 固定为 `EQUIPPED`，另含 `unavailableReasonCode`（固定 `ITEM_EQUIPPED`）及 `unavailableReason`（中文字符串）。不计入付款数量。 |

例：大麦两项分别是「3 声望」「5 金币」，不分组为资源与条件。以下响应只投影本批字段，实际仍包含其余原字段。

```json
{
  "code": 1, "msg": "success", "errorCode": null,
  "data": {
    "stateVersion": 41,
    "engineState": {
      "partnerRecruitmentVersion": 1,
      "pendingReward": {
        "rewardId": 70, "playerId": 11, "kind": "PARTNER", "sourceType": "PARTNER_RECRUIT",
        "canAbandon": true,
        "candidates": [{
          "cardId": 701,
          "recruitConditions": [
            {"conditionIndex":1,"method":"DEFAULT_PRESTIGE","displayText":"3 声望","conditionSatisfied":false,"requiresOrganization":false,"canExecute":false,"unavailableReasonCode":"INSUFFICIENT_PRESTIGE","unavailableReason":"声望不足","cost":{"prestige":3,"coins":0,"social":0,"itemQuantity":0},"requirements":{"lowestEquivalentPrestige":false,"item":null},"eligibleItems":[]},
            {"conditionIndex":2,"method":"COINS_SPEND","displayText":"5 金币","conditionSatisfied":true,"requiresOrganization":false,"canExecute":true,"unavailableReasonCode":null,"unavailableReason":null,"cost":{"prestige":0,"coins":5,"social":0,"itemQuantity":0},"requirements":{"lowestEquivalentPrestige":false,"item":null},"eligibleItems":[]}
          ]
        }]
      }
    }
  }
}
```

提交其中的金币方式：

```json
{"playerId":11,"stateVersion":41,"requestId":"recruit-mac-001","actionType":"RECRUIT_PARTNER_FROM_OFFER","payload":{"rewardId":70,"cardId":701,"conditionIndex":2}}
```

露娜原价 6 声望；`LOWEST_EQUIV_PRESTIGE` 允许并列最低，且仍需支付原规则的 3 声望（起司派可按规则减 1）。不是最低返回 `NOT_LOWEST_EQUIVALENT_PRESTIGE`。折合声望按原规则，不受实付折扣影响。天琴故事书、飞板璐滑板、甜贝儿蝴蝶结第二方式已在本地开放，部署后新开局冻结生效；持有与支付区别见[专项](CORE_9六伙伴特殊招募_接口交接.md)。

## 满栏后独立遣散

同个满栏候选的方式行示例：

```json
{"conditionIndex":1,"method":"DEFAULT_PRESTIGE","displayText":"2 声望","conditionSatisfied":true,"requiresOrganization":true,"canExecute":false,"unavailableReasonCode":"PARTNER_ROSTER_FULL","unavailableReason":"条件已满足，请先遣散一位伙伴","cost":{"prestige":2,"coins":0,"social":0,"itemQuantity":0},"requirements":{"lowestEquivalentPrestige":false,"item":null},"eligibleItems":[]}
```

`/partners` 响应的显示部分：`dismissal` 的 `canExecute` 是布尔，`socialCost` 是整数，两个原因字段可空。失败时可见 `INSUFFICIENT_SOCIAL`、`NOT_CURRENT_PLAYER`、`GAME_PAUSED`、`CHECK_ROLL_PENDING`、`REWARD_OWNED_BY_OTHER`、`PHASE_BLOCKED`、`GAME_NOT_RUNNING` 或 `NO_PARTNER_TO_DISMISS`。

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{"gameId":900,"playerId":11,"stateVersion":58,
    "dismissal":{"canExecute":true,"unavailableReasonCode":null,"unavailableReason":null,"socialCost":2},
    "partners":[
      {"playerPartnerId":301,"partnerCode":"BIG_MAC","status":"ACTIVE","dismissal":{"canExecute":true,"unavailableReasonCode":null,"unavailableReason":null,"socialCost":2}},
      {"playerPartnerId":302,"partnerCode":"PRINCESS_LUNA","status":"ACTIVE","dismissal":{"canExecute":true,"unavailableReasonCode":null,"unavailableReason":null,"socialCost":2}},
      {"playerPartnerId":303,"partnerCode":"SWEETIE_BELLE","status":"PENDING_ACTIVE","dismissal":{"canExecute":true,"unavailableReasonCode":null,"unavailableReason":null,"socialCost":2}}
    ]}
}
```

```json
{"playerId":11,"stateVersion":58,"requestId":"dismiss-301-001","actionType":"DISMISS_PARTNER","payload":{"playerPartnerId":301}}
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{"gameId":900,"oldStateVersion":58,"newStateVersion":59,"actionType":"DISMISS_PARTNER","resultType":"DISMISS_PARTNER",
    "partnerDismissal":{"playerPartnerId":301,"partnerId":24,"status":"DISMISSED","socialCost":2,"currentSocialPoints":2},
    "playerViewState":{"stateVersion":59,"engineState":{"partnerRecruitmentVersion":1,"pendingReward":{"rewardId":71,"playerId":11,"kind":"PARTNER","canAbandon":true}}}}
}
```

无队首时仅本人 MIDDLE 可遣散；占有本人队首时按资源整理时机放行，包括 START/END。待投骰、暂停、他人回合或他人队首拒绝。每次扣 2 社交，可同回合多次；不占丢弃道具次数，也不重算现有剩余行动点。队首、候选、牌序和 FIFO 不动，刷新资格。可用同一队首继续招募，也可放弃：

```json
{"playerId":11,"stateVersion":59,"requestId":"abandon-71-001","actionType":"RESOLVE_TURN_START_EFFECT","payload":{"rewardId":71,"abandon":true}}
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{"gameId":900,"oldStateVersion":59,"newStateVersion":60,"actionType":"RESOLVE_TURN_START_EFFECT","resultType":"RESOLVE_TURN_START_EFFECT",
    "playerViewState":{"stateVersion":60,"engineState":{"partnerRecruitmentVersion":1,"pendingReward":null}}}
}
```

放弃后如还有排队奖励，`pendingReward` 可以是新的队首，不一定是 null。主动放弃、超时放弃、后续招募失败均不会撤销已经成功的独立遣散。旧 `dismissPlayerPartnerId` 原子替换仍支持，后续招募失败会在同事务回滚；新客户端不要传它。

## 起司派：选物与回执

杂物方式只接受本人本局的杂物手牌，且道具实例与实卡的身份、归属、状态须一致。装备项只显示为不可选，不计入方式资格。**即使只有一件可用手牌，也打开选物页，由玩家选定并确认。** 可复用选物交互，但只调用 `RECRUIT_PARTNER_FROM_OFFER`，不调用 `SUBMIT_QUEST_ITEM`。

只有装备、没有合格手牌时，杂物方式为灰色（`NO_ELIGIBLE_ITEM`）；声望方式按自己的条件独立计算。以下两个示例均为 `recruitConditions[]` 中的杂物方式行。

```json
{
  "conditionIndex":2,"method":"ITEM_CATEGORY_SPEND","displayText":"消耗 1 件杂物",
  "conditionSatisfied":false,"requiresOrganization":false,"canExecute":false,"unavailableReasonCode":"NO_ELIGIBLE_ITEM","unavailableReason":"没有可消耗的手牌杂物",
  "cost":{"prestige":0,"coins":0,"social":0,"itemQuantity":1},
  "requirements":{"lowestEquivalentPrestige":false,"item":{"itemId":null,"itemCategory":"杂物","quantity":1,"consumed":true}},
  "eligibleItems":[],
  "ineligibleItems":[{"playerItemId":801,"itemId":1013,"gameItemCardId":991,"itemName":"示例杂物装备","location":"EQUIPPED","unavailableReasonCode":"ITEM_EQUIPPED","unavailableReason":"已装备，不能作为招募支付"}]
}
```

手牌与装备混合时，仍只允许选择 `eligibleItems` 中的实例。装备项是协议示例，不代表正式卡牌分类改动。

```json
{
  "conditionIndex":2,"method":"ITEM_CATEGORY_SPEND","displayText":"消耗 1 件杂物",
  "conditionSatisfied":true,"requiresOrganization":false,"canExecute":true,"unavailableReasonCode":null,"unavailableReason":null,
  "cost":{"prestige":0,"coins":0,"social":0,"itemQuantity":1},
  "requirements":{"lowestEquivalentPrestige":false,"item":{"itemId":null,"itemCategory":"杂物","quantity":1,"consumed":true}},
  "eligibleItems":[{"playerItemId":800,"itemId":1005,"gameItemCardId":990,"itemName":"花束","location":"HAND"}],
  "ineligibleItems":[{"playerItemId":801,"itemId":1013,"gameItemCardId":991,"itemName":"示例杂物装备","location":"EQUIPPED","unavailableReasonCode":"ITEM_EQUIPPED","unavailableReason":"已装备，不能作为招募支付"}]
}
```

```json
{"playerId":11,"stateVersion":63,"requestId":"recruit-cheese-001","actionType":"RECRUIT_PARTNER_FROM_OFFER","payload":{"rewardId":73,"cardId":704,"conditionIndex":2,"playerItemId":800}}
```

```json
{
  "code":1,"msg":"success","errorCode":null,
  "data":{"gameId":900,"oldStateVersion":63,"newStateVersion":64,"actionType":"RECRUIT_PARTNER_FROM_OFFER","resultType":"RECRUIT_PARTNER_FROM_OFFER",
    "partnerRecruit":{"playerPartnerId":304,"partnerId":36,"status":"PENDING_ACTIVE","coinsAfter":5,"prestigeAfter":2,"socialAfter":2,
      "payment":{"conditionIndex":2,"method":"ITEM_CATEGORY_SPEND","cost":{"prestige":0,"coins":0,"social":0,"itemQuantity":1},"playerItemId":800}}}
}
```

`payment.playerItemId` 在其他方式为 null；`payment.cost` 为本次实际扣费。服务端在原事务内重查指定实例；直接提交装备项，或所选实例已离开手牌、实卡已不一致，即使还有其他可用手牌也会拒绝。不自动卸装、不换扣、不推进队首。下例假定对局版本仍有效；若提交旧版本，原版本校验仍优先。

```json
{"code":0,"msg":"选定杂物已不在可提交的手牌中","errorCode":"ACTION_NOT_AVAILABLE","data":null}
```

常用失败码：

| `errorCode` | 例 |
| --- | --- |
| `PARAM_INVALID` | 非正整数实例、无效方式编号、持有或纯资源方式传支付实例、遣散带多余字段 |
| `RESOURCE_NOT_ENOUGH` | 金币、声望、社交或可支付杂物不足 |
| `ACTION_NOT_AVAILABLE` | 实例失效、不属本人、已持同名伙伴、露娜最低条件不满足 |
| `GAME_RESOURCE_NOT_ADMITTED` | 未批准的伙伴与方式/道具组合；不是本轮已开放的三条精确方式 |
| `GAME_REWARD_CAPACITY` | 所选条件已满足但伙伴栏满，需先整理 |
| `GAME_REWARD_NOT_HEAD` / `GAME_PHASE_BLOCKED` / `CHECK_ROLL_PENDING` | 队首变化、他人队首或非法阶段、尚有投骰 |
| `GAME_STATE_VERSION_EXPIRED` / `REQUEST_ID_CONFLICT` | 更新已过期、同 ID 提交不同内容 |

## 玩法、旧局与数据库

- 六张伙伴实卡仅用于新建 CORE_9：大麦、露娜、甜贝儿、天琴、起司派、飞板璐各一张。没有重写已有 CORE_9 的资源副本、manifest、牌序或历史回执；旧局也支持本接口。CORE_1～8 保留各自准入。
- 天琴 ACTIVE 时按原判定档位多抽 1 张，少抽/零抽使用既有 `deckDraws`，没有另建窗口或抽牌规则。
- 起司派 ACTIVE 时仅减 1 点招募声望，最低 0，金币、杂物和折合声望不变。
- 飞板璐 ACTIVE 时，上一个已完成的个人回合按真实 `SPEED_SPENT` / `SOCIAL_SPENT` 分开判断，排除刷新造成的余额回落。没花的对应属性在当前个人回合 +3，允许同时获得，不续期或累计。沿用额外/跳过回合的时钟，资源只在正常刷新时计算。离队即时不再计算加成。
- 招募写入待生效，不同时执行被动；END 最后一步保留原有切换。已在 END 等待选择时，选择成功后可能在同一响应内跑完 END，因此以实际回执及最新列表为准。010、018 原入口和语义保持。
- 无新增 DDL 或数据迁移。发布前只读确认现有 CORE_9 累计结构，以及公共模板中三位伙伴、六维、技能、招募方式和所需道具配置齐全；源码使用已有配置和本局冻结副本。缺失会阻止新局初始化，不写公共配置或批量回填旧局。
- 真实变化：遣散记录 `SOCIAL_SPENT`、实卡弃置及 `PARTNER_DISMISSED`；杂物招募记录实卡弃置及 `ITEM_DISCARDED`（`source=PARTNER_RECRUIT_PAYMENT`），不发 `QUEST_ITEM_SUBMITTED`；原 `PARTNER_RECRUITED` 保留。以上与版本、候选和幂等回执共用原事务。

## 2026-11-17 杂物只能从手牌提交

- `EngineRewards` 限定手牌付款、拆分只读装备项，并在原事务内重新校验指定实例。`EnginePartnerRecruitmentIntegrationTest` 覆盖仅装备、手牌与装备混合、选择后失效、实卡状态不一致、成功和原请求重放。拒绝前后对比道具及候选实卡、资源、版本、原队首和幂等记录。装备夹具只调整隔离对局的道具副本，不改正式卡池或公共配置。
- 隔离 H2 专项与回归：101/101 通过（伙伴招募 16、伙伴生效 10、主动投骰 40、牌堆 35）。日志：`target/verification-cheese-hand-only/h2-focused.log`。
- 隔离 MySQL/InnoDB：伙伴招募专项 16/16 通过。日志：`target/verification-cheese-hand-only/mysql-partner.log`。
- 本地 H2 HTTP：主动投骰和牌堆生命周期各 1 条通过；杂物装备分支由上述隔离数据库专项验证。日志：`target/verification-cheese-hand-only/h2-http.log`。未运行全项目测试或公网验证。
- 不改请求字段和能力版本，不需要数据库迁移。未部署，未操作真实对局或运行库，未修改 Godot。

## 既有伙伴改动与验收

- 行动及查询：`EngineGameFacade`、`EngineQueries`、`EngineRewards`，以及招募支付、遣散资格和遣散结果 VO。保留原回合结束的伙伴生效入口。
- 准入和被动：`EngineAdmission`、`GameResourceCopies`、`EngineBusinessChecks`、`EngineAttributes`、`EnginePartnerPassives`。不新增羁绊/技能处理器、表或列。
- 隔离 H2 业务回归 236 项：235 通过、1 跳过、0 失败。含新专项 13 项、原伙伴生效、牌堆、主动投骰、核心回合及普通任务回归。另有两条真实 HTTP 流程通过：CORE_9 招募/生效/遣散、CORE_8 牌堆循环与少抽。
- 隔离 MySQL 8.0/InnoDB 24/24：新专项 13、激活回归 10、真实 HTTP 1。HTTP 通过注册、开局、招募、END 生效及重启，验证逐项灰态、独立遣散和原回执重放；杂物支付、飞板璐和天琴详细分支由隔离数据库业务测试执行。
- 真实数据库故障注入验证遣散后续事件写入失败会回滚；解除故障后并发原请求只扣一次、生成一个遣散事实。旧原子替换失败和独立遣散后主动/离线放弃分别验证。
- 证据：`target/verification-partner-recruitment/h2-regression.log`、`target/verification-partner-recruitment/mysql-final.log`、`target/verification-active-dice/http-h2.json`、`target/verification-active-dice/http-mysql_innodb.json`、`target/verification-deck8/http-h2.json`。未执行全项目测试、公网验证或 Godot 联调。

需要用户决策的点：本轮未发现。未修改 Godot、运行库或服务器。
