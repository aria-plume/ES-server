# CORE_9八种道具接入接口交接

本文件保留上一批13种26张的验收语境。2026-12-07后续本地候选已扩至21种42张，本文件末尾“仍关闭”的后八种由[后八种专项](CORE_9后八种道具_接口交接.md)替代；历史样例不改、不补造新字段。未部署。

2026-12-07。本地实现与隔离验证，不代表上线；Godot未修改，不要求用户手测。仅新增八种已确认卡，不开放其他卡、伙伴替代招募、技能或羁绊。

## 准入与配置

仍为 `EVENT_V2 / CORE_9_PUBLIC_SHOP`，未增加批次兼容或旧局补卡逻辑。新建局13种、每种2张，共26张实卡；公共货架最多3件。已创建对局仍读自己的副本、准入和牌堆，不重建manifest、不补牌、不重洗。

| itemId | 名称 | 类型 | 买/卖金币 | 权威效果 |
|---|---|---|---|---|
| 1003 | 苹果 | CONSUMABLE | 1/0 | 原有：本个人回合速度+2 |
| 1005 | 花束 | CONSUMABLE | 1/0 | 原有：本个人回合心灵、魅力各+2 |
| 1013 | 魔法书 | EQUIPMENT | 2/1 | 原有：装备魔法+2 |
| 1017 | 药剂 | CONSUMABLE | 2/1 | 原有：六维各+1，含使用当回合两个个人回合 |
| 1018 | 马蹄铁 | EQUIPMENT | 2/1 | 原有：装备力量+2 |
| 1008 | 提琴 | EQUIPMENT | 2/1 | 装备心灵+2 |
| 1020 | 衣服 | EQUIPMENT | 2/1 | 装备魅力+2 |
| 1009 | 派对大炮 | EQUIPMENT | 2/1 | 装备社交+1 |
| 1014 | 滑板 | EQUIPMENT | 2/1 | 装备速度+1 |
| 1004 | 纸杯蛋糕 | CONSUMABLE | 1/0 | 本个人回合社交+2 |
| 1016 | 蛋糕 | CONSUMABLE | 2/0 | 本个人回合六维各+2 |
| 1023 | 奖杯 | CONSUMABLE | 3/0 | 仅本人成功出售该真实实例，额外+2声望；不能使用 |
| 1027 | 耳机 | EQUIPMENT | 3/2 | 只翻倍装备六维逐项正增量 |

1004/1016逐持有实例建立独立ITEM_ATTRIBUTE效果，生效和到期个人回合相同。使用即时改变有效六维，不补发、扣减或封顶当前剩余速度/社交；结束阶段按既有流程到期一次。旧五种数值、费用、时效均不变。

正式种子已有本批八种完整模板，不改公共配置、价格、数量或enabled。本批无结构迁移、无配置写入SQL，提供后端 `src/main/resources/db/core9_eight_items_preflight.sql` 只读核对。目标环境仍需核验模板完整；缺失、损坏或数量不符应停止，不能临时导整套初始化、批量enabled或给旧局补卡。原CORE_9累计结构前提不因此取消。

## 原有接口与动作

Bearer认证、Result包装和以下路径均不变：

- `GET /api/v1/games/{gameId}/items?playerId={本人}`：真实playerItemId、itemId、名称、类别、HAND/EQUIPPED等。
- `GET /api/v1/games/{gameId}/shop/current?playerId={本人}`：公共货架shelfSlotId和实际价格；购买仍1社交、出售仍1社交、刷新仍2社交。
- `GET /api/v1/games/{gameId}/player-view`：`data.players[]`有效六维、剩余资源与activeItemEffects；`data.engineState.availableActions[]`为聚合行动资格。
- `POST /api/v1/games/{gameId}/actions`：原requestId/playerId/stateVersion/actionType/payload。

请求示意，示意ID不用于运行库：

```json
{"requestId":"unique-equip-click","playerId":11,"stateVersion":20,"actionType":"EQUIP_ITEM","payload":{"playerItemId":101,"replacePlayerItemId":100}}
```

未满两装备栏时不传replacePlayerItemId；满栏沿用原替换及卸装次数校验。`UNEQUIP_ITEM`、`USE_ITEM`、`DISCARD_ITEM`和`SHOP_SELL_ITEM`的payload仍为真实playerItemId。`PLAY_ITEM`按装备/可使用消耗品分派；奖杯在PLAY_ITEM与USE_ITEM都被拒绝。判定、FIFO、暂停、本人回合及合法整理时机保持原规则；有待骰不能借道具改冻结快照。

`data.itemUse.speedDelta/socialDelta`仍表示剩余行动资源变化，本批属性效果可能均为0；这不表示六维未变化。有效六维从`data.playerViewState.players[]`对应本人读取，持续效果从同一玩家的activeItemEffects恢复，不从资源delta推算。

