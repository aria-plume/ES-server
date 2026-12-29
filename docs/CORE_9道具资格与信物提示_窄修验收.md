# CORE_9 道具资格与信物提示窄修

2026-12-15，本地完成，尚未部署。仅两项修正；不接入反派或其他卡牌，不修改客户端目录。

## 装备资格

`EngineEquipmentEligibility.effective` 对真实持有及只读最终位置投影共用机器启用、手牌装备生效和实例去重规则。`EngineItemState` 统一计算最终伙伴占栏、持有数量、负重及替换后拖车兑换撤销；预验不写库、不消耗卡或次数。

- 逐件 `canPlay` / `playUnavailableReasonCode`、PLAY_ITEM 聚合及 EQUIP_ITEM 聚合检查是否至少存在一个合法最终装备组合。
- 未满装备栏检查直接装备；满栏逐个检查当前真实装备的替换方案。有一个合法方案即可亮，不代表所有替换对象都合法。
- 写入按客户端实际选择的替换实例重新计算，非法方案在占用卸装次数或移动实卡前拒绝；事务末尾仍执行实际持有校验。
- 保持原请求和字段。容量相关逐件原因包括 `PARTNER_CAPACITY_EXCEEDED`、`LOAD_CAPACITY_EXCEEDED`，原 `UNEQUIP_LIMIT_USED` 保留。无合法方案的 PLAY_ITEM 在原 ACTION_NOT_AVAILABLE 下拒绝；具体装备方案容量不合法仍用 GAME_REWARD_CAPACITY。
- 机器使手牌装备生效时，宠物按实例只算一次；真实伙伴含 ACTIVE/PENDING_ACTIVE。替换拖车离开装备区会撤销其兑换，即使机器使它在手牌继续生效，也不得把旧兑换算进最终容量。
- 不改普通整理时机、非本人回合限制、一次卸装、宠物/机器/拖车效果或已发资源。

修改位置：`EngineEquipmentEligibility`、`EngineItemState`、`EngineItemUseEligibility`、`EngineItemActions`、`EngineQueries`。

## 实际结果提示

沿用 `RESOLVE_TURN_START_EFFECT`。在原 `GameOperationEventScope` 内暂存权威处理分支的实际结果提示，待事务正常提交才随原回执和日志可见；无新对外字段。作用域结束清理，失败回滚不留新历史记录。

`data.playerFacingMessage`、`data.logs[]`、`data.playerFacingLogs[]` 及本次 `game_action_log.message` 一致表达实际结果（HTTP原有包装不变）：

| 实际结果 | 本次提示 |
| --- | --- |
| 信物预留成功 | 已预留一位伙伴，将在你下次正常招募时追加为候选，尚未入队；信物不退还。 |
| 信物主动放弃 | 已主动放弃信物选择；信物不退还，继续原玩家回合。 |
| 信物超时，包括过期后点击 | 信物选择已超时，已自动放弃；信物不退还，继续原玩家回合。 |
| 面具实际使用 | 已消耗一张面具，免除偷窃处罚，可继续本回合。 |
| 面具主动放弃 | 已放弃免罚，未消耗面具；已在原地受罚，进入正常回合结束流程。 |
| 面具超时 | 免罚选择已超时，未消耗面具；已在原地受罚，进入正常回合结束流程。 |

面具仅复用同一结果提示出口，不改免罚、处罚或 END 行为。普通队首的原通用提示不改。系统维护无 actions HTTP 回执，在原事务补写对应已有行动日志；重复维护没有第二次结果日志。信物仍为30秒独占，不因选择、放弃或超时结束原行动者回合。

原 requestId 重放保留首次响应，不重跑结果分支、不重复写事件或日志；不改写旧回执、旧日志和旧样例。

修改位置：`EnginePartnerToken.resolve`、`GameOperationEventScope`、`EngineGameFacade`、`GameActionResponse`、`EngineMaintenance`；同出口补正 `EngineTheftPenalty.resolve`。

## 实际验证

