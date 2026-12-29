# CORE_9后八种道具隔离HTTP样例

2026-12-07。仅本机隔离MySQL真实HTTP，不是公网验收，Godot未改。原件是同名JSON的证据集合，根databaseKind/verification/samples不是服务端DTO；每个response或下列GET对象才是原始Result包装。JSON逐字节复制原件，不重包PendingCheckVO为GameActionResponse，不补造缺失字段或省略null。

[完整原始JSON](CORE_9后八种道具_隔离HTTP样例.json)；[准确契约](CORE_9后八种道具_接口交接.md)；[验收边界](CORE_9后八种道具_验收记录.md)。身份凭据未纳入样例，注册登录仅是正常测试前置。

## 原始空值与拒绝

GET checks/pending，完整原始Result（samples.emptyPending）：

```json
{
  "code": 1,
  "data": null,
  "errorCode": null,
  "msg": "success"
}
```
GET shop/current的samples.emptyReservations是完整Result，reservedItems=[]是没有预留，不代表普通货架为空。空货架发动分支仅有服务级证据，不冒充HTTP。

宝石USE_ITEM完整请求（samples.gemUseRejected.request）：

```json
{
  "actionType": "USE_ITEM",
  "payload": {
    "playerItemId": 2
  },
  "stateVersion": 66,
  "playerId": 6,
  "requestId": "f1ea01ec-78bc-4a2f-95e0-dbd3fb862034"
}
```
完整原始错误Result（samples.gemUseRejected.response）：

```json
{
  "code": 0,
  "data": null,
  "errorCode": "ACTION_NOT_AVAILABLE",
  "msg": "该道具不能使用；奖杯仅成功出售时获得声望"
}
```
该旧复用提示包含奖杯说明；稳定拒绝码为ACTION_NOT_AVAILABLE，不以文案将宝石认成奖杯。测试核验版本、道具未变，不把拒绝当作已消耗。

## 话筒与免费刷新

以下为真实请求，不含Authorization正文：

```json
{
  "actionType": "USE_ITEM",
  "payload": {
    "playerItemId": 1
  },
  "stateVersion": 66,
  "playerId": 6,
  "requestId": "ab71a766-0b70-4315-bc24-eeec5cce457b"
}
```
```json
{
  "actionType": "SHOP_REFRESH",
  "payload": {},
  "stateVersion": 69,
  "playerId": 6,
  "requestId": "f4b6da09-1726-41e9-b028-9008b27ac9d9"
}
```
精确投影：samples.freeRefresh.response.data.itemOperation（不是完整Result）：

```json
{
  "freeShopRefreshes": 1,
  "loadCapacity": 3,
  "partnerSlotsUsed": 0,
  "staffGapEnabled": false,
  "trailers": [],
  "socialAfter": 1,
  "coinsAfter": 1,
  "socialSpent": 0,
  "refreshCreditsConsumed": 1,
  "pendingRewardsCreated": []
}
```
精确投影：samples.freeRefresh.response.data.shopRefresh.socialCost=0。免费优先消耗额度，socialSpent=0，不扣再退。完整playerViewState、availableActions等在原始JSON，客户端不能把上述投影当作data全部。

## 望远镜取消

首次发动请求：

```json
{
  "actionType": "USE_ITEM",
  "payload": {
    "playerItemId": 3
  },
  "stateVersion": 67,
  "playerId": 6,
  "requestId": "91d113e4-748e-4b23-871e-e71277111a19"
}
```
精确投影：samples.useTelescope.response.data.playerViewState.engineState.pendingReward：

