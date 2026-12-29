# 红方当前改点：真实隔离HTTP样例

2026-12-10。本机隔离H2及MySQL/InnoDB，通过真实注册、房间选角、移动、任务收益和招募取得ACTIVE甜贝儿，不直接修改运行进度、金币、位置或技能次数。真实SecureRandom正常尝试取得2或6后发动红方；各次随机尝试均正常扣费与确认，不篡改骰点。启动与重启使用本机临时HTTP端口，持续按现有协议心跳。未部署、未访问真实对局、未修改客户端。

现行规则见[接口交接](CORE_9红方当前改点_接口交接.md)，测试计数与未验证项见[验收记录](CORE_9红方当前改点_验收记录.md)。动画结束只能由客户端控制，本测试不模拟或声称验证Godot动画。

## 完整原件

以下JSON为测试实际收到并保存的完整HTTP请求/响应，直接复制、逐文件SHA-256核对，不是把PendingCheckVO投影重新包装为原始回执。不保存Authorization、Token、密码或注册登录正文；每个`samples`项包含`method/path/requestBody/response`，GET的requestBody为null。各文件是独立隔离局，gameId相同不代表同一个数据库。

- [H2：自然2→本轮6、合法重投后再次出点与确认](样例/红方当前改点_20261210/h2-2-to6.raw.json)
- [H2：自然6→6仍消费一次、确认使用6](样例/红方当前改点_20261210/h2-6-to6.raw.json)
- [MySQL：自然2→本轮6、合法重投后再次出点与确认](样例/红方当前改点_20261210/mysql-2-to6.raw.json)
- [MySQL：自然6→6仍消费一次、确认使用6](样例/红方当前改点_20261210/mysql-6-to6.raw.json)

## 样例键与读取层级

|samples中的键|原始路径及含义|
|---|---|
|targetPrepared|POST /actions，本次被选为技能示例的完整准备回执；`response.data.pendingCheck`，不是整个data就是待骰|
|beforeSkill|GET /checks/pending；`response.data.currentRoll`为修改前当前点|
|skillCurrentSix|POST /actions，原请求含requestId、playerId、stateVersion、USE_CHARACTER_SKILL、空payload；`response.data.pendingCheck.currentRoll.effectiveDice=6`|
|skillReplay|同路径/同原请求体重放，保留首单完整响应，不再次消费|
|observerSnapshot|另一玩家GET /public-operations/snapshot；`response.data.view.flows[操作者playerId字符串].check.currentRoll`为本轮6；公共数据不包含rawDice|
|observerOperations|另一玩家增量GET；SKILL_USED.payload.effect为CURRENT_ROLL/APPLIED，payload.check.currentRoll为6；不再NEXT_DRAW，也不产生第二次投骰|
|restartRestored|关闭并重新创建服务应用后GET /checks/pending；点、生成身份、期限不变；重新建立连接可按原协议使全局版本正常前进|
|rerollAuthorized|只在2→6文件；授权成功后WAITING_DRAW，`response.data.currentRoll`省略，不保留技能6|
|usedSkillWaitingDrawRejected|已消费红方后请求被拒；不生成成功技能事件或改点|
|rerollDraw|只在2→6文件；新有效点来自正常出点，不带红方fixedEffectSource；自然随机也可能恰好6，不能要求一定不是6|
|finalConfirmed|本次目标判定的真实POST /confirm完整响应；`response.data.submittedDice`仍是本轮原始点，effectiveDice为最终有效点，`pendingCheck.checkId`匹配本轮|
|finalConfirmReplay|上述最终确认原单重放，无第二次结算或收入|
|skillWithoutPointRejected|无已出点时技能被拒的真实错误包装，不创建待判定/预挂|

`firstActions.WORK`和`confirm.WORK`等是复用四业务辅助流程记录的首次业务样例，可能属于为取得目标自然点而正常完成的较早判定，**不能当作本次技能的准备/确认**。必须按上表`targetPrepared`、`beforeSkill`和`finalConfirmed`及真实checkId、授权轮次关联，不能按相邻样例猜测。

## 状态与响应规则

本次原件的实际身份/版本如下（不同隔离库的gameId不互通）：

|原件|gameId / playerId / checkId|技能前→技能后stateVersion|最终pendingCheck.stateVersion|最终有效点 / 本次打工所得 / 金币余额|
|---|---|---|---|---|
|H2 2→6后重投|1 / 2 / 17|83→84|87|1 / 0 / 11|
|H2 6→6确认|1 / 2 / 24|111→112|113|6 / 2 / 11|
|MySQL 2→6后重投|3 / 5 / 14|70→71|74|4 / 0 / 5|
|MySQL 6→6确认|3 / 5 / 29|130→131|132|6 / 2 / 11|

例如MySQL 2→6的实际技能请求（不含认证头）：

```json
{"payload":{},"stateVersion":70,"playerId":5,"requestId":"15c9b53a-616f-49ae-a3f6-225f76c276cd","actionType":"USE_CHARACTER_SKILL"}
```

以下仅提取其技能响应`response.data.pendingCheck.currentRoll`供字段定位，**不是完整/actions响应**；统一包装、其他字段及null/缺失差异请读上方原件：

```json
{"origin":"PLAYER","rawDice":2,"generatedAt":"2026-12-10T14:16:43.2008855","effectiveDice":6,"fixedEffectId":null,"fixedEffectSource":"CHARACTER_HONG_FANG_SET_DICE_6","authorizationRound":0}
```

该例确认前选择了合法免费重投，所以最终有效点是新生成的4，不再是被作废的技能6；打工失败实际收入0，不把金币余额5当成所得。确认回执没有顶层newStateVersion，读`data.pendingCheck.stateVersion`或`data.playerViewState.stateVersion`。

1. 正式准备回执仍有统一Result包装，`data.resultType=CHECK_ROLL_PENDING`，待骰在data.pendingCheck，玩家视图在data.playerViewState；准备不是成功完成业务。
2. 发动红方后当前rawDice、authorizationRound、generatedAt和expiresAt不变；effectiveDice=6、fixedEffectSource=CHARACTER_HONG_FANG_SET_DICE_6。`fixedEffectId`在本人currentRoll的原始JSON中可为null；VO的`pendingFixedDice`省略，不能补为6。
3. 同局6→6也是成功技能使用、版本增加及用次消费；不是无变化而免费放行。错误响应为code=0及明确errorCode，保持原包装。
4. 重投回执的data直接是PendingCheckVO，不是data.pendingCheck；成功授权才作废旧点，再draw生成新点。失败授权保留旧点，相关拒绝及事务测试另见服务级证据，不冒称这些文件覆盖所有失败分支。
5. 最终confirm的data为CheckRollResponse；打工实际所得在workResult.rewardCoins，余额在coinsAfter，二者不能混用。任务仍需主动提交，招募候选仍需FIFO领取，森林6按右偏且checkResult=null。
6. 本页原件覆盖打工改点、正常招募取得伙伴、合法重投、重启、确认和旁观；任务、招募、故事书改点及付费失败/超时并发等由本轮隔离服务级测试覆盖，森林红方右偏另有EngineRailwayForestHttpTest真实HTTP，其他四业务HTTP回归见验收记录指定日志，不混淆证据类型。