测试类：[Core9ItemEligibilityMessageTest](../src/test/java/com/ariaplume/es/game/engine/Core9ItemEligibilityMessageTest.java)。在独立构建副本，以现有 JDK17/Maven 执行：

```text
mvn -f target/core9-item-eligibility-message-20261215/work/pom.xml -Dtest=Core9ItemEligibilityMessageTest -DargLine=-Dfile.encoding=UTF-8 test
```

仅该类，单套真实隔离 H2；显式拒绝 MySQL 环境变量，并核验数据源 URL 为 `jdbc:h2:mem:`。启动日志中的 mysql profile 不代表访问 MySQL；测试使用隔离 Primary 数据源，SQL 初始化为 never。

最终：**6项，0失败，0错误，0跳过**，2026-12-15 12:13:57北京时间。编译252个主源码和91个测试源码，仅执行上述6项。源工程 src 与 pom 共457个文件和最终受测副本逐文件 SHA-256 一致。

1. 三真实伙伴、空装备栏、手牌宠物：逐件与聚合灰态，两种入口拒绝，状态无副作用。
2. 满装备栏：合法/非法替换组合分别核验，非法不占卸装次数，合法组合成功，原一次卸装限制保留。
3. 机器手牌宠物实例不重复占栏；拖车离开装备区撤销兑换的最终负重预验；拒绝全状态不变，成功不回算已发速度/社交。
4. 信物预留/主动放弃的回执与日志；真实事件约束故障整体回滚，解除故障原请求可重试，重放不多写，作用域清理。
5. 信物过期点击及后台超时文案，重复维护不多日志、不多版本，不结束原玩家回合。
6. 面具使用/放弃/超时提示对应实际结果；未使用不耗面具，原地处罚且正常END一次；普通招募队首保留通用提示。

首轮 `focused.log`：6项中5项通过、1项测试夹具账号切换后访问旧测试局引起鉴权错误。只修夹具顺序后补面具同出口断言，未放宽业务断言；最终日志 [focused-final.log](../target/core9-item-eligibility-message-20261215/focused-final.log) 为上述成功结果。首轮证据保留，不称首轮全过。

## 真实服务级样例

以下是测试实际调用服务的返回采集，**不是HTTP原包**，外层 `evidenceType=ISOLATED_H2_SERVICE_NOT_HTTP`，`data` 是服务返回；timeout-log 是真实已有日志行。文件名后缀是采集夹具编号，业务身份以响应内 gameId 为准。

- [预留成功](../target/core9-item-eligibility-message-20261215/work/target/item-eligibility-message-samples/c61d7426-f4dc-4d47-8b59-d2059a6fa9e1/reserved-1.json)
- [主动放弃](../target/core9-item-eligibility-message-20261215/work/target/item-eligibility-message-samples/c61d7426-f4dc-4d47-8b59-d2059a6fa9e1/abandoned-1.json)
- [过期后点击](../target/core9-item-eligibility-message-20261215/work/target/item-eligibility-message-samples/c61d7426-f4dc-4d47-8b59-d2059a6fa9e1/expired-click-2.json)
- [系统超时日志](../target/core9-item-eligibility-message-20261215/work/target/item-eligibility-message-samples/c61d7426-f4dc-4d47-8b59-d2059a6fa9e1/timeout-log-2.json)
- [面具实际使用](../target/core9-item-eligibility-message-20261215/work/target/item-eligibility-message-samples/c61d7426-f4dc-4d47-8b59-d2059a6fa9e1/mask-exempted-4.json)

旧 `docs/样例/CORE_9雷雨云信物_20261215` 的5份样例逐文件对照原验收 SHA-256 均未修改；其中旧通用提示仅保留历史证据身份，当前语义以本记录为准。

## 范围与未验证项

无数据库迁移、配置增量、协议或玩法变更。未跑全量、MySQL、多库、真实HTTP、进程重启、并发全排列或其他历史专项；本轮结果不能代称全项目通过。未动Godot、客户端目录、正式配置、运行库、服务器、真实对局或历史数据；未清数据、打包、部署或推送。

需要用户决策的点：本轮未发现。两项本地窄修完成，停在开发回交，不开始反派系统。