```json
{
  "rewardId": 1,
  "playerId": 6,
  "kind": "TELESCOPE",
  "sourceType": "TELESCOPE",
  "canResolve": true,
  "hasAuthority": true,
  "capacitySatisfied": true,
  "requiresReplacement": false,
  "canExecute": true,
  "executeUnavailableReason": null,
  "unavailableReason": null,
  "canAbandon": true,
  "abandonUnavailableReason": null,
  "candidates": [
    {
      "cardId": 125,
      "itemId": 1003,
      "shelfSlotId": 31,
      "configuration": {
        "id": 1003,
        "enabled": 1,
        "item_tag": null,
        "buy_price": 1,
        "deck_type": "SHOP",
        "item_name": "苹果",
        "item_type": "CONSUMABLE",
        "created_at": "2026-07-19T18:28:15",
        "sell_price": 0,
        "source_row": 4,
        "updated_at": "2026-07-19T18:28:15",
        "description": "使用后此回合团队速度+2",
        "effect_type": null,
        "purchasable": 1,
        "effect_value": null,
        "effect_config": null,
        "item_category": "食品",
        "attr_mind_delta": 0,
        "deck_copy_count": 2,
        "attr_charm_delta": 0,
        "attr_magic_delta": 0,
        "attr_speed_delta": 2,
        "effect_attribute": null,
        "attr_social_delta": 0,
        "special_effect_id": null,
        "attr_strength_delta": 0,
        "attribute_duration_type": "TURN",
        "attribute_duration_value": 1
      },
      "canExecute": true,
      "executeUnavailableReason": null,
      "capacitySatisfied": true
    },
    {
      "cardId": 126,
      "itemId": 1003,
      "shelfSlotId": 32,
      "configuration": {
        "id": 1003,
        "enabled": 1,
        "item_tag": null,
        "buy_price": 1,
        "deck_type": "SHOP",
        "item_name": "苹果",
        "item_type": "CONSUMABLE",
        "created_at": "2026-07-19T18:28:15",
        "sell_price": 0,
        "source_row": 4,
        "updated_at": "2026-07-19T18:28:15",
        "description": "使用后此回合团队速度+2",
        "effect_type": null,
        "purchasable": 1,
        "effect_value": null,
        "effect_config": null,
        "item_category": "食品",
        "attr_mind_delta": 0,
        "deck_copy_count": 2,
        "attr_charm_delta": 0,
        "attr_magic_delta": 0,
        "attr_speed_delta": 2,
        "effect_attribute": null,
        "attr_social_delta": 0,
        "special_effect_id": null,
        "attr_strength_delta": 0,
        "attribute_duration_type": "TURN",
        "attribute_duration_value": 1
      },
      "canExecute": true,
      "executeUnavailableReason": null,
      "capacitySatisfied": true
    },
    {
      "cardId": 127,
      "itemId": 1004,
      "shelfSlotId": 33,
      "configuration": {
        "id": 1004,
        "enabled": 1,
        "item_tag": null,
        "buy_price": 1,
        "deck_type": "SHOP",
        "item_name": "纸杯蛋糕",
        "item_type": "CONSUMABLE",
        "created_at": "2026-07-19T18:28:15",
        "sell_price": 0,
        "source_row": 5,
        "updated_at": "2026-07-19T18:28:15",
        "description": "使用后此回合团队社交+2",
        "effect_type": null,
        "purchasable": 1,
        "effect_value": null,
        "effect_config": null,
        "item_category": "食品",
        "attr_mind_delta": 0,
        "deck_copy_count": 2,
        "attr_charm_delta": 0,
        "attr_magic_delta": 0,
        "attr_speed_delta": 0,
        "effect_attribute": null,
        "attr_social_delta": 2,
        "special_effect_id": null,
        "attr_strength_delta": 0,
        "attribute_duration_type": "TURN",
        "attribute_duration_value": 1
      },
      "canExecute": true,
      "executeUnavailableReason": null,
      "capacitySatisfied": true
    }
  ]
}
```
取消请求：

```json
{
  "actionType": "RESOLVE_TURN_START_EFFECT",
  "payload": {
    "abandon": true,
    "rewardId": 1
  },
  "stateVersion": 68,
  "playerId": 6,
  "requestId": "4d2326cf-4a5d-4608-a5ef-1e7d3f91d097"
}
```
取消后pendingReward=null，不退已耗卡。本HTTP分支是取消，不是锁货或购买验收；锁货、公开归属、他人拒买及失效候选由隔离事务专项验证。

## 宝石两份奖励

成功出售请求：

```json
{
  "actionType": "SHOP_SELL_ITEM",
  "payload": {
    "playerItemId": 2
  },
  "stateVersion": 70,
  "playerId": 6,
  "requestId": "e6c5394c-68a9-45db-a98f-700ab916b608"
}
```
精确投影：samples.sellGem.response.data.itemOperation.pendingRewardsCreated：

```json
[
  {
    "kind": "ITEM",
    "claimCount": 1,
    "sourceId": 2,
    "sourceType": "GEM_SALE_REWARD",
    "rewardId": 2
  },
  {
    "kind": "ITEM",
    "claimCount": 1,
    "sourceId": 2,
    "sourceType": "GEM_SALE_REWARD",
    "rewardId": 3
  }
]
```
精确投影：samples.sellGem.response.data.deckDraws：

```json
[
  {
    "drawBatchId": "9135913c-dfe9-4d8a-947e-0316e96cfc6c",
    "deckType": "ITEM",
    "source": "GEM_SALE_REWARD",
    "requestedCount": 2,
    "actualCount": 2,
    "shortage": false,
    "shortageCode": null,
    "message": null
  }
]
```
第一份领取、第二份放弃的两个真实请求：

```json
{
  "actionType": "RESOLVE_TURN_START_EFFECT",
  "payload": {
    "cardId": 131,
    "rewardId": 2
  },
  "stateVersion": 71,
  "playerId": 6,
  "requestId": "fec04ab1-8c65-4b01-a801-52169d5dce89"
}
```
```json
{
  "actionType": "RESOLVE_TURN_START_EFFECT",
  "payload": {
    "abandon": true,
    "rewardId": 3
  },
  "stateVersion": 72,
  "playerId": 6,
  "requestId": "3c7f85b5-b12b-4cf0-960c-0b861613bf2a"
}
```
两份不是二选一，每个rewardId各自claimCount=1。实际道具取得沿用原FIFO：可信领取成功后可用GET /items查询playerItemId，不能把请求cardId当玩家实例ID，也不能把待选当已到账。原请求重放的整个Result字节语义相同，未重复抽牌。

## 重启及未走HTTP的分支

samples.restored是应用关闭再启动后真实GET player-view的完整Result；不是重建游戏或重发奖励。精确投影samples.restored.data.engineState.itemState：

```json
{
  "freeShopRefreshes": 1,
  "loadCapacity": 3,
  "partnerSlotsUsed": 0,
  "staffGapEnabled": false,
  "trailers": []
}
```
本次HTTP从注册、30秒选角建局、普通打工赚钱、正常移动取得三张新卡，全程6次真实心跳；只在初始化确定商品实卡，不直接写运行金币、位置、任务或效果。其余五种新卡、两把法杖/两辆拖车/两本故事书、空货架、少抽与故障回滚的证据是服务级真实数据库事务，见验收记录，不标为HTTP。

需要用户决策的点：本轮未发现未决项。尚未部署、客户端未接入。
