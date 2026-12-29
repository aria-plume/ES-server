# CORE_9 雷雨云、信物隔离样例

2026-12-15，本地未部署。以下是同一隔离H2专项通过业务服务采集的完整返回对象，**不是HTTP取样**。证据记录器外层evidenceType=ISOLATED_H2_SERVICE_NOT_HTTP和data仅用于存档，不冒充Result的code/msg/httpStatus包装；没有密码、Token、认证头。

前置包含原建局/配置夹具、真实实卡分配、用于合并场景的隔离负重/资源及位置、可控随机源。森林技能场景在夹具中切换角色并重置其次数以分别验证机遇与红方，不是允许游戏中换角色。空牌堆场景把其他真实伙伴卡分配为合法持有前置，没有删除卡或改正式卡量。不把这些前置或服务调用称为HTTP完整游玩。

|文件|实际服务对象|相对证据data的准确路径|
|---|---|---|
|[逐实例资格](样例/CORE_9雷雨云信物_20261215/item-eligibility.json)|PlayerInventoryResponse|items[].useEligibility；非本人回合的普通卡不可用，信物无历史候选不可用|
|[雷雨云最终确认](样例/CORE_9雷雨云信物_20261215/cloud-confirmed.json)|CheckRollResponse|checkResult.difficulty；pendingCheck.preparation.cloudDifficultyModifier；playerViewState.engineState.thunderclouds|
|[信物回合外等待](样例/CORE_9雷雨云信物_20261215/token-waiting.json)|GameActionResponse|playerViewState.engineState.pendingReward.kind/candidates/playerId|
|[两张实际预留](样例/CORE_9雷雨云信物_20261215/token-reserved.json)|GameActionResponse|playerViewState.engineState.partnerToken.reservedPartners；不是已入队伙伴|
|[普通牌堆0但追加预留](样例/CORE_9雷雨云信物_20261215/token-appended-empty-deck.json)|CheckRollResponse|deckDraws[].actualCount=0；playerViewState.engineState.pendingReward.candidates两张TOKEN_RESERVED；claimCount不能用候选数替代|

这些文件从终版测试UUID目录逐字节复制，保留真实null/省略、完整对象及ID。`token-waiting`的准确待办归属路径是`data.playerViewState.engineState.pendingReward.playerId`；表格“owner”只是语义，不是JSON字段。HTTP客户端成功包还需外层统一Result，不能将本证据记录器重新包装后当作原始HTTP。

超时、拒绝、回滚、原单并发重放、机遇/红方和双人对抗清云有服务级断言，未另批量采集HTTP。真正HTTP/MySQL/进程重启/Godot未验证。准确请求示意见[契约](CORE_9雷雨云信物_接口交接.md)，测试命令及限制见[验收](CORE_9雷雨云信物_验收记录.md)。
