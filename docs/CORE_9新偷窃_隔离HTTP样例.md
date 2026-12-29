# 新偷窃 V1：完整隔离HTTP原包

2026-12-12终版，本地完成、尚未部署，Godot未适配。原件：[http-samples.json](样例/新偷窃_20261212/http-samples.json)。每条保存真实method/path/requestBody/httpStatus、完整统一response和逐字rawResponseBody；不是提取pendingCheck后重新包装。文件外层environment/setup/rawHttpSamples/heartbeatRequests是采集元数据，不是HTTP新增字段。

仅一套现成H2隔离验证设施，服务只绑定127.0.0.1动态端口；真实注册/登录、房间选角、Bearer认证及持续心跳。**场景夹具**准备低心灵、同格位置和真实ACTIVE甜贝儿，控制原SecureRandom测试出点为可复现值；没有扩正式卡池，也不冒充正常游玩取得这些状态。请求从未上传骰点、费用或成功标记。登录密码、令牌和请求认证头不归档。测试还实际关闭/重启应用，再读原H2持久状态（内存库DB_CLOSE_DELAY=-1保持），不是MySQL进程重启证据。

## 原件顺序

|name|实际操作/核验|
|---|---|
|qualification|player-view完整响应，最高/最低心灵和偷窃资格|
|duelPrepared|完整/actions，双方WAITING_DRAW，DEFENDER_DRAW，不提前收益|
|attackerEarlyDrawRejected|攻击方提前draw的真实失败包装，data=null|
|defenderDraw|被偷方本人出点，转ATTACKER_DRAW|
|attackerDraw|攻击方出点，进入CONFIRMING|
|defenderConfirmed|仅被偷方锁定，仍等待攻击方|
|chanceAfterOpponentLocked|攻击方当前轮+4，对方confirmed不变|
|restoredPending|应用重启后GET恢复原点/轮次及独立确认|
|freeReroll|本人甜贝儿免费授权，WAITING_DRAW省略currentRoll；另一方仍确认|
|drawAfterReroll|新轮服务端出点，不继承机遇加成|
|duelFinal|唯一结算，攻击方实际3金币，余额6；不是余额当收益|
|duelReplay|同一原/actions完整原请求重试，仍重放首次DEFENDER_DRAW历史响应，不能覆盖最新状态|
|shopPrepared|下一个本人回合，SHOP单方首次/actions已含点数|
|shopResolved|confirm成功，仅进入SELECTING，尚未拿商品|
|selectionSnapshot|公共snapshot恢复真实已翻货架候选及待选择状态|
|selectOneRealShelfCard|选择原货架一张，原子转PENDING并补货，返回新的receivedRewardId|
|claimSelectedCard|第二次明确领取，ITEM进入本人HAND，rewardOutcomes记实际实例|
|orderedPublicOperations|同源公共有序增量，含两条偷窃链和实际技能/重投/领取|

这些响应全部保留code/msg/errorCode/data的实际层级、null和字段省略。完整请求和响应按name直接在原JSON定位，不要把下述路径说明当另一份原始响应。

## 准确解析路径

- 发动、技能、选卡、领取：`response.data`是GameActionResponse，读取`data.theft`、`data.pendingCheck`（如有）和`data.playerViewState`。
- draw/reroll/GET pending：`response.data`就是PendingCheckVO，当前点在`data.currentRoll`，协调在`data.theft`；WAITING_DRAW该点字段不存在。
- confirm：`data.theft`判断一方锁定还是最终结算；第一方确认的`data.checkResult`可为null，不能提前显示胜负。
- 最终实际金币：`data.theft.result.actualGains.coins`；`coinsAfter`是余额。实际领卡：`data.theft.result.rewardOutcomes[].actualGains.items/partners`。
- 选择前候选：`data.theft.selectionCandidates`，或snapshot的`data.view.flows.<攻击方playerId>.theft.selectionCandidates`。新领取头以data.playerViewState.engineState.pendingReward为准，不能复用旧selector的rewardId/cardId。
- 公共增量：`data.operations[].payload.theft`，重投授权还带payload.skill/socialSpent；operationSeq唯一排序，不能按同秒合并。

被偷方不等于流程公共所有者；其本人控制继续使用自己的checkId。只有动画停稳后开放改点，后端不验证动画帧。请求失败刷新资格，未知结果按原ID和完整body重试；duelReplay专门证明旧回执仍可能包含已过时的业务状态。

WORK单方失败END、ACTIVE/PENDING_ACTIVE伙伴、满栏2社交遣散/放弃、数据库故障回滚、并发等由服务级专项验证，**不是此文件的HTTP覆盖**。没有MySQL/InnoDB或运行库HTTP证据，没有线上或Godot验收。详见[验收记录](CORE_9新偷窃_验收记录.md)及[字段契约](CORE_9新偷窃_接口交接.md)。
