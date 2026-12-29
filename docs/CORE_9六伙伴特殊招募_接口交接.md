# 六伙伴特殊招募

状态：本地实现、尚未部署。仅后端及本项目文档；Godot和客户端目录未修改。不新增伙伴、卡牌、技能或羁绊。原[伙伴解耦验收](伙伴系统解耦V1_验收记录.md)不是本轮验证，当前结果另见[本轮验收](CORE_9六伙伴特殊招募_验收记录.md)。

## 精确范围

| 伙伴 | 第一方式 | 第二方式 |
|---|---|---|
| 露娜 PRINCESS_LUNA | 6声望 | LOWEST_EQUIV_PRESTIGE：含并列最低，付3声望 |
| 大麦 BIG_MAC | 3声望 | COINS_SPEND：付5金币 |
| 起司派 CHEESE_SANDWICH | 3声望 | ITEM_CATEGORY_SPEND：消耗指定手牌杂物1件，按当前有效类别 |
| 天琴 LYRA | 2声望 | ITEM_OWNED：持有故事书1010一件，HAND或EQUIPPED均可，不消耗 |
| 飞板璐 SCOOTALOO | 4声望 | ITEM_SPEND：指定消耗手牌滑板1014一件 |
| 甜贝儿 SWEETIE_BELLE | 4声望 | ITEM_SPEND：指定消耗手牌蝴蝶结1028一件 |

后三条为本轮新增开放，conditionIndex均为2；只能是对应伙伴、对应方式、对应道具ID、一件、相应consume_item及无额外资源/判定要求的精确组合。不能改类或拿同类替代。未批准的ITEM_*组合不因通用处理器存在而开放；本轮不注入PartnerExtensions。

每条均是替代方式，不叠加第一方式声望费用。不增加判定或额外社交；最初抽候选仍扣原2社交，与最终选择的招募方式费用分开。已生效起司派对有声望费用的方式仍按既有规则调整，零声望方式不产生负费用。

## 查询和动作

仍用本人现行查询里的pendingReward候选`recruitConditions[]`与`GET /api/v1/games/{gameId}/partners`，不新增URL。按每种方式的`conditionIndex`（integer）、`method`（string）、`canExecute`（boolean）、`unavailableReasonCode/unavailableReason`（string或null）、`cost`、`requirements.item`判断，不能靠候选级按钮猜。

`requirements.item`包含`itemId`、`itemCategory`（可为null）、`quantity`、`consumed`。支付方式的`eligibleItems`只列合格HAND；`ineligibleItems`可列匹配EQUIPPED，只读，带`ITEM_EQUIPPED`，不计可支付数。两类列表的实例项保留`playerItemId/itemId/gameItemCardId`（long）、`itemName/location`（string）。只有装备时支付方式不可执行，通常原因为`NO_ELIGIBLE_ITEM`；先按正常次数、费用和最终容量卸装。同一rewardId与候选保留并重新查询；卸不下不能支付，不自动卸装或替扣。

ITEM_OWNED只判断真实持有，不提供支付选择。即使客户端为其传入playerItemId也拒绝；不能把持有装备当作消耗。ITEM_SPEND即使只有一件手牌也须玩家选择确认。领取后仍写PENDING_ACTIVE，原END最后生效时序不变。

沿用`POST /api/v1/games/{gameId}/actions`。以下为请求示意，不是HTTP实测原包：

```json
{"requestId":"lyra-book-001","playerId":11,"stateVersion":40,"actionType":"RECRUIT_PARTNER_FROM_OFFER","payload":{"rewardId":70,"cardId":701,"conditionIndex":2}}
```

```json
{"requestId":"scootaloo-skateboard-001","playerId":11,"stateVersion":41,"actionType":"RECRUIT_PARTNER_FROM_OFFER","payload":{"rewardId":71,"cardId":702,"conditionIndex":2,"playerItemId":95}}
```

甜贝儿同第二个结构，cardId必须是本人队首的甜贝儿真实候选、playerItemId必须是本人手牌蝴蝶结。服务端不采信客户端金额或类别。锁内重查队首、方式、实例和两表实卡归属/状态；拒绝不改变版本、资源、卡片和队首，不扣另一张。成功后`data.partnerRecruit.payment`给实际cost、单件playerItemId及paidPlayerItemIds，所选实卡与持有行一起DISCARD；不发布任务物品提交。旧requestId按原请求完整重放，不重复扣卡/入队。

无合格持有/手牌：方式原因`NO_ELIGIBLE_ITEM`，提交沿用`ACTION_NOT_AVAILABLE`；有其他合格手牌但指定项错误/失效同样拒绝。无效参数或持有方式夹带支付实例返回`PARAM_INVALID`。容量、普通原子替换、独立遣散、费用不足、版本/幂等冲突继续原契约，不另放宽。

## 部署与旧局

不改正式种子、公共配置、结构或迁移文件。当前种子已有三条完整方式；程序只改变新建局冻结及运行时精确准入，部署后新开局生效。不回填旧局副本、不升级旧冻结方式，也不补卡/重洗。与本轮无关的羁绊保持关闭。

本轮仅H2服务级取样，见[样例目录](../target/partner-special-methods-20261216/samples/)；标记ISOLATED_H2_SERVICE_NOT_HTTP，不伪装HTTP统一包装。客户端需后续适配上述选物与持有区别，本轮未修改客户端。
