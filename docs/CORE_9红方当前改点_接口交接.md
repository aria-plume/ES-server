# CORE_9 红方「神之一手」当前投掷改点

状态：2026-12-10本地开发和隔离验证；未部署、线上未验收，客户端文件未修改。本页取代早期“固定下一投”规则，不改写历史响应或日志。实际测试和原始样例见[验收记录](CORE_9红方当前改点_验收记录.md)。

## 资格与动画边界

红方每局一次。只可用于本人当前 `SERVER_DICE_V1` 的有效 `WAITING_ROLL / ROLLED` 待确认判定，包括合法重投已经再次出点的轮次。四业务WORK、QUEST、PARTNER_RECRUIT、FOREST_MOVE及已开放STORYBOOK采用同一资格；不因此扩大公共广播或卡池。

客户端必须在本机骰子动画结束后，才开放技能按钮、快捷键及其他入口；恢复已停稳的待确认状态按同一规则。服务端只核验有效已出点待确认状态，不能证明动画结束，不新增动画上报、模拟等待或固定延时。

预览、未出点、`WAITING_DRAW`、损坏、已确认/取消、他人判定、回合/地点上下文不合法或技能已使用均不可发动。`availableActions` 中 `USE_CHARACTER_SKILL.available/unavailableReason` 来自与提交共用的资格检查，查询不消费技能。

## 请求与准确读取路径

仍为 `POST /api/v1/games/{gameId}/actions`，Bearer认证，示例仅表示字段契约，真实隔离HTTP原件另附：

```json
{"requestId":"hong-current-once","playerId":1,"stateVersion":12,"actionType":"USE_CHARACTER_SKILL","payload":{}}
```

可选沿用 `payload.skillEffectId="CHARACTER_HONG_FANG_SET_DICE_6"`；不接受 `dice`、客户端成功标记、`checkId`或`authorizationRound`等额外字段。判定绑定不是靠客户端点数：先锁对局，核验整局stateVersion，再读取本人当前判定、加判定锁，严格检查其准备上下文和授权轮次。旧请求的旧版本不能误改下一轮；同requestId必须使用原路径和完整原body重试。

成功响应仍为统一Result内的GameActionResponse：

|路径|含义|
|---|---|
|`data.oldStateVersion / newStateVersion`|本次技能版本，成功增加1，6→6也增加|
|`data.pendingCheck`|当前PendingCheckVO镜像|
|`data.playerViewState.engineState.pendingCheck`|本人技能后权威待确认状态|
|`GET /checks/pending`的`data`|无副作用恢复，未决不存在时null|
|`GET /player-view`的`data.engineState.pendingCheck`|刷新后的最新版本及有效点|
|上述PendingCheck的`currentRoll`|原始点rawDice不变；effectiveDice=6；authorizationRound、generatedAt、origin不变|

本轮来源 `currentRoll.fixedEffectSource="CHARACTER_HONG_FANG_SET_DICE_6"`，`fixedEffectId=null`，不再创建NEXT_CHECK效果。DTO对null字段采用现有序列化规则（可能省略），不要补造 `pendingFixedDice=6`。`fixedDice`保留既有准备覆盖值的原含义，不能代替currentRoll。

`preparation.serverDice.current`与`preparation.serverDice.rolls`末条同步保存有效点及来源；旧的`CHECK_DICE_GENERATED`事实保留原始出点，不伪造第二次出点。本次`CHARACTER_SKILL_USED`记录checkId、授权轮次、原始点、修改前有效点、修改后6及先前固定来源，来源公开字段走原白名单。

## 结算与重投

- 技能不重随机、不收业务费、不改普通六维/修正/难度、不延期、不确认、不发奖/翻牌，不赋予甜贝儿资格。原本6也允许发动并消耗唯一次数。
- 成功后仍可按原资格申请甜贝儿重投。授权成功才作废本轮，进入WAITING_DRAW；新点不继承红方，红方次数不退。失败授权保留当前6、原期限及资源。
- 不再消费旧HONG_FANG_NEXT_CHECK行，不回填或自动退款。其他来源已有准备覆盖仍保留；本轮红方改点不会删除这些来源。
- `/draw`同一轮不重新随机；技能后再次draw读回修改后的6。`/confirm`只使用保存的最新轮有效点；rawDice仍作为最终submittedDice，effectiveDice为修改后的6。森林6按右偏，仍无属性成功/失败。
- 超时维护和离线兜底已有有效点则使用该点；不恢复作废点，不自动重投。未确认时软截止的原锁竞争规则不变，技能本身不延期；重投到期后仍拒绝授权。初始120秒、成功授权重投再120秒不变。
- 技能、用次、版本同步、事件、公共状态及幂等结果在原事务内提交，后续失败全部回滚。确认/重投/技能/后台统一先锁对局再锁判定。原requestId重放不生成新记录或再次消费。
- 后台定位查询不作为结算快照：维护事务采用READ_COMMITTED，等到对局/判定锁后读取最新记录；正式上下文版本校验使用对局当前锁读。此为防误取消的事务修正，不改变截止、补偿或取消规则。

## 公共轮询

正常四业务相关流程的 `SKILL_USED.payload` 包括原技能白名单及：

```json
{"effect":{"affectsCurrentRoll":true,"appliesTo":"CURRENT_ROLL","status":"APPLIED"},"check":{"currentRoll":{"effectiveDice":6,"fixedEffectSource":"CHARACTER_HONG_FANG_SET_DICE_6"}}}
```

上例是字段投影，不是完整HTTP回执。公共check保留真实checkId、状态、轮次等既有字段，但不公开rawDice；正式原件以本轮隔离样例为准。快照同步为本轮6，不再NEXT_DRAW/ARMED，不额外发布DICE_GENERATED；故事书仍不扩大观战范围。历史公共事件不改写。

## 错误与客户端配合

|业务错误|处理|
|---|---|
|PARAM_INVALID|非法点数/未知字段/错误skillEffectId；修正请求，不能换扣其他效果|
|ACTION_NOT_AVAILABLE|未出点、已用技能、不是有效待确认等；刷新资格，不自动再用|
|GAME_STATE_VERSION_EXPIRED|新请求版本陈旧；刷新pending/player-view；网络重试仍原单重放|
|CHECK_STATE_CONFLICT|锁内发现判定上下文不一致；不改点、不消费|
|AUTH_PERMISSION_DENIED / GAME_PHASE_BLOCKED|本人权限/既有回合暂停或FIFO限制，保持原语义|

客户端只显示effectiveDice；技能回执到达后更新版本/本轮点及标识，不能自动确认。重投成功清除旧点后再draw；重投失败不清6。恢复读pending与player-view，不靠历史技能事件给未来轮补6。无关技能不重建判定或改点；夜凌原入口和时机未改。

历史requestId重放仍可能返回当时的6及旧版本，不表示重新施加到新轮。客户端继续按最新stateVersion、checkId和authorizationRound过滤迟到回执；需要当前状态时读取pending/player-view，不能用原单历史响应覆盖重投后的点。

## 数据与发布边界

无需新增表、字段、索引、迁移、模板或卡池增量；使用现有准备JSON、skill_used和事件。没有运行数据处置，既有迁移前提继续有效。客户端未修改、未部署、没有打包发布。需要用户决策的点：本轮未发现。
