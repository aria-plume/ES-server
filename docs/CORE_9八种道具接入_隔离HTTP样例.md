# CORE_9八种道具隔离HTTP样例

2026-12-07。以下来自MySQL/InnoDB隔离环境的真实HTTP，不是公网验收。注册、登录、房间选角、正常打工获取金币、移动到商店之后，按配置价格取得道具；注册后无运行数据直写。所有请求持续认证与真实心跳，凭据正文不入样例。

## 奖杯出售

完整真实请求：

```json
{
  "stateVersion": 112,
  "payload": {
    "playerItemId": 3
  },
  "actionType": "SHOP_SELL_ITEM",
  "requestId": "9b524ea4-86cf-4031-a27c-457ece64e023",
  "playerId": 6
}
```

以下仅为原响应的data.itemSell投影，不是完整data，也不是重新包装的原始HTTP响应。完整Result、resultType、playerViewState及日志保存在同目录JSON的samples.soldTrophy.response。

```json
{
  "playerItemId": 3,
  "itemId": 1023,
  "itemName": "奖杯",
  "itemType": "CONSUMABLE",
  "locationAfter": "DISCARD",
  "sellPrice": 0,
  "coinsAfter": 4,
  "prestigeAfter": 2,
  "itemTypeText": "消耗品",
  "locationAfterText": "DISCARD",
  "prestigeGranted": 2
}
```

prestigeGranted为本次2，prestigeAfter是余额；sellPrice是0金币。测试以同一请求再次提交，响应相同、声望没有再加。同一持有实例换新ID再次出售会拒绝；该分支另有服务级并发与回滚证据。

## 穿戴提琴

实际请求：

```json
{
  "stateVersion": 107,
  "payload": {
    "playerItemId": 1
  },
  "actionType": "EQUIP_ITEM",
  "requestId": "6cfa8605-16c0-4c64-87c6-f788e5b9db5d",
  "playerId": 6
}
```

玩家视图字段投影，原始路径samples.equipViolin.response.data.playerViewState.players中对应playerId：

```json
{
  "playerId": 6,
  "effectiveAttributes": {
    "strength": 3,
    "speed": 2,
    "social": 2,
    "charm": 3,
    "magic": 2,
    "mind": 4
  },
  "currentSpeedPoints": 2,
  "currentSocialPoints": 0,
  "activeItemEffects": []
}
```
## 穿戴耳机

实际请求：

```json
{
  "stateVersion": 108,
  "payload": {
    "playerItemId": 2
  },
  "actionType": "EQUIP_ITEM",
  "requestId": "4aff3d3c-641a-4142-84ea-8e94b3f899a9",
  "playerId": 6
}
```

玩家视图字段投影，原始路径samples.equipHeadphones.response.data.playerViewState.players中对应playerId：

```json
{
  "playerId": 6,
  "effectiveAttributes": {
    "strength": 3,
    "speed": 2,
    "social": 2,
    "charm": 3,
    "magic": 2,
    "mind": 6
  },
  "currentSpeedPoints": 2,
  "currentSocialPoints": 0,
  "activeItemEffects": []
}
```
## 使用蛋糕

实际请求：

```json
{
  "stateVersion": 116,
  "payload": {
    "playerItemId": 4
  },
  "actionType": "USE_ITEM",
  "requestId": "1ff6bfb1-6bbd-4335-a6b1-5399db629f9e",
  "playerId": 6
}
```

玩家视图字段投影，原始路径samples.useCake.response.data.playerViewState.players中对应playerId：

```json
{
  "playerId": 6,
  "effectiveAttributes": {
    "strength": 5,
    "speed": 4,
    "social": 4,
    "charm": 5,
    "magic": 4,
    "mind": 8
  },
  "currentSpeedPoints": 2,
  "currentSocialPoints": 1,
  "activeItemEffects": [
    {
      "effectId": 1,
      "itemId": 1016,
      "playerItemId": 4,
      "gameItemCardId": 139,
      "operationId": "1ff6bfb1-6bbd-4335-a6b1-5399db629f9e",
      "durationBasis": "PERSONAL_TURN",
      "startsPersonalTurn": 28,
      "expiresPersonalTurn": 28,
      "currentPersonalTurn": 28,
      "status": "ACTIVE",
      "effective": true,
      "attributes": {
        "mind": 2,
        "strength": 2,
        "social": 2,
        "speed": 2,
        "charm": 2,
        "magic": 2
      }
    }
  ]
}
```
## 使用纸杯蛋糕

实际请求：

