# CORE_9现有卡勘误隔离样例

日期：2026-12-06。本地隔离数据，不是公网验收；无密码、Bearer正文或登录回执。HTTP响应来自MySQL/InnoDB隔离服务真实端点，统一包装、null与省略保持原样；服务级3/4示例另行标明，不冒充HTTP。

## 本回合接取后拒绝预览

`GET /api/v1/games/3/checks/preview?actionType=QUEST_FULL_SOCIAL_CHECK&questId=121&attributeType=MIND`，GET无请求体。完整真实响应：

```json
{
  "code": 1,
  "data": {
    "canStart": false,
    "diceProtocol": "SERVER_DICE_V1",
    "unavailableReason": "本个人回合已实际花过社交点，不能发起满社交判定",
    "unavailableReasonCode": "RESOURCE_NOT_ENOUGH",
    "actionType": "QUEST_FULL_SOCIAL_CHECK"
  },
  "errorCode": null,
  "msg": "success"
}
```

## 已接取于上回合：用药后4/5仍可发起，费用4

`GET /api/v1/games/3/checks/preview?actionType=QUEST_FULL_SOCIAL_CHECK&questId=121&attributeType=MIND`，GET无请求体。完整真实响应：

```json
{
  "code": 1,
  "data": {
    "actionType": "QUEST_FULL_SOCIAL_CHECK",
    "diceProtocol": "SERVER_DICE_V1",
    "questId": 121,
    "playerQuestId": 3,
    "content": "到云宝家花费所有社交点（满）进行一次心灵判定，≥7为成功",
    "businessType": "QUEST",
    "socialCost": 4,
    "speedCost": 0,
    "difficulty": 7,
    "modifier": 0,
    "attributeOptions": [
      {
        "attributeType": "MIND",
        "attributeValue": 4,
        "canSelect": true,
        "unavailableReason": null
      }
    ],
    "attributeType": "MIND",
    "requiresAttributeSelection": false,
    "attributeValue": 4,
    "canStart": true,
    "unavailableReasonCode": null,
    "pendingFixedDice": null,
    "stateVersion": 23
  },
  "errorCode": null,
  "msg": "success"
}
```

## 022尚未选属性，不等于花过社交

`GET /api/v1/games/3/checks/preview?actionType=QUEST_FULL_SOCIAL_CHECK&questId=122`，GET无请求体。完整真实响应：

```json
{
  "code": 1,
  "data": {
    "actionType": "QUEST_FULL_SOCIAL_CHECK",
    "diceProtocol": "SERVER_DICE_V1",
    "questId": 122,
    "playerQuestId": 4,
    "content": "到暮光城堡花费所有社交点（满）进行任意种类的判定，≥8则成功",
    "businessType": "QUEST",
    "socialCost": 5,
    "speedCost": 0,
    "difficulty": 8,
    "modifier": 0,
    "attributeOptions": [
      {
        "attributeType": "STRENGTH",
        "attributeValue": 3,
        "canSelect": true,
        "unavailableReason": null
      },
      {
        "attributeType": "SPEED",
        "attributeValue": 3,
        "canSelect": true,
        "unavailableReason": null
      },
      {
        "attributeType": "SOCIAL",
        "attributeValue": 5,
        "canSelect": true,
        "unavailableReason": null
      },
      {
        "attributeType": "CHARM",
        "attributeValue": 3,
        "canSelect": true,
        "unavailableReason": null
      },
      {
        "attributeType": "MAGIC",
        "attributeValue": 3,
        "canSelect": true,
        "unavailableReason": null
      },
      {
        "attributeType": "MIND",
        "attributeValue": 4,
        "canSelect": true,
        "unavailableReason": null
      }
    ],
    "attributeType": null,
    "requiresAttributeSelection": true,
    "attributeValue": null,
    "canStart": false,
    "unavailableReasonCode": "ATTRIBUTE_REQUIRED",
    "pendingFixedDice": null,
    "stateVersion": 30
  },
  "errorCode": null,
  "msg": "success"
}
```

## 三点余额对四点面板（服务级证据）

以下是Core9CardErrataIntegrationTest的ISOLATED_SERVICE_PROJECTION，不是完整HTTP响应，未重新包装成Result。有效天琴提供3社交，任务于上一个个人回合接取；当前回合喝药后面板4、剩余3。原始路径为service.preview和service.preparedAction.pendingCheck。