## 奖杯：仅出售结算

必须是 `SHOP_SELL_ITEM` 正常成功产生的本人 `ITEM_SOLD`，并核验真实playerItemId、itemId=1023、gameItemCardId和出售后的弃牌状态。不能仅按事件名称或最终余额判断。扣1社交、弃置实卡、销售收入、额外2声望、事件、版本和幂等结果同事务提交。普通胜利仍只在END检查，不立即结束。

弃置、提交任务、用于起司派杂物招募、货架刷新或出售其他物品不会获得这2声望。奖杯不是“使用得声望”，也不提供静默消费入口。query中只有奖杯时USE_ITEM/PLAY_ITEM灰态；混合背包的聚合available=true只说明有其他可用手牌，不能代表每张CONSUMABLE都可使用。客户端奖杯不显示使用按钮，出售/提交/丢弃仍走各自原入口。

新出售回执最小扩展：`data.itemSell.prestigeGranted: integer`，本次奖杯额外入账2，普通出售0。`prestigeAfter`是结算后余额，`sellPrice`仍是本次售出配置价（奖杯为0），`coinsAfter`是金币余额；三者不能混算。该字段来自本次出售事实的持久化结算记录，不以余额差推算。

旧历史回执若无prestigeGranted，继续省略；不补造历史所得。同requestId原路径和完整原请求体重放首次响应，不重复卖卡或领奖；换新requestId再次卖已消耗实例仍被拒绝。同一出售事件后续重放也不再领奖。

沿用现有错误码，不新增错误码：

| 场景 | 错误码 |
|---|---|
| 正常时机下尝试使用/装备错误类型，或使用奖杯 | ACTION_NOT_AVAILABLE |
| 位置不是商店却出售 | ACTION_NOT_AVAILABLE |
| 实例不属于本人本局、已消耗或不可用 | AUTH_PERMISSION_DENIED |
| 社交/金币不足；负重不足 | RESOURCE_NOT_ENOUGH；GAME_REWARD_CAPACITY |
| 待骰或阶段阻塞 | CHECK_ROLL_PENDING；GAME_PHASE_BLOCKED |
| 请求同ID异内容；版本过期 | REQUEST_ID_CONFLICT；GAME_STATE_VERSION_EXPIRED |
| 未准入卡；新配置不符 | GAME_RESOURCE_NOT_ADMITTED；GAME_RULE_DEPENDENCY_MISSING |
| 奖杯事件与实物身份损坏 | GAME_SNAPSHOT_MISSING |

多个限制同时存在时仍按原入口校验优先级返回，不保证首先返回道具类型原因；聚合查询的reason不能代替执行时复核。

## 耳机与数值顺序

只有处于EQUIPPED的真实耳机生效；手牌耳机不生效，不启用机器。先按原规则计算角色/有效伙伴的最高属性及最低心灵，再叠加装备逐项增量；若有耳机，正增量乘2，负数与0原样。最后叠加药剂、蛋糕等持续效果及原有修正。

“无伙伴”只是保留的itemTag，不是发动条件：有伙伴也生效。两件耳机本身没有正增量且没有第三装备栏，因此不凭空加值。不翻倍基础属性、药剂/其他消耗品、剩余资源、负重、费用或独立判定难度。换装/卸装后的有效六维按当前装备重算，不回补或重扣当前剩余点；下次正常资源刷新才用当时有效六维。已冻结的判定继续原快照，道具动作不绕开待判定限制。

## 前端与关闭范围

沿用itemId与真实playerItemId，不以名字创建新实例或猜价格；卡图映射对应这些已有稳定ID。客户端只展示服务端effectiveAttributes、activeItemEffects、余额和本次prestigeGranted，不再本地翻倍、补点或判断到期。原奖励FIFO、容量、牌库不足提示及领取/放弃保持不变。

滑板入道具池不等于开放飞板璐替代招募。故事书/滑板等方式仍看 `recruitConditions[].canExecute=false`，现有关闭原因码仍可为DEPENDENCY_NOT_ADMITTED；不能据此认定滑板道具本身未准入，也不能因为手上有滑板就点亮招募。伙伴代码和费用未修改。

仍关闭1012话筒、1030宝石、1025眼镜、1007宠物、1031望远镜、1015拖车、1010故事书、1011法杖及其他未准入卡、调查、宝藏、Boss。未实现内容不因保留公共模板而可执行。

无需结构迁移不代表旧五卡程序可以正确接管已创建的十三卡对局；发布/回退需另行审核，本轮不制定或执行发布流程。

完整隔离HTTP样例与测试边界见[验收记录](CORE_9八种道具接入_验收记录.md)、[HTTP样例](CORE_9八种道具接入_隔离HTTP样例.md)。本地实现不等于客户端已接入或公网已支持。需要用户决策的点：本轮未发现。