```json
{
  "stateVersion": 118,
  "payload": {
    "playerItemId": 5
  },
  "actionType": "USE_ITEM",
  "requestId": "54aef46d-719e-4114-8934-2fb115e4ea62",
  "playerId": 6
}
```

玩家视图字段投影，原始路径samples.useCupcake.response.data.playerViewState.players中对应playerId：

```json
{
  "playerId": 6,
  "effectiveAttributes": {
    "strength": 5,
    "speed": 4,
    "social": 6,
    "charm": 5,
    "magic": 4,
    "mind": 8
  },
  "currentSpeedPoints": 2,
  "currentSocialPoints": 0,
  "activeItemEffects": [
    {
      "effectId": 1,
      "itemId": 1016,
      "playerItemId": 4,
      "gameItemCardId": 139,
      "operationId": "1ff6bfb1-6bbd-4335-a6b1-5399db629f9e",
      "durationBasis": "PERSONAL_TURN",
      "startsPersonalTurn": 28,
      "expiresPersonalTurn": 28,
      "currentPersonalTurn": 28,
      "status": "ACTIVE",
      "effective": true,
      "attributes": {
        "mind": 2,
        "strength": 2,
        "social": 2,
        "speed": 2,
        "charm": 2,
        "magic": 2
      }
    },
    {
      "effectId": 2,
      "itemId": 1004,
      "playerItemId": 5,
      "gameItemCardId": 127,
      "operationId": "54aef46d-719e-4114-8934-2fb115e4ea62",
      "durationBasis": "PERSONAL_TURN",
      "startsPersonalTurn": 28,
      "expiresPersonalTurn": 28,
      "currentPersonalTurn": 28,
      "status": "ACTIVE",
      "effective": true,
      "attributes": {
        "mind": 0,
        "strength": 0,
        "social": 2,
        "speed": 0,
        "charm": 0,
        "magic": 0
      }
    }
  ]
}
```

## 重启后恢复

原始响应路径samples.restored.data.players；以下为同一玩家投影：

```json
{
  "playerId": 6,
  "effectiveAttributes": {
    "strength": 5,
    "speed": 4,
    "social": 6,
    "charm": 5,
    "magic": 4,
    "mind": 8
  },
  "currentSpeedPoints": 2,
  "currentSocialPoints": 0,
  "activeItemEffects": [
    {
      "effectId": 1,
      "itemId": 1016,
      "playerItemId": 4,
      "gameItemCardId": 139,
      "operationId": "1ff6bfb1-6bbd-4335-a6b1-5399db629f9e",
      "durationBasis": "PERSONAL_TURN",
      "startsPersonalTurn": 28,
      "expiresPersonalTurn": 28,
      "currentPersonalTurn": 28,
      "status": "ACTIVE",
      "effective": true,
      "attributes": {
        "mind": 2,
        "strength": 2,
        "social": 2,
        "speed": 2,
        "charm": 2,
        "magic": 2
      }
    },
    {
      "effectId": 2,
      "itemId": 1004,
      "playerItemId": 5,
      "gameItemCardId": 127,
      "operationId": "54aef46d-719e-4114-8934-2fb115e4ea62",
      "durationBasis": "PERSONAL_TURN",
      "startsPersonalTurn": 28,
      "expiresPersonalTurn": 28,
      "currentPersonalTurn": 28,
      "status": "ACTIVE",
      "effective": true,
      "attributes": {
        "mind": 0,
        "strength": 0,
        "social": 2,
        "speed": 0,
        "charm": 0,
        "magic": 0
      }
    }
  ]
}
```

## 结束当个人回合后到期

原始响应路径samples.expired.data.players；以下为同一玩家投影：

```json
{
  "playerId": 6,
  "effectiveAttributes": {
    "strength": 3,
    "speed": 2,
    "social": 2,
    "charm": 3,
    "magic": 2,
    "mind": 6
  },
  "currentSpeedPoints": 2,
  "currentSocialPoints": 2,
  "activeItemEffects": []
}
```

[完整隔离HTTP JSON](CORE_9八种道具接入_隔离HTTP样例.json)保存原统一包装和请求；没有改点、改价格、改费用或直接增加金币/进度。已实际HTTP覆盖1008、1027、1023、1016、1004；1009、1014、1020的属性/装备/资源行为为隔离服务级测试，不称为逐卡HTTP。负数装备增量仅用纯计算隔离夹具验证，不开放额外负属性装备。

[契约](CORE_9八种道具接入_接口交接.md)；[验收记录](CORE_9八种道具接入_验收记录.md)。Godot未修改，本地完成、尚未部署。需要用户决策的点：本轮未发现。
