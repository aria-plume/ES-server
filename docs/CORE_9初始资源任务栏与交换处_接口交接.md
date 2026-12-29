# CORE_9初始资源、任务栏与交换处接口交接

2026-12-08。本地实现及本轮隔离验收完成，尚未部署。仅后端及D:\ES内交接；Godot、CardLab和客户端目录未改。21种42张卡、公共货架三格、伙伴、权威骰、铁路/森林、FIFO及END胜利规则保留。未执行项以验收记录为准，不将专项写成MySQL全量或线上验收。

## 初始资源和任务栏

- 新局每名玩家3金币，由建局事务插入game_player时一次赋值，不是购买/打工/任务收入，不伪造COINS_GAINED。查询、重连、轮转、重复扫描不补发；已有局余额不回填。
- 个人任务上限2：IN_PROGRESS、READY_TO_SUBMIT及仍占位的READY_TO_SETTLE共同计数。普通任务板和故事书共用EngineQuests.hasCapacity；达成仍占栏，正式提交/放弃才释放。已有超额任务不删除，只阻止继续接取。
- 公共任务板仍最多3张，刷新费用和规则不变。个人两格与公共板三张不是同一概念。
- 故事书QUEST队首满栏时canExecute=false、原因含“上限2张”；canAbandon仍按原规则。合法ABANDON_QUEST腾位后处理原rewardId/cardId，不重翻或跳队，原地免费接取。

## 弃牌和卸装

继续POST `/api/v1/games/{gameId}/actions`，DISCARD_ITEM仅传payload.playerItemId。取消DISCARD_MANUAL每个人回合一次限制，不再写入或读取该次数，不删除历史行。两个不同requestId可依次丢两个真实实例；原单重试不重复弃牌。

仍检查本人本局真实道具/实卡、阶段、待骰、本人FIFO队首及装备/负重等既有约束。UNEQUIP_MANUAL保留：卸装回手和满装备栏替换仍共用每个人回合一次，不随弃牌限制一并取消。

## RESOURCE_EXCHANGE

不新增URL，Bearer认证、Result、requestId、playerId、stateVersion不变。协议示意请求（不是HTTP取样）：

```json
{"requestId":"one-exchange-click","playerId":11,"stateVersion":20,"actionType":"RESOURCE_EXCHANGE","payload":{"direction":"COINS_TO_PRESTIGE","groups":2}}
```

payload只收两个必填字段：direction为严格字符串COINS_TO_PRESTIGE或PRESTIGE_TO_COINS；groups为正integer，范围1..715827882。该上界只防整数溢出，实际仍须资源及最终余额合法；不收客户端成本或收益。

| 方向 | 每组金币变化 | 每组声望变化 | 每组社交变化 |
|---|---:|---:|---:|
| COINS_TO_PRESTIGE | -3 | +1 | -2 |
| PRESTIGE_TO_COINS | +3 | -1 | -2 |

两组均收4社交，不是整笔2。先校验整笔来源余额、社交及数值边界，再执行；不足整体拒绝，不静默少换、不先扣再退。

仅本人MIDDLE、RUNNING、未暂停、无待骰/任何FIFO阻塞，且位于EXCHANGE标签格可用。正式现有入口E2/L2，代码不写死格子主键、不修改地图。

现有player-view/available-actions的AvailableActionVO仍是actionType/actionTypeText/available/reason/reasonText，没有新增通用原因码字段。available=true表示当前至少一个方向的一组可执行，不保证任意方向和组数。提交重查本次整笔条件。

新局manifest包含新动作；不回填旧manifest。若旧局清单没有RESOURCE_EXCHANGE，不显示且提交仍GAME_RESOURCE_NOT_ADMITTED，不静默开放。

## 实际回执

原GameActionResponse在本动作成功时增加`data.resourceExchange`，其他动作/历史响应省略此字段。ResourceExchangeResultVO如下：

| 字段 | 类型和语义 |
|---|---|
| direction | string，本次方向 |
| groups | integer，本次实际整笔组数 |
| coinsChange / prestigeChange / socialChange | integer，有符号实际兑换变化，不靠余额差猜所得 |
| coinsAfter / prestigeAfter / socialAfter | integer，全部原事务事件和任务反应处理后的最终余额 |

以下仅为12金币、6声望、10社交兑换两组的`data.resourceExchange`示意投影，不是完整HTTP：

```json
{"direction":"COINS_TO_PRESTIGE","groups":2,"coinsChange":-6,"prestigeChange":2,"socialChange":-4,"coinsAfter":6,"prestigeAfter":8,"socialAfter":6}
```

resultType为RESOURCE_EXCHANGE，原版本、日志、playerViewState及availableActions等字段保留。直接到账不创建奖励确认窗口。真实统一包装取样见[隔离HTTP说明](CORE_9初始资源任务栏与交换处_隔离HTTP样例.md)。

三项变化各走EngineFacts.resource，source=RESOURCE_EXCHANGE，metadata含direction/groups及个人回合身份。真实SOCIAL_SPENT使021/022本个人回合不再满足“尚未花过社交”，后来补满也不抹除。不是SHOP_BUY，不推进052，不扩大公共投骰广播。达到20声望不即时结束，仍在END及既有待办处理后检查普通胜利。

## 错误和重试

- PARAM_INVALID：缺/多字段、非法方向、非正整数组数、超安全范围、最终余额溢出。
- ACTION_NOT_AVAILABLE：非交换处/对局结束等既有业务限制。
- RESOURCE_NOT_ENOUGH：来源余额或社交不足，整笔未执行。
- GAME_PHASE_BLOCKED / CHECK_ROLL_PENDING：本人阶段、暂停、FIFO或待骰限制。
- GAME_STATE_VERSION_EXPIRED / REQUEST_ID_CONFLICT：沿用原版本及同ID异内容规则。

失败不保留成功事件、版本推进或成功幂等账本。网络结果未知时重放原路径、原requestId及完整原请求体（包括旧stateVersion），在版本校验前恢复首次结果；新操作新ID。不同ID同版本并发最多一项成功，不关闭对局锁或版本校验。

## 数据库与交付边界

无新增表、列、索引、配置种子或迁移；不提供补初始金币、删除超额任务、清数据或回填manifest的SQL。未访问运行库，未修改客户端，未部署或打包。本批不在上午的道具发布JAR内，旧产物不覆盖，后续发布须另行授权构建。

实际测试及未跑范围见[验收记录](CORE_9初始资源任务栏与交换处_验收记录.md)。需要用户决策的点：本轮未发现。