```json
{
  "socialBefore": 3,
  "effectiveSocial": 4,
  "preview": {
    "actionType": "QUEST_FULL_SOCIAL_CHECK",
    "diceProtocol": "SERVER_DICE_V1",
    "questId": 121,
    "playerQuestId": 18,
    "content": "到云宝家花费所有社交点（满）进行一次心灵判定，≥7为成功",
    "businessType": "QUEST",
    "socialCost": 3,
    "speedCost": 0,
    "difficulty": 7,
    "modifier": 0,
    "attributeOptions": [
      {
        "attributeType": "MIND",
        "attributeValue": 3,
        "canSelect": true,
        "unavailableReason": null
      }
    ],
    "attributeType": "MIND",
    "requiresAttributeSelection": false,
    "attributeValue": 3,
    "canStart": true,
    "unavailableReasonCode": null,
    "pendingFixedDice": null,
    "stateVersion": 5
  },
  "preparedActionProjection": {
    "pendingCheck": {
      "attemptNo": 1,
      "attributeType": "MIND",
      "attributeValue": 3,
      "authorizationRound": 0,
      "businessSourceId": 18,
      "businessType": "QUEST",
      "canConfirm": true,
      "canDraw": false,
      "canReroll": false,
      "cancellationReason": null,
      "checkId": 3,
      "currentRoll": {
        "origin": "PLAYER",
        "rawDice": 2,
        "generatedAt": "2026-12-06T16:27:30.350152200",
        "effectiveDice": 2,
        "fixedEffectId": null,
        "fixedEffectSource": null,
        "authorizationRound": 0
      },
      "diceProtocol": "SERVER_DICE_V1",
      "diceState": "ROLLED",
      "difficulty": 7,
      "drawUnavailableReason": "ALREADY_GENERATED",
      "expiresAt": "2026-12-06T16:29:30",
      "fallbackUsed": false,
      "gameId": 18,
      "modifier": 0,
      "nextRerollSocialCost": 0,
      "personalTurnNo": 2,
      "playerId": 35,
      "preparation": {
        "cellId": 100007,
        "sourceId": 18,
        "questCode": "OFFICIAL_QUEST_021",
        "serverDice": {
          "phase": "ROLLED",
          "rolls": [
            {
              "origin": "PLAYER",
              "rawDice": 2,
              "generatedAt": "2026-12-06T16:27:30.350152200",
              "effectiveDice": 2,
              "fixedEffectId": null,
              "fixedEffectSource": null,
              "authorizationRound": 0
            }
          ],
          "current": {
            "origin": "PLAYER",
            "rawDice": 2,
            "generatedAt": "2026-12-06T16:27:30.350152200",
            "effectiveDice": 2,
            "fixedEffectId": null,
            "fixedEffectSource": null,
            "authorizationRound": 0
          }
        },
        "socialCost": 3,
        "operationId": "740997a0-969b-4104-b263-7654cf4818d3",
        "businessType": "QUEST",
        "diceProtocol": "SERVER_DICE_V1"
      },
      "questId": 121,
      "questResolution": null,
      "remainingSocial": 0,
      "rerollChain": {
        "personalTurnNo": 2,
        "claimed": false,
        "checkId": null,
        "status": "UNCLAIMED",
        "freeUsed": false,
        "paidUsed": false
      },
      "rerollUnavailableReason": "NO_ACTIVE_SWEETIE_BELLE",
      "rollType": "INITIAL",
      "settlementOperationId": null,
      "socialCost": 3,
      "stateVersion": 6,
      "status": "WAITING_ROLL"
    }
  }
}
```

## 正式准备、确认与主动提交

以下为真实HTTP投影，不是完整GameActionResponse。完整统一包装保存在同目录JSON样例；这里明确提取路径为samples.quest21FirstPrepared.response.data.pendingCheck与samples.quest21FirstConfirmed.response.data.checkResult。prepare仍有resultType和playerViewState，不能把pendingCheck当作整个data。

```json
{
  "request": {
    "payload": {
      "questId": 121,
      "attributeType": "MIND",
      "diceProtocol": "SERVER_DICE_V1"
    },
    "actionType": "QUEST_FULL_SOCIAL_CHECK",
    "requestId": "07556962-c43c-4cd4-acb7-c76a97602b8a",
    "playerId": 5,
    "stateVersion": 23
  },
  "pendingCheck": {
    "attemptNo": 1,
    "attributeType": "MIND",
    "attributeValue": 4,
    "authorizationRound": 0,
    "businessSourceId": 3,
    "businessType": "QUEST",
    "canConfirm": true,
    "canDraw": false,
    "canReroll": false,
    "cancellationReason": null,
    "checkId": 4,
    "currentRoll": {
      "origin": "PLAYER",
      "rawDice": 6,
      "generatedAt": "2026-12-06T16:27:05.887510500",
      "effectiveDice": 6,
      "fixedEffectId": null,
      "fixedEffectSource": null,
      "authorizationRound": 0
    },
    "diceProtocol": "SERVER_DICE_V1",
    "diceState": "ROLLED",
    "difficulty": 7,
    "drawUnavailableReason": "ALREADY_GENERATED",
    "expiresAt": "2026-12-06T16:29:05",
    "fallbackUsed": false,
    "gameId": 3,
    "modifier": 0,
    "nextRerollSocialCost": 0,
    "personalTurnNo": 4,
    "playerId": 5,
    "preparation": {
      "cellId": 100007,
      "sourceId": 3,
      "questCode": "OFFICIAL_QUEST_021",
      "serverDice": {
        "phase": "ROLLED",
        "rolls": [
          {
            "origin": "PLAYER",
            "rawDice": 6,
            "generatedAt": "2026-12-06T16:27:05.887510500",
            "effectiveDice": 6,
            "fixedEffectId": null,
            "fixedEffectSource": null,
            "authorizationRound": 0
          }
        ],
        "current": {
          "origin": "PLAYER",
          "rawDice": 6,
          "generatedAt": "2026-12-06T16:27:05.887510500",
          "effectiveDice": 6,
          "fixedEffectId": null,
          "fixedEffectSource": null,
          "authorizationRound": 0
        }
      },
      "socialCost": 4,
      "operationId": "07556962-c43c-4cd4-acb7-c76a97602b8a",
      "businessType": "QUEST",
      "diceProtocol": "SERVER_DICE_V1"
    },
    "questId": 121,
    "questResolution": null,
    "remainingSocial": 0,
    "rerollChain": {
      "personalTurnNo": 4,
      "claimed": false,
      "checkId": null,
      "status": "UNCLAIMED",
      "freeUsed": false,
      "paidUsed": false
    },
    "rerollUnavailableReason": "NO_ACTIVE_SWEETIE_BELLE",
    "rollType": "INITIAL",
    "settlementOperationId": null,
    "socialCost": 4,
    "stateVersion": 24,
    "status": "WAITING_ROLL"
  },
  "confirmRequest": {
    "requestId": "eb344514-2617-4c47-a97d-bddce1b61299",
    "authorizationRound": 0,
    "stateVersion": 24
  },
  "checkResult": {
    "dice": 6,
    "attributeType": "MIND",
    "attributeValue": 4,
    "modifier": 0,
    "finalValue": 10,
    "difficulty": 7,
    "success": true,
    "attributeTypeText": "心灵"
  }
}
```

确认只结算该check，不自动SUBMIT_QUEST；最终成功仍先READY_TO_SUBMIT。完整JSON中quest21Submit、quest22Submit保存随后通过本人actions的主动提交结果。准备及确认均实际以原requestId重放并断言响应相同。

## 018任务板文字（HTTP投影）

原始路径：samples.offers018.response.data.offers中对应实例；只截取已有字段，未修改旧description。

```json
{
  "questId": 118,
  "questCode": "OFFICIAL_QUEST_018",
  "questName": "共度难关",
  "description": "携带有伙伴的情况下到达谐律之树",
  "locationText": "韵律之树（B22）",
  "requiredCellTag": "TREE_OF_HARMONY"
}
```

[完整隔离HTTP样例JSON](CORE_9现有卡勘误_隔离HTTP样例.json)保存本次取样，包含准备/确认/提交的完整真实响应和公开地图。外围method/path/requestBody是测试记录元信息，GET的requestBody={}只是采样占位，真实请求无body；response本身未重建。无需用样例局号、玩家号访问公网。

[契约](CORE_9现有卡勘误_接口交接.md)；[验收记录](CORE_9现有卡勘误_验收记录.md)。需要用户决策的点：本轮未发现。

