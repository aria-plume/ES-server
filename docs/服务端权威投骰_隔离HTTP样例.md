# 服务端权威投骰：完整隔离 HTTP 请求与响应

> 历史样例：红方“当前点不变、下一投固定6”已被2026-12-10本地修正替代。以下旧响应保持原件，不回填新值。现行仅修改当前已出点待确认轮，见[新契约](CORE_9红方当前改点_接口交接.md)及[本轮真实隔离HTTP](CORE_9红方当前改点_隔离HTTP样例.md)，尚未部署。

2026-11-27样例勘误。本轮只改测试和文档，不改业务、接口行为、数据库结构或Godot；未部署、未操作真实对局。本页取自重新运行的隔离H2真实HTTP，不是公网验收，也不把历史MySQL结果当成本轮验证。

## 证据与阅读规则

- 原件：`D:\ES\target\verification-server-dice-samples-20261127\run-657e6c7e-afa9-43ac-a492-31734dc2d663\http-h2.json`，sampleFormatVersion=2，共16组。
- 每组response直接保存HTTP收到的完整统一JSON包装。下面只做缩进，没有将提取对象重新塞进新建的data，没有截断playerViewState等字段，也没有补齐省略字段。
- method/path/requestBody取自同一次请求；认证通过测试账号Bearer令牌执行，但口令、Token及认证头不保存或展示。GET的requestBody=null只表示没有发送请求体。
- 旧workPrepared/questPrepared是原actions的`data.pendingCheck`投影，不是完整GameActionResponse；旧forestAfterReroll为draw后的点。旧证据不改写，本页替代其交接用途。
- 同类业务多次尝试时保留首次对应请求/响应；四业务准备样例与其confirm样例的checkId相互匹配。业务判定失败仍可能是HTTP业务请求成功包装code=1，按实际checkResult判定。

## 客户端固定读取路径

| 接口 | 响应data类型 | 点数/状态读取 |
|---|---|---|
| 首次/actions出点 | GameActionResponse | data.pendingCheck.currentRoll.effectiveDice |
| /reroll | PendingCheckVO | data.diceState=WAITING_DRAW；data.currentRoll字段省略 |
| /draw | PendingCheckVO | data.currentRoll.effectiveDice；出点后ROLLED |
| /confirm | CheckRollResponse | data.checkResult/workResult/movement等最终结算结构 |
| 技能/actions | GameActionResponse | data.playerViewState.engineState.pendingCheck.currentRoll与同层pendingFixedDice |
| GET /checks/pending | PendingCheckVO或null | data.currentRoll/data.pendingFixedDice |
| GET /player-view | PlayerViewResponse | data.engineState.pendingCheck.currentRoll与同层pendingFixedDice |

以下没有单独投影JSON。每个“原始证据路径”指向原件中的完整response，不意味着所有接口data都属于同一种DTO。业务与兼容规则见[接口交接](服务端权威投骰_接口交接.md)。

## 任选属性尚未选择

预览仅查询：attributeType/attributeValue为null，保留attributeOptions；canStart=false，原因ATTRIBUTE_REQUIRED。

原始证据路径：`$.samples["workPreviewUnselected"].response`。

请求：`GET /api/v1/games/1/checks/preview?actionType=WORK`。

请求体：无。

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "actionType": "WORK",
    "diceProtocol": "SERVER_DICE_V1",
    "rule": {
      "id": 90000101,
      "cell_id": 90000104,
      "required_cell_tag": null,
      "attribute_type": "ANY",
      "difficulty": 8,
      "social_cost": 2,
      "reward_coins": 2,
      "created_at": "2026-11-27T19:44:56.143299",
      "updated_at": "2026-11-27T19:44:56.143299"
    },
    "businessType": "WORK",
    "socialCost": 2,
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
        "attributeValue": 2,
        "canSelect": true,
        "unavailableReason": null
      },
      {
        "attributeType": "SOCIAL",
        "attributeValue": 2,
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
        "attributeValue": 2,
        "canSelect": true,
        "unavailableReason": null
      },
      {
        "attributeType": "MIND",
        "attributeValue": 2,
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

## 已明确选择属性的预览

仍然只读，未出点。

原始证据路径：`$.samples["workPreviewSelected"].response`。

请求：`GET /api/v1/games/1/checks/preview?actionType=WORK&attributeType=MAGIC`。

请求体：无。

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "actionType": "WORK",
    "diceProtocol": "SERVER_DICE_V1",
    "rule": {
      "id": 90000101,
      "cell_id": 90000104,
      "required_cell_tag": null,
      "attribute_type": "ANY",
      "difficulty": 8,
      "social_cost": 2,
      "reward_coins": 2,
      "created_at": "2026-11-27T19:44:56.143299",
      "updated_at": "2026-11-27T19:44:56.143299"
    },
    "businessType": "WORK",
    "socialCost": 2,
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
        "attributeValue": 2,
        "canSelect": true,
        "unavailableReason": null
      },
      {
        "attributeType": "SOCIAL",
        "attributeValue": 2,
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
        "attributeValue": 2,
        "canSelect": true,
        "unavailableReason": null
      },
      {
        "attributeType": "MIND",
        "attributeValue": 2,
        "canSelect": true,
        "unavailableReason": null
      }
    ],
    "attributeType": "MAGIC",
    "requiresAttributeSelection": true,
    "attributeValue": 2,
    "canStart": true,
    "unavailableReasonCode": null,
    "pendingFixedDice": null,
    "stateVersion": 30
  },
  "errorCode": null,
  "msg": "success"
}
```

## QUEST首次正式准备

完整GameActionResponse，不能将data.pendingCheck投影充当data。

原始证据路径：`$.samples["firstActions.QUEST"].response`。

请求：`POST /api/v1/games/1/actions`。

实际请求体：

```json
{
  "payload": {
    "questId": 113,
    "attributeType": "SOCIAL",
    "diceProtocol": "SERVER_DICE_V1"
  },
  "actionType": "QUEST_SOCIAL_CHECK",
  "requestId": "1a4a8ac8-220e-4767-a318-1b81b7f27c21",
  "playerId": 1,
  "stateVersion": 5
}
```

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "actionType": "QUEST_SOCIAL_CHECK",
    "actionTypeText": "任务判定",
    "animations": [],
    "bossProgress": null,
    "deckDraws": [],
    "gameId": 1,
    "investigation": null,
    "itemSell": null,
    "itemUse": null,
    "logs": [
      "服务端已出点，请确认，尚未结算。"
    ],
    "movement": null,
    "newStateVersion": 6,
    "nextAvailableActions": [
      {
        "actionType": "ABANDON_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "放弃任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "ACCEPT_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "接取任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DISCARD_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "弃置道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DISMISS_PARTNER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "遣散伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DRAW_PARTNER_OFFER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "翻开伙伴候选",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "END_TURN",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "结束回合",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "EQUIP_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "装备道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "MOVE_ONE_STEP",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "移动",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "PAY_QUEST_RESOURCE",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "支付任务资源",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "PLAY_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "打出道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "QUEST_FULL_SOCIAL_CHECK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "满社交任务判定",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "QUEST_SOCIAL_CHECK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "任务判定",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RECRUIT_PARTNER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "招募伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RECRUIT_PARTNER_FROM_OFFER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "从候选中招募伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "REFRESH_QUEST_OFFERS",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "刷新公共任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RESOLVE_TURN_START_EFFECT",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "处理回合开始效果",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_BUY_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "购买商店道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_REFRESH",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "刷新商店",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_SELL_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "出售道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SUBMIT_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "提交任务结算",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SUBMIT_QUEST_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "提交任务道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "UNEQUIP_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "收回装备",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "USE_CHARACTER_SKILL",
        "available": true,
        "reason": null,
        "actionTypeText": "使用角色技能",
        "reasonText": null
      },
      {
        "actionType": "USE_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "使用道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "USE_RAILWAY",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "使用铁路",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "WORK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "打工",
        "reasonText": "先完成待掷骰判定"
      }
    ],
    "oldStateVersion": 5,
    "partnerOffer": null,
    "partnerRecruit": null,
    "pendingCheck": {
      "attemptNo": 1,
      "attributeType": "SOCIAL",
      "attributeValue": 2,
      "authorizationRound": 0,
      "businessSourceId": 1,
      "businessType": "QUEST",
      "canConfirm": true,
      "canDraw": false,
      "canReroll": false,
      "cancellationReason": null,
      "checkId": 1,
      "currentRoll": {
        "authorizationRound": 0,
        "rawDice": 1,
        "effectiveDice": 1,
        "fixedEffectSource": null,
        "fixedEffectId": null,
        "generatedAt": "2026-11-27T19:45:37.477706300",
        "origin": "PLAYER"
      },
      "diceProtocol": "SERVER_DICE_V1",
      "diceState": "ROLLED",
      "difficulty": 7,
      "drawUnavailableReason": "ALREADY_GENERATED",
      "expiresAt": "2026-11-27T19:47:37",
      "fallbackUsed": false,
      "gameId": 1,
      "modifier": 0,
      "nextRerollSocialCost": 0,
      "personalTurnNo": 2,
      "playerId": 1,
      "preparation": {
        "questCode": "OFFICIAL_QUEST_013",
        "businessType": "QUEST",
        "sourceId": 1,
        "cellId": 90000107,
        "socialCost": 2,
        "operationId": "1a4a8ac8-220e-4767-a318-1b81b7f27c21",
        "diceProtocol": "SERVER_DICE_V1",
        "serverDice": {
          "rolls": [
            {
              "authorizationRound": 0,
              "rawDice": 1,
              "effectiveDice": 1,
              "fixedEffectSource": null,
              "fixedEffectId": null,
              "generatedAt": "2026-11-27T19:45:37.477706300",
              "origin": "PLAYER"
            }
          ],
          "phase": "ROLLED",
          "current": {
            "authorizationRound": 0,
            "rawDice": 1,
            "effectiveDice": 1,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:37.477706300",
            "origin": "PLAYER"
          }
        }
      },
      "questId": 113,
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
      "socialCost": 2,
      "stateVersion": 6,
      "status": "WAITING_ROLL"
    },
    "playerFacingLogs": [
      "服务端已出点，请确认，尚未结算"
    ],
    "playerFacingMessage": "服务端已出点，请确认，尚未结算。",
    "playerViewState": {
      "gameId": 1,
      "mapConfigId": 900001,
      "gameStatus": "RUNNING",
      "currentRound": 2,
      "currentTurnUserId": 1,
      "currentTurnSeq": 3,
      "stateVersion": 6,
      "winnerUserId": null,
      "players": [
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_HONG_FANG_SET_DICE_6",
          "characterSkillName": "神之一手",
          "characterSkillText": "将骰子点数变为6（一局一次）",
          "coins": 0,
          "currentCellCode": "V27",
          "currentCellId": 90000107,
          "currentCellName": "方糖屋",
          "currentCellNameText": "方糖屋",
          "currentSocialPoints": 0,
          "currentSpeedPoints": 2,
          "effectiveAttributes": {
            "strength": 3,
            "speed": 2,
            "social": 2,
            "charm": 3,
            "magic": 2,
            "mind": 2
          },
          "equivalentPrestige": 0,
          "initialCharacterCode": "INITIAL_HONG_FANG",
          "initialCharacterId": 105,
          "initialCharacterName": "红方",
          "initialCharacterTitle": "赌徒",
          "isConnected": 1,
          "nickname": "服务端骰甲",
          "playerId": 1,
          "prestige": 0,
          "turnOrder": 1,
          "userId": 1
        },
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_YE_LING_EXTRA_TURN_PENDING",
          "characterSkillName": "通宵",
          "characterSkillText": "获得一个额外回合（一局一次）",
          "coins": 0,
          "currentCellCode": "V21",
          "currentCellId": 90000101,
          "currentCellName": "市政厅",
          "currentCellNameText": "市政厅",
          "currentSocialPoints": 2,
          "currentSpeedPoints": 3,
          "effectiveAttributes": {
            "strength": 2,
            "speed": 3,
            "social": 2,
            "charm": 2,
            "magic": 3,
            "mind": 2
          },
          "equivalentPrestige": 0,
          "initialCharacterCode": "INITIAL_YE_LING",
          "initialCharacterId": 109,
          "initialCharacterName": "夜灵",
          "initialCharacterTitle": "夜骐",
          "isConnected": 1,
          "nickname": "服务端骰乙",
          "playerId": 2,
          "prestige": 0,
          "turnOrder": 2,
          "userId": 2
        }
      ],
      "engineState": {
        "engineVersion": "EVENT_V2",
        "batchId": "CORE_9_PUBLIC_SHOP",
        "connectionPolicy": {
          "heartbeatSeconds": 5,
          "reconnectWaitSeconds": 10,
          "initialGraceSeconds": 45,
          "timeoutSeconds": 15
        },
        "movementRulesVersion": 2,
        "questSubmissionVersion": 1,
        "partnerRecruitmentVersion": 1,
        "serverDiceVersion": 1,
        "phase": "MIDDLE",
        "phaseCursor": 0,
        "personalTurnNo": 2,
        "isExtraTurn": false,
        "pausedReason": null,
        "currentPlayerId": 1,
        "personalTurns": [
          {
            "personalTurnNo": 2,
            "playerId": 1
          },
          {
            "personalTurnNo": 1,
            "playerId": 2
          }
        ],
        "publicShop": {
          "cellId": null,
          "cellName": "公共商店",
          "refreshSocialCost": 2,
          "shelfSize": 3,
          "items": [
            {
              "shelfSlotId": 1,
              "itemId": 1017,
              "itemName": "药剂",
              "itemType": "CONSUMABLE",
              "itemCategory": "法器",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "使用后你的团队所有面板数值+1持续两回合",
              "itemTag": null,
              "itemTypeText": "消耗品"
            },
            {
              "shelfSlotId": 2,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            },
            {
              "shelfSlotId": 3,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            }
          ],
          "reservedItems": [],
          "cellNameText": "公共商店",
          "inventoryGameId": 1,
          "inventoryScope": "GAME",
          "stateVersion": 6
        },
        "shops": [
          {
            "cellId": null,
            "cellName": "公共商店",
            "refreshSocialCost": 2,
            "shelfSize": 3,
            "items": [
              {
                "shelfSlotId": 1,
                "itemId": 1017,
                "itemName": "药剂",
                "itemType": "CONSUMABLE",
                "itemCategory": "法器",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "使用后你的团队所有面板数值+1持续两回合",
                "itemTag": null,
                "itemTypeText": "消耗品"
              },
              {
                "shelfSlotId": 2,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              },
              {
                "shelfSlotId": 3,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              }
            ],
            "reservedItems": [],
            "cellNameText": "公共商店",
            "inventoryGameId": 1,
            "inventoryScope": "GAME",
            "stateVersion": 6
          }
        ],
        "shopAccessPoints": [
          {
            "cellId": 90000102,
            "cellNameText": "水晶集市",
            "cellName": "水晶集市"
          },
          {
            "cellId": 90000114,
            "cellNameText": "小马谷商店",
            "cellName": "小马谷商店"
          }
        ],
        "pendingReward": null,
        "availableActions": [
          {
            "actionType": "ABANDON_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "放弃任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "ACCEPT_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "接取任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DISCARD_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "弃置道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DISMISS_PARTNER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "遣散伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DRAW_PARTNER_OFFER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "翻开伙伴候选",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "END_TURN",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "结束回合",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "EQUIP_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "装备道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "MOVE_ONE_STEP",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "移动",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "PAY_QUEST_RESOURCE",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "支付任务资源",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "PLAY_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "打出道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "QUEST_FULL_SOCIAL_CHECK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "满社交任务判定",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "QUEST_SOCIAL_CHECK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "任务判定",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RECRUIT_PARTNER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "招募伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RECRUIT_PARTNER_FROM_OFFER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "从候选中招募伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "REFRESH_QUEST_OFFERS",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "刷新公共任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RESOLVE_TURN_START_EFFECT",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "处理回合开始效果",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_BUY_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "购买商店道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_REFRESH",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "刷新商店",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_SELL_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "出售道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SUBMIT_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "提交任务结算",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SUBMIT_QUEST_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "提交任务道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "UNEQUIP_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "收回装备",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "USE_CHARACTER_SKILL",
            "available": true,
            "reason": null,
            "actionTypeText": "使用角色技能",
            "reasonText": null
          },
          {
            "actionType": "USE_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "使用道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "USE_RAILWAY",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "使用铁路",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "WORK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "打工",
            "reasonText": "先完成待掷骰判定"
          }
        ],
        "pendingCheck": {
          "attemptNo": 1,
          "attributeType": "SOCIAL",
          "attributeValue": 2,
          "authorizationRound": 0,
          "businessSourceId": 1,
          "businessType": "QUEST",
          "canConfirm": true,
          "canDraw": false,
          "canReroll": false,
          "cancellationReason": null,
          "checkId": 1,
          "currentRoll": {
            "authorizationRound": 0,
            "rawDice": 1,
            "effectiveDice": 1,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:37.477706300",
            "origin": "PLAYER"
          },
          "diceProtocol": "SERVER_DICE_V1",
          "diceState": "ROLLED",
          "difficulty": 7,
          "drawUnavailableReason": "ALREADY_GENERATED",
          "expiresAt": "2026-11-27T19:47:37",
          "fallbackUsed": false,
          "gameId": 1,
          "modifier": 0,
          "nextRerollSocialCost": 0,
          "personalTurnNo": 2,
          "playerId": 1,
          "preparation": {
            "questCode": "OFFICIAL_QUEST_013",
            "businessType": "QUEST",
            "sourceId": 1,
            "cellId": 90000107,
            "socialCost": 2,
            "operationId": "1a4a8ac8-220e-4767-a318-1b81b7f27c21",
            "diceProtocol": "SERVER_DICE_V1",
            "serverDice": {
              "rolls": [
                {
                  "authorizationRound": 0,
                  "rawDice": 1,
                  "effectiveDice": 1,
                  "fixedEffectSource": null,
                  "fixedEffectId": null,
                  "generatedAt": "2026-11-27T19:45:37.477706300",
                  "origin": "PLAYER"
                }
              ],
              "phase": "ROLLED",
              "current": {
                "authorizationRound": 0,
                "rawDice": 1,
                "effectiveDice": 1,
                "fixedEffectSource": null,
                "fixedEffectId": null,
                "generatedAt": "2026-11-27T19:45:37.477706300",
                "origin": "PLAYER"
              }
            }
          },
          "questId": 113,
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
          "socialCost": 2,
          "stateVersion": 6,
          "status": "WAITING_ROLL"
        },
        "finalResult": null
      },
      "gameStatusText": "游戏中"
    },
    "questCheck": null,
    "questUpdates": [
      {
        "conditions": [
          {
            "conditionKey": "CURRENT_LOCATION",
            "text": "当前位于任务指定地点",
            "satisfied": true
          }
        ],
        "continuousTask": null,
        "objectiveNotes": [],
        "objectives": [
          {
            "objectiveKey": "OFFICIAL_QUEST_013:MAIN",
            "text": "到方糖屋成功进行一次≥7的社交判定，判定一次消耗2社交点",
            "completed": false,
            "currentValue": 0,
            "requiredValue": 1,
            "unit": "次",
            "successful": null,
            "stateAvailable": true
          }
        ],
        "objectivesStatus": "SUPPORTED",
        "playerQuestId": 1,
        "progress": 0,
        "questId": 113,
        "questName": "软糖派对",
        "rewardCoins": 0,
        "rewardItemCount": 0,
        "rewardItemNames": [],
        "rewardPrestige": 0,
        "stateSnapshot": false,
        "status": "IN_PROGRESS",
        "statusText": "IN_PROGRESS",
        "submission": {
          "protocolVersion": 1,
          "targetsLocked": false,
          "achievedPersonalTurn": null,
          "earliestSubmitPersonalTurn": null,
          "canSubmit": false,
          "unavailableReason": "TARGETS_NOT_ACHIEVED",
          "rewardPreview": null,
          "rewardPaid": null
        },
        "targetCount": 1
      }
    ],
    "resultType": "CHECK_ROLL_PENDING",
    "resultTypeText": "CHECK_ROLL_PENDING",
    "shopBuy": null,
    "shopRefresh": null,
    "work": null
  },
  "errorCode": null,
  "msg": "success"
}
```

## WORK首次正式准备

首次动画点读取data.pendingCheck.currentRoll.effectiveDice。

原始证据路径：`$.samples["firstActions.WORK"].response`。

请求：`POST /api/v1/games/1/actions`。

实际请求体：

```json
{
  "payload": {
    "attributeType": "MAGIC",
    "diceProtocol": "SERVER_DICE_V1"
  },
  "actionType": "WORK",
  "requestId": "ef1b6b76-6445-4858-8475-4f7e43814e39",
  "playerId": 1,
  "stateVersion": 30
}
```

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "actionType": "WORK",
    "actionTypeText": "打工",
    "animations": [],
    "bossProgress": null,
    "deckDraws": [],
    "gameId": 1,
    "investigation": null,
    "itemSell": null,
    "itemUse": null,
    "logs": [
      "服务端已出点，请确认，尚未结算。"
    ],
    "movement": null,
    "newStateVersion": 31,
    "nextAvailableActions": [
      {
        "actionType": "ABANDON_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "放弃任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "ACCEPT_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "接取任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DISCARD_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "弃置道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DISMISS_PARTNER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "遣散伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DRAW_PARTNER_OFFER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "翻开伙伴候选",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "END_TURN",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "结束回合",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "EQUIP_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "装备道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "MOVE_ONE_STEP",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "移动",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "PAY_QUEST_RESOURCE",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "支付任务资源",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "PLAY_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "打出道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "QUEST_FULL_SOCIAL_CHECK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "满社交任务判定",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "QUEST_SOCIAL_CHECK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "任务判定",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RECRUIT_PARTNER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "招募伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RECRUIT_PARTNER_FROM_OFFER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "从候选中招募伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "REFRESH_QUEST_OFFERS",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "刷新公共任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RESOLVE_TURN_START_EFFECT",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "处理回合开始效果",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_BUY_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "购买商店道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_REFRESH",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "刷新商店",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_SELL_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "出售道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SUBMIT_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "提交任务结算",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SUBMIT_QUEST_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "提交任务道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "UNEQUIP_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "收回装备",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "USE_CHARACTER_SKILL",
        "available": true,
        "reason": null,
        "actionTypeText": "使用角色技能",
        "reasonText": null
      },
      {
        "actionType": "USE_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "使用道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "USE_RAILWAY",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "使用铁路",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "WORK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "打工",
        "reasonText": "先完成待掷骰判定"
      }
    ],
    "oldStateVersion": 30,
    "partnerOffer": null,
    "partnerRecruit": null,
    "pendingCheck": {
      "attemptNo": 1,
      "attributeType": "MAGIC",
      "attributeValue": 2,
      "authorizationRound": 0,
      "businessSourceId": 90000101,
      "businessType": "WORK",
      "canConfirm": true,
      "canDraw": false,
      "canReroll": false,
      "cancellationReason": null,
      "checkId": 6,
      "currentRoll": {
        "authorizationRound": 0,
        "rawDice": 1,
        "effectiveDice": 1,
        "fixedEffectSource": null,
        "fixedEffectId": null,
        "generatedAt": "2026-11-27T19:45:39.359084600",
        "origin": "PLAYER"
      },
      "diceProtocol": "SERVER_DICE_V1",
      "diceState": "ROLLED",
      "difficulty": 8,
      "drawUnavailableReason": "ALREADY_GENERATED",
      "expiresAt": "2026-11-27T19:47:39",
      "fallbackUsed": false,
      "gameId": 1,
      "modifier": 0,
      "nextRerollSocialCost": 0,
      "personalTurnNo": 6,
      "playerId": 1,
      "preparation": {
        "rule": {
          "id": 90000101,
          "cell_id": 90000104,
          "required_cell_tag": null,
          "attribute_type": "ANY",
          "difficulty": 8,
          "social_cost": 2,
          "reward_coins": 2,
          "created_at": "2026-11-27T19:44:56.143299",
          "updated_at": "2026-11-27T19:44:56.143299"
        },
        "businessType": "WORK",
        "sourceId": 90000101,
        "cellId": 90000104,
        "socialCost": 2,
        "operationId": "ef1b6b76-6445-4858-8475-4f7e43814e39",
        "diceProtocol": "SERVER_DICE_V1",
        "serverDice": {
          "rolls": [
            {
              "authorizationRound": 0,
              "rawDice": 1,
              "effectiveDice": 1,
              "fixedEffectSource": null,
              "fixedEffectId": null,
              "generatedAt": "2026-11-27T19:45:39.359084600",
              "origin": "PLAYER"
            }
          ],
          "phase": "ROLLED",
          "current": {
            "authorizationRound": 0,
            "rawDice": 1,
            "effectiveDice": 1,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:39.359084600",
            "origin": "PLAYER"
          }
        }
      },
      "questId": null,
      "questResolution": null,
      "remainingSocial": 0,
      "rerollChain": {
        "personalTurnNo": 6,
        "claimed": false,
        "checkId": null,
        "status": "UNCLAIMED",
        "freeUsed": false,
        "paidUsed": false
      },
      "rerollUnavailableReason": "NO_ACTIVE_SWEETIE_BELLE",
      "rollType": "INITIAL",
      "settlementOperationId": null,
      "socialCost": 2,
      "stateVersion": 31,
      "status": "WAITING_ROLL"
    },
    "playerFacingLogs": [
      "服务端已出点，请确认，尚未结算"
    ],
    "playerFacingMessage": "服务端已出点，请确认，尚未结算。",
    "playerViewState": {
      "gameId": 1,
      "mapConfigId": 900001,
      "gameStatus": "RUNNING",
      "currentRound": 6,
      "currentTurnUserId": 1,
      "currentTurnSeq": 11,
      "stateVersion": 31,
      "winnerUserId": null,
      "players": [
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_HONG_FANG_SET_DICE_6",
          "characterSkillName": "神之一手",
          "characterSkillText": "将骰子点数变为6（一局一次）",
          "coins": 0,
          "currentCellCode": "V24",
          "currentCellId": 90000104,
          "currentCellName": "天气工厂",
          "currentCellNameText": "天气工厂",
          "currentSocialPoints": 0,
          "currentSpeedPoints": 2,
          "effectiveAttributes": {
            "strength": 3,
            "speed": 2,
            "social": 2,
            "charm": 3,
            "magic": 2,
            "mind": 2
          },
          "equivalentPrestige": 5,
          "initialCharacterCode": "INITIAL_HONG_FANG",
          "initialCharacterId": 105,
          "initialCharacterName": "红方",
          "initialCharacterTitle": "赌徒",
          "isConnected": 1,
          "nickname": "服务端骰甲",
          "playerId": 1,
          "prestige": 5,
          "turnOrder": 1,
          "userId": 1
        },
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_YE_LING_EXTRA_TURN_PENDING",
          "characterSkillName": "通宵",
          "characterSkillText": "获得一个额外回合（一局一次）",
          "coins": 0,
          "currentCellCode": "V21",
          "currentCellId": 90000101,
          "currentCellName": "市政厅",
          "currentCellNameText": "市政厅",
          "currentSocialPoints": 2,
          "currentSpeedPoints": 3,
          "effectiveAttributes": {
            "strength": 2,
            "speed": 3,
            "social": 2,
            "charm": 2,
            "magic": 3,
            "mind": 2
          },
          "equivalentPrestige": 0,
          "initialCharacterCode": "INITIAL_YE_LING",
          "initialCharacterId": 109,
          "initialCharacterName": "夜灵",
          "initialCharacterTitle": "夜骐",
          "isConnected": 1,
          "nickname": "服务端骰乙",
          "playerId": 2,
          "prestige": 0,
          "turnOrder": 2,
          "userId": 2
        }
      ],
      "engineState": {
        "engineVersion": "EVENT_V2",
        "batchId": "CORE_9_PUBLIC_SHOP",
        "connectionPolicy": {
          "heartbeatSeconds": 5,
          "reconnectWaitSeconds": 10,
          "initialGraceSeconds": 45,
          "timeoutSeconds": 15
        },
        "movementRulesVersion": 2,
        "questSubmissionVersion": 1,
        "partnerRecruitmentVersion": 1,
        "serverDiceVersion": 1,
        "phase": "MIDDLE",
        "phaseCursor": 0,
        "personalTurnNo": 6,
        "isExtraTurn": false,
        "pausedReason": null,
        "currentPlayerId": 1,
        "personalTurns": [
          {
            "personalTurnNo": 6,
            "playerId": 1
          },
          {
            "personalTurnNo": 5,
            "playerId": 2
          }
        ],
        "publicShop": {
          "cellId": null,
          "cellName": "公共商店",
          "refreshSocialCost": 2,
          "shelfSize": 3,
          "items": [
            {
              "shelfSlotId": 1,
              "itemId": 1017,
              "itemName": "药剂",
              "itemType": "CONSUMABLE",
              "itemCategory": "法器",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "使用后你的团队所有面板数值+1持续两回合",
              "itemTag": null,
              "itemTypeText": "消耗品"
            },
            {
              "shelfSlotId": 2,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            },
            {
              "shelfSlotId": 3,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            }
          ],
          "reservedItems": [],
          "cellNameText": "公共商店",
          "inventoryGameId": 1,
          "inventoryScope": "GAME",
          "stateVersion": 31
        },
        "shops": [
          {
            "cellId": null,
            "cellName": "公共商店",
            "refreshSocialCost": 2,
            "shelfSize": 3,
            "items": [
              {
                "shelfSlotId": 1,
                "itemId": 1017,
                "itemName": "药剂",
                "itemType": "CONSUMABLE",
                "itemCategory": "法器",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "使用后你的团队所有面板数值+1持续两回合",
                "itemTag": null,
                "itemTypeText": "消耗品"
              },
              {
                "shelfSlotId": 2,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              },
              {
                "shelfSlotId": 3,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              }
            ],
            "reservedItems": [],
            "cellNameText": "公共商店",
            "inventoryGameId": 1,
            "inventoryScope": "GAME",
            "stateVersion": 31
          }
        ],
        "shopAccessPoints": [
          {
            "cellId": 90000102,
            "cellNameText": "水晶集市",
            "cellName": "水晶集市"
          },
          {
            "cellId": 90000114,
            "cellNameText": "小马谷商店",
            "cellName": "小马谷商店"
          }
        ],
        "pendingReward": null,
        "availableActions": [
          {
            "actionType": "ABANDON_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "放弃任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "ACCEPT_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "接取任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DISCARD_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "弃置道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DISMISS_PARTNER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "遣散伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DRAW_PARTNER_OFFER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "翻开伙伴候选",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "END_TURN",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "结束回合",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "EQUIP_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "装备道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "MOVE_ONE_STEP",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "移动",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "PAY_QUEST_RESOURCE",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "支付任务资源",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "PLAY_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "打出道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "QUEST_FULL_SOCIAL_CHECK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "满社交任务判定",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "QUEST_SOCIAL_CHECK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "任务判定",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RECRUIT_PARTNER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "招募伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RECRUIT_PARTNER_FROM_OFFER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "从候选中招募伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "REFRESH_QUEST_OFFERS",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "刷新公共任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RESOLVE_TURN_START_EFFECT",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "处理回合开始效果",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_BUY_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "购买商店道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_REFRESH",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "刷新商店",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_SELL_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "出售道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SUBMIT_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "提交任务结算",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SUBMIT_QUEST_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "提交任务道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "UNEQUIP_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "收回装备",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "USE_CHARACTER_SKILL",
            "available": true,
            "reason": null,
            "actionTypeText": "使用角色技能",
            "reasonText": null
          },
          {
            "actionType": "USE_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "使用道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "USE_RAILWAY",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "使用铁路",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "WORK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "打工",
            "reasonText": "先完成待掷骰判定"
          }
        ],
        "pendingCheck": {
          "attemptNo": 1,
          "attributeType": "MAGIC",
          "attributeValue": 2,
          "authorizationRound": 0,
          "businessSourceId": 90000101,
          "businessType": "WORK",
          "canConfirm": true,
          "canDraw": false,
          "canReroll": false,
          "cancellationReason": null,
          "checkId": 6,
          "currentRoll": {
            "authorizationRound": 0,
            "rawDice": 1,
            "effectiveDice": 1,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:39.359084600",
            "origin": "PLAYER"
          },
          "diceProtocol": "SERVER_DICE_V1",
          "diceState": "ROLLED",
          "difficulty": 8,
          "drawUnavailableReason": "ALREADY_GENERATED",
          "expiresAt": "2026-11-27T19:47:39",
          "fallbackUsed": false,
          "gameId": 1,
          "modifier": 0,
          "nextRerollSocialCost": 0,
          "personalTurnNo": 6,
          "playerId": 1,
          "preparation": {
            "rule": {
              "id": 90000101,
              "cell_id": 90000104,
              "required_cell_tag": null,
              "attribute_type": "ANY",
              "difficulty": 8,
              "social_cost": 2,
              "reward_coins": 2,
              "created_at": "2026-11-27T19:44:56.143299",
              "updated_at": "2026-11-27T19:44:56.143299"
            },
            "businessType": "WORK",
            "sourceId": 90000101,
            "cellId": 90000104,
            "socialCost": 2,
            "operationId": "ef1b6b76-6445-4858-8475-4f7e43814e39",
            "diceProtocol": "SERVER_DICE_V1",
            "serverDice": {
              "rolls": [
                {
                  "authorizationRound": 0,
                  "rawDice": 1,
                  "effectiveDice": 1,
                  "fixedEffectSource": null,
                  "fixedEffectId": null,
                  "generatedAt": "2026-11-27T19:45:39.359084600",
                  "origin": "PLAYER"
                }
              ],
              "phase": "ROLLED",
              "current": {
                "authorizationRound": 0,
                "rawDice": 1,
                "effectiveDice": 1,
                "fixedEffectSource": null,
                "fixedEffectId": null,
                "generatedAt": "2026-11-27T19:45:39.359084600",
                "origin": "PLAYER"
              }
            }
          },
          "questId": null,
          "questResolution": null,
          "remainingSocial": 0,
          "rerollChain": {
            "personalTurnNo": 6,
            "claimed": false,
            "checkId": null,
            "status": "UNCLAIMED",
            "freeUsed": false,
            "paidUsed": false
          },
          "rerollUnavailableReason": "NO_ACTIVE_SWEETIE_BELLE",
          "rollType": "INITIAL",
          "settlementOperationId": null,
          "socialCost": 2,
          "stateVersion": 31,
          "status": "WAITING_ROLL"
        },
        "finalResult": null
      },
      "gameStatusText": "游戏中"
    },
    "questCheck": null,
    "questUpdates": [],
    "resultType": "CHECK_ROLL_PENDING",
    "resultTypeText": "CHECK_ROLL_PENDING",
    "shopBuy": null,
    "shopRefresh": null,
    "work": null
  },
  "errorCode": null,
  "msg": "success"
}
```

## PARTNER_RECRUIT首次正式准备

尚未翻伙伴或入队。

原始证据路径：`$.samples["firstActions.PARTNER_RECRUIT"].response`。

请求：`POST /api/v1/games/1/actions`。

实际请求体：

```json
{
  "payload": {
    "diceProtocol": "SERVER_DICE_V1"
  },
  "actionType": "DRAW_PARTNER_OFFER",
  "requestId": "ac23eae8-4cf2-4323-a22c-e38b99b019c9",
  "playerId": 1,
  "stateVersion": 36
}
```

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "actionType": "DRAW_PARTNER_OFFER",
    "actionTypeText": "翻开伙伴候选",
    "animations": [],
    "bossProgress": null,
    "deckDraws": [],
    "gameId": 1,
    "investigation": null,
    "itemSell": null,
    "itemUse": null,
    "logs": [
      "服务端已出点，请确认，尚未结算。"
    ],
    "movement": null,
    "newStateVersion": 37,
    "nextAvailableActions": [
      {
        "actionType": "ABANDON_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "放弃任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "ACCEPT_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "接取任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DISCARD_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "弃置道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DISMISS_PARTNER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "遣散伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DRAW_PARTNER_OFFER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "翻开伙伴候选",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "END_TURN",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "结束回合",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "EQUIP_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "装备道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "MOVE_ONE_STEP",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "移动",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "PAY_QUEST_RESOURCE",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "支付任务资源",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "PLAY_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "打出道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "QUEST_FULL_SOCIAL_CHECK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "满社交任务判定",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "QUEST_SOCIAL_CHECK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "任务判定",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RECRUIT_PARTNER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "招募伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RECRUIT_PARTNER_FROM_OFFER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "从候选中招募伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "REFRESH_QUEST_OFFERS",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "刷新公共任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RESOLVE_TURN_START_EFFECT",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "处理回合开始效果",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_BUY_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "购买商店道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_REFRESH",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "刷新商店",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_SELL_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "出售道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SUBMIT_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "提交任务结算",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SUBMIT_QUEST_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "提交任务道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "UNEQUIP_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "收回装备",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "USE_CHARACTER_SKILL",
        "available": false,
        "reason": "没有尚未使用的主动角色技能",
        "actionTypeText": "使用角色技能",
        "reasonText": "没有尚未使用的主动角色技能"
      },
      {
        "actionType": "USE_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "使用道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "USE_RAILWAY",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "使用铁路",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "WORK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "打工",
        "reasonText": "先完成待掷骰判定"
      }
    ],
    "oldStateVersion": 36,
    "partnerOffer": null,
    "partnerRecruit": null,
    "pendingCheck": {
      "attemptNo": 1,
      "attributeType": "SOCIAL",
      "attributeValue": 2,
      "authorizationRound": 0,
      "businessSourceId": 90000103,
      "businessType": "PARTNER_RECRUIT",
      "canConfirm": true,
      "canDraw": false,
      "canReroll": false,
      "cancellationReason": null,
      "checkId": 7,
      "currentRoll": {
        "authorizationRound": 0,
        "rawDice": 2,
        "effectiveDice": 6,
        "fixedEffectSource": "PREPARED_OVERRIDE",
        "fixedEffectId": null,
        "generatedAt": "2026-11-27T19:45:42.223437800",
        "origin": "PLAYER"
      },
      "diceProtocol": "SERVER_DICE_V1",
      "diceState": "ROLLED",
      "difficulty": 0,
      "drawUnavailableReason": "ALREADY_GENERATED",
      "expiresAt": "2026-11-27T19:47:42",
      "fallbackUsed": false,
      "fixedDice": 6,
      "gameId": 1,
      "modifier": 0,
      "nextRerollSocialCost": 0,
      "personalTurnNo": 7,
      "playerId": 1,
      "preparation": {
        "bands": [
          4,
          6,
          8
        ],
        "counts": [
          1,
          2,
          3,
          4
        ],
        "businessType": "PARTNER_RECRUIT",
        "sourceId": 90000103,
        "cellId": 90000103,
        "socialCost": 2,
        "operationId": "ac23eae8-4cf2-4323-a22c-e38b99b019c9",
        "diceProtocol": "SERVER_DICE_V1",
        "serverDice": {
          "rolls": [
            {
              "authorizationRound": 0,
              "rawDice": 2,
              "effectiveDice": 6,
              "fixedEffectSource": "PREPARED_OVERRIDE",
              "fixedEffectId": null,
              "generatedAt": "2026-11-27T19:45:42.223437800",
              "origin": "PLAYER"
            }
          ],
          "phase": "ROLLED",
          "current": {
            "authorizationRound": 0,
            "rawDice": 2,
            "effectiveDice": 6,
            "fixedEffectSource": "PREPARED_OVERRIDE",
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:42.223437800",
            "origin": "PLAYER"
          }
        }
      },
      "questId": null,
      "questResolution": null,
      "remainingSocial": 0,
      "rerollChain": {
        "personalTurnNo": 7,
        "claimed": false,
        "checkId": null,
        "status": "UNCLAIMED",
        "freeUsed": false,
        "paidUsed": false
      },
      "rerollUnavailableReason": "NO_ACTIVE_SWEETIE_BELLE",
      "rollType": "INITIAL",
      "settlementOperationId": null,
      "socialCost": 2,
      "stateVersion": 37,
      "status": "WAITING_ROLL"
    },
    "playerFacingLogs": [
      "服务端已出点，请确认，尚未结算"
    ],
    "playerFacingMessage": "服务端已出点，请确认，尚未结算。",
    "playerViewState": {
      "gameId": 1,
      "mapConfigId": 900001,
      "gameStatus": "RUNNING",
      "currentRound": 7,
      "currentTurnUserId": 1,
      "currentTurnSeq": 13,
      "stateVersion": 37,
      "winnerUserId": null,
      "players": [
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_HONG_FANG_SET_DICE_6",
          "characterSkillName": "神之一手",
          "characterSkillText": "将骰子点数变为6（一局一次）",
          "coins": 0,
          "currentCellCode": "V23",
          "currentCellId": 90000103,
          "currentCellName": "伙伴招募处",
          "currentCellNameText": "伙伴招募处",
          "currentSocialPoints": 0,
          "currentSpeedPoints": 2,
          "effectiveAttributes": {
            "strength": 3,
            "speed": 2,
            "social": 2,
            "charm": 3,
            "magic": 2,
            "mind": 2
          },
          "equivalentPrestige": 5,
          "initialCharacterCode": "INITIAL_HONG_FANG",
          "initialCharacterId": 105,
          "initialCharacterName": "红方",
          "initialCharacterTitle": "赌徒",
          "isConnected": 1,
          "nickname": "服务端骰甲",
          "playerId": 1,
          "prestige": 5,
          "turnOrder": 1,
          "userId": 1
        },
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_YE_LING_EXTRA_TURN_PENDING",
          "characterSkillName": "通宵",
          "characterSkillText": "获得一个额外回合（一局一次）",
          "coins": 0,
          "currentCellCode": "V21",
          "currentCellId": 90000101,
          "currentCellName": "市政厅",
          "currentCellNameText": "市政厅",
          "currentSocialPoints": 2,
          "currentSpeedPoints": 3,
          "effectiveAttributes": {
            "strength": 2,
            "speed": 3,
            "social": 2,
            "charm": 2,
            "magic": 3,
            "mind": 2
          },
          "equivalentPrestige": 0,
          "initialCharacterCode": "INITIAL_YE_LING",
          "initialCharacterId": 109,
          "initialCharacterName": "夜灵",
          "initialCharacterTitle": "夜骐",
          "isConnected": 1,
          "nickname": "服务端骰乙",
          "playerId": 2,
          "prestige": 0,
          "turnOrder": 2,
          "userId": 2
        }
      ],
      "engineState": {
        "engineVersion": "EVENT_V2",
        "batchId": "CORE_9_PUBLIC_SHOP",
        "connectionPolicy": {
          "heartbeatSeconds": 5,
          "reconnectWaitSeconds": 10,
          "initialGraceSeconds": 45,
          "timeoutSeconds": 15
        },
        "movementRulesVersion": 2,
        "questSubmissionVersion": 1,
        "partnerRecruitmentVersion": 1,
        "serverDiceVersion": 1,
        "phase": "MIDDLE",
        "phaseCursor": 0,
        "personalTurnNo": 7,
        "isExtraTurn": false,
        "pausedReason": null,
        "currentPlayerId": 1,
        "personalTurns": [
          {
            "personalTurnNo": 7,
            "playerId": 1
          },
          {
            "personalTurnNo": 6,
            "playerId": 2
          }
        ],
        "publicShop": {
          "cellId": null,
          "cellName": "公共商店",
          "refreshSocialCost": 2,
          "shelfSize": 3,
          "items": [
            {
              "shelfSlotId": 1,
              "itemId": 1017,
              "itemName": "药剂",
              "itemType": "CONSUMABLE",
              "itemCategory": "法器",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "使用后你的团队所有面板数值+1持续两回合",
              "itemTag": null,
              "itemTypeText": "消耗品"
            },
            {
              "shelfSlotId": 2,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            },
            {
              "shelfSlotId": 3,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            }
          ],
          "reservedItems": [],
          "cellNameText": "公共商店",
          "inventoryGameId": 1,
          "inventoryScope": "GAME",
          "stateVersion": 37
        },
        "shops": [
          {
            "cellId": null,
            "cellName": "公共商店",
            "refreshSocialCost": 2,
            "shelfSize": 3,
            "items": [
              {
                "shelfSlotId": 1,
                "itemId": 1017,
                "itemName": "药剂",
                "itemType": "CONSUMABLE",
                "itemCategory": "法器",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "使用后你的团队所有面板数值+1持续两回合",
                "itemTag": null,
                "itemTypeText": "消耗品"
              },
              {
                "shelfSlotId": 2,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              },
              {
                "shelfSlotId": 3,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              }
            ],
            "reservedItems": [],
            "cellNameText": "公共商店",
            "inventoryGameId": 1,
            "inventoryScope": "GAME",
            "stateVersion": 37
          }
        ],
        "shopAccessPoints": [
          {
            "cellId": 90000102,
            "cellNameText": "水晶集市",
            "cellName": "水晶集市"
          },
          {
            "cellId": 90000114,
            "cellNameText": "小马谷商店",
            "cellName": "小马谷商店"
          }
        ],
        "pendingReward": null,
        "availableActions": [
          {
            "actionType": "ABANDON_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "放弃任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "ACCEPT_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "接取任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DISCARD_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "弃置道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DISMISS_PARTNER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "遣散伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DRAW_PARTNER_OFFER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "翻开伙伴候选",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "END_TURN",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "结束回合",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "EQUIP_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "装备道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "MOVE_ONE_STEP",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "移动",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "PAY_QUEST_RESOURCE",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "支付任务资源",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "PLAY_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "打出道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "QUEST_FULL_SOCIAL_CHECK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "满社交任务判定",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "QUEST_SOCIAL_CHECK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "任务判定",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RECRUIT_PARTNER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "招募伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RECRUIT_PARTNER_FROM_OFFER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "从候选中招募伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "REFRESH_QUEST_OFFERS",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "刷新公共任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RESOLVE_TURN_START_EFFECT",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "处理回合开始效果",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_BUY_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "购买商店道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_REFRESH",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "刷新商店",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_SELL_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "出售道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SUBMIT_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "提交任务结算",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SUBMIT_QUEST_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "提交任务道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "UNEQUIP_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "收回装备",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "USE_CHARACTER_SKILL",
            "available": false,
            "reason": "没有尚未使用的主动角色技能",
            "actionTypeText": "使用角色技能",
            "reasonText": "没有尚未使用的主动角色技能"
          },
          {
            "actionType": "USE_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "使用道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "USE_RAILWAY",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "使用铁路",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "WORK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "打工",
            "reasonText": "先完成待掷骰判定"
          }
        ],
        "pendingCheck": {
          "attemptNo": 1,
          "attributeType": "SOCIAL",
          "attributeValue": 2,
          "authorizationRound": 0,
          "businessSourceId": 90000103,
          "businessType": "PARTNER_RECRUIT",
          "canConfirm": true,
          "canDraw": false,
          "canReroll": false,
          "cancellationReason": null,
          "checkId": 7,
          "currentRoll": {
            "authorizationRound": 0,
            "rawDice": 2,
            "effectiveDice": 6,
            "fixedEffectSource": "PREPARED_OVERRIDE",
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:42.223437800",
            "origin": "PLAYER"
          },
          "diceProtocol": "SERVER_DICE_V1",
          "diceState": "ROLLED",
          "difficulty": 0,
          "drawUnavailableReason": "ALREADY_GENERATED",
          "expiresAt": "2026-11-27T19:47:42",
          "fallbackUsed": false,
          "fixedDice": 6,
          "gameId": 1,
          "modifier": 0,
          "nextRerollSocialCost": 0,
          "personalTurnNo": 7,
          "playerId": 1,
          "preparation": {
            "bands": [
              4,
              6,
              8
            ],
            "counts": [
              1,
              2,
              3,
              4
            ],
            "businessType": "PARTNER_RECRUIT",
            "sourceId": 90000103,
            "cellId": 90000103,
            "socialCost": 2,
            "operationId": "ac23eae8-4cf2-4323-a22c-e38b99b019c9",
            "diceProtocol": "SERVER_DICE_V1",
            "serverDice": {
              "rolls": [
                {
                  "authorizationRound": 0,
                  "rawDice": 2,
                  "effectiveDice": 6,
                  "fixedEffectSource": "PREPARED_OVERRIDE",
                  "fixedEffectId": null,
                  "generatedAt": "2026-11-27T19:45:42.223437800",
                  "origin": "PLAYER"
                }
              ],
              "phase": "ROLLED",
              "current": {
                "authorizationRound": 0,
                "rawDice": 2,
                "effectiveDice": 6,
                "fixedEffectSource": "PREPARED_OVERRIDE",
                "fixedEffectId": null,
                "generatedAt": "2026-11-27T19:45:42.223437800",
                "origin": "PLAYER"
              }
            }
          },
          "questId": null,
          "questResolution": null,
          "remainingSocial": 0,
          "rerollChain": {
            "personalTurnNo": 7,
            "claimed": false,
            "checkId": null,
            "status": "UNCLAIMED",
            "freeUsed": false,
            "paidUsed": false
          },
          "rerollUnavailableReason": "NO_ACTIVE_SWEETIE_BELLE",
          "rollType": "INITIAL",
          "settlementOperationId": null,
          "socialCost": 2,
          "stateVersion": 37,
          "status": "WAITING_ROLL"
        },
        "finalResult": null
      },
      "gameStatusText": "游戏中"
    },
    "questCheck": null,
    "questUpdates": [],
    "resultType": "CHECK_ROLL_PENDING",
    "resultTypeText": "CHECK_ROLL_PENDING",
    "shopBuy": null,
    "shopRefresh": null,
    "work": null
  },
  "errorCode": null,
  "msg": "success"
}
```

## FOREST_MOVE首次正式准备

没有属性或难度；本次费用已在准备扣除，尚未位移。

原始证据路径：`$.samples["firstActions.FOREST_MOVE"].response`。

请求：`POST /api/v1/games/1/actions`。

实际请求体：

```json
{
  "payload": {
    "targetCellId": 90000101,
    "diceProtocol": "SERVER_DICE_V1"
  },
  "actionType": "MOVE_ONE_STEP",
  "requestId": "eee7c86f-b8ba-47a5-8686-97dbe7fb1078",
  "playerId": 1,
  "stateVersion": 41
}
```

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "actionType": "MOVE_ONE_STEP",
    "actionTypeText": "移动",
    "animations": [],
    "bossProgress": null,
    "deckDraws": [],
    "gameId": 1,
    "investigation": null,
    "itemSell": null,
    "itemUse": null,
    "logs": [
      "服务端已出点，请确认，尚未结算。"
    ],
    "movement": null,
    "newStateVersion": 42,
    "nextAvailableActions": [
      {
        "actionType": "ABANDON_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "放弃任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "ACCEPT_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "接取任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DISCARD_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "弃置道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DISMISS_PARTNER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "遣散伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DRAW_PARTNER_OFFER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "翻开伙伴候选",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "END_TURN",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "结束回合",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "EQUIP_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "装备道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "MOVE_ONE_STEP",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "移动",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "PAY_QUEST_RESOURCE",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "支付任务资源",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "PLAY_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "打出道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "QUEST_FULL_SOCIAL_CHECK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "满社交任务判定",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "QUEST_SOCIAL_CHECK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "任务判定",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RECRUIT_PARTNER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "招募伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RECRUIT_PARTNER_FROM_OFFER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "从候选中招募伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "REFRESH_QUEST_OFFERS",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "刷新公共任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RESOLVE_TURN_START_EFFECT",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "处理回合开始效果",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_BUY_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "购买商店道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_REFRESH",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "刷新商店",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_SELL_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "出售道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SUBMIT_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "提交任务结算",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SUBMIT_QUEST_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "提交任务道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "UNEQUIP_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "收回装备",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "USE_CHARACTER_SKILL",
        "available": false,
        "reason": "没有尚未使用的主动角色技能",
        "actionTypeText": "使用角色技能",
        "reasonText": "没有尚未使用的主动角色技能"
      },
      {
        "actionType": "USE_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "使用道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "USE_RAILWAY",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "使用铁路",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "WORK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "打工",
        "reasonText": "先完成待掷骰判定"
      }
    ],
    "oldStateVersion": 41,
    "partnerOffer": null,
    "partnerRecruit": null,
    "pendingCheck": {
      "attemptNo": 1,
      "attributeType": null,
      "attributeValue": null,
      "authorizationRound": 0,
      "businessSourceId": 90000103,
      "businessType": "FOREST_MOVE",
      "canConfirm": true,
      "canDraw": false,
      "canReroll": true,
      "cancellationReason": null,
      "checkId": 8,
      "currentRoll": {
        "authorizationRound": 0,
        "rawDice": 6,
        "effectiveDice": 6,
        "fixedEffectSource": null,
        "fixedEffectId": null,
        "generatedAt": "2026-11-27T19:45:42.686665700",
        "origin": "PLAYER"
      },
      "diceProtocol": "SERVER_DICE_V1",
      "diceState": "ROLLED",
      "difficulty": null,
      "drawUnavailableReason": "ALREADY_GENERATED",
      "expiresAt": "2026-11-27T19:47:42",
      "fallbackUsed": false,
      "gameId": 1,
      "modifier": null,
      "nextRerollSocialCost": 0,
      "personalTurnNo": 8,
      "playerId": 1,
      "preparation": {
        "fromCellId": 90000103,
        "requestedTargetCellId": 90000101,
        "fromQ": 0,
        "fromR": 1,
        "targetQ": 0,
        "targetR": 0,
        "directionIndex": 4,
        "costSpeed": 1,
        "costCoins": 0,
        "businessType": "FOREST_MOVE",
        "sourceId": 90000103,
        "cellId": 90000103,
        "socialCost": 0,
        "operationId": "eee7c86f-b8ba-47a5-8686-97dbe7fb1078",
        "diceProtocol": "SERVER_DICE_V1",
        "serverDice": {
          "rolls": [
            {
              "authorizationRound": 0,
              "rawDice": 6,
              "effectiveDice": 6,
              "fixedEffectSource": null,
              "fixedEffectId": null,
              "generatedAt": "2026-11-27T19:45:42.686665700",
              "origin": "PLAYER"
            }
          ],
          "phase": "ROLLED",
          "current": {
            "authorizationRound": 0,
            "rawDice": 6,
            "effectiveDice": 6,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:42.686665700",
            "origin": "PLAYER"
          }
        }
      },
      "questId": null,
      "questResolution": null,
      "remainingSocial": 2,
      "rerollChain": {
        "personalTurnNo": 8,
        "claimed": false,
        "checkId": null,
        "status": "UNCLAIMED",
        "freeUsed": false,
        "paidUsed": false
      },
      "rollType": "INITIAL",
      "settlementOperationId": null,
      "socialCost": 0,
      "stateVersion": 42,
      "status": "WAITING_ROLL"
    },
    "playerFacingLogs": [
      "服务端已出点，请确认，尚未结算"
    ],
    "playerFacingMessage": "服务端已出点，请确认，尚未结算。",
    "playerViewState": {
      "gameId": 1,
      "mapConfigId": 900001,
      "gameStatus": "RUNNING",
      "currentRound": 8,
      "currentTurnUserId": 1,
      "currentTurnSeq": 15,
      "stateVersion": 42,
      "winnerUserId": null,
      "players": [
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_HONG_FANG_SET_DICE_6",
          "characterSkillName": "神之一手",
          "characterSkillText": "将骰子点数变为6（一局一次）",
          "coins": 0,
          "currentCellCode": "V23",
          "currentCellId": 90000103,
          "currentCellName": "伙伴招募处",
          "currentCellNameText": "伙伴招募处",
          "currentSocialPoints": 2,
          "currentSpeedPoints": 1,
          "effectiveAttributes": {
            "strength": 3,
            "speed": 2,
            "social": 2,
            "charm": 5,
            "magic": 3,
            "mind": 4
          },
          "equivalentPrestige": 5,
          "initialCharacterCode": "INITIAL_HONG_FANG",
          "initialCharacterId": 105,
          "initialCharacterName": "红方",
          "initialCharacterTitle": "赌徒",
          "isConnected": 1,
          "nickname": "服务端骰甲",
          "playerId": 1,
          "prestige": 1,
          "turnOrder": 1,
          "userId": 1
        },
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_YE_LING_EXTRA_TURN_PENDING",
          "characterSkillName": "通宵",
          "characterSkillText": "获得一个额外回合（一局一次）",
          "coins": 0,
          "currentCellCode": "V21",
          "currentCellId": 90000101,
          "currentCellName": "市政厅",
          "currentCellNameText": "市政厅",
          "currentSocialPoints": 2,
          "currentSpeedPoints": 3,
          "effectiveAttributes": {
            "strength": 2,
            "speed": 3,
            "social": 2,
            "charm": 2,
            "magic": 3,
            "mind": 2
          },
          "equivalentPrestige": 0,
          "initialCharacterCode": "INITIAL_YE_LING",
          "initialCharacterId": 109,
          "initialCharacterName": "夜灵",
          "initialCharacterTitle": "夜骐",
          "isConnected": 1,
          "nickname": "服务端骰乙",
          "playerId": 2,
          "prestige": 0,
          "turnOrder": 2,
          "userId": 2
        }
      ],
      "engineState": {
        "engineVersion": "EVENT_V2",
        "batchId": "CORE_9_PUBLIC_SHOP",
        "connectionPolicy": {
          "heartbeatSeconds": 5,
          "reconnectWaitSeconds": 10,
          "initialGraceSeconds": 45,
          "timeoutSeconds": 15
        },
        "movementRulesVersion": 2,
        "questSubmissionVersion": 1,
        "partnerRecruitmentVersion": 1,
        "serverDiceVersion": 1,
        "phase": "MIDDLE",
        "phaseCursor": 0,
        "personalTurnNo": 8,
        "isExtraTurn": false,
        "pausedReason": null,
        "currentPlayerId": 1,
        "personalTurns": [
          {
            "personalTurnNo": 8,
            "playerId": 1
          },
          {
            "personalTurnNo": 7,
            "playerId": 2
          }
        ],
        "publicShop": {
          "cellId": null,
          "cellName": "公共商店",
          "refreshSocialCost": 2,
          "shelfSize": 3,
          "items": [
            {
              "shelfSlotId": 1,
              "itemId": 1017,
              "itemName": "药剂",
              "itemType": "CONSUMABLE",
              "itemCategory": "法器",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "使用后你的团队所有面板数值+1持续两回合",
              "itemTag": null,
              "itemTypeText": "消耗品"
            },
            {
              "shelfSlotId": 2,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            },
            {
              "shelfSlotId": 3,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            }
          ],
          "reservedItems": [],
          "cellNameText": "公共商店",
          "inventoryGameId": 1,
          "inventoryScope": "GAME",
          "stateVersion": 42
        },
        "shops": [
          {
            "cellId": null,
            "cellName": "公共商店",
            "refreshSocialCost": 2,
            "shelfSize": 3,
            "items": [
              {
                "shelfSlotId": 1,
                "itemId": 1017,
                "itemName": "药剂",
                "itemType": "CONSUMABLE",
                "itemCategory": "法器",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "使用后你的团队所有面板数值+1持续两回合",
                "itemTag": null,
                "itemTypeText": "消耗品"
              },
              {
                "shelfSlotId": 2,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              },
              {
                "shelfSlotId": 3,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              }
            ],
            "reservedItems": [],
            "cellNameText": "公共商店",
            "inventoryGameId": 1,
            "inventoryScope": "GAME",
            "stateVersion": 42
          }
        ],
        "shopAccessPoints": [
          {
            "cellId": 90000102,
            "cellNameText": "水晶集市",
            "cellName": "水晶集市"
          },
          {
            "cellId": 90000114,
            "cellNameText": "小马谷商店",
            "cellName": "小马谷商店"
          }
        ],
        "pendingReward": null,
        "availableActions": [
          {
            "actionType": "ABANDON_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "放弃任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "ACCEPT_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "接取任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DISCARD_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "弃置道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DISMISS_PARTNER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "遣散伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DRAW_PARTNER_OFFER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "翻开伙伴候选",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "END_TURN",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "结束回合",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "EQUIP_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "装备道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "MOVE_ONE_STEP",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "移动",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "PAY_QUEST_RESOURCE",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "支付任务资源",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "PLAY_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "打出道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "QUEST_FULL_SOCIAL_CHECK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "满社交任务判定",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "QUEST_SOCIAL_CHECK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "任务判定",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RECRUIT_PARTNER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "招募伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RECRUIT_PARTNER_FROM_OFFER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "从候选中招募伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "REFRESH_QUEST_OFFERS",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "刷新公共任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RESOLVE_TURN_START_EFFECT",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "处理回合开始效果",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_BUY_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "购买商店道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_REFRESH",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "刷新商店",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_SELL_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "出售道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SUBMIT_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "提交任务结算",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SUBMIT_QUEST_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "提交任务道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "UNEQUIP_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "收回装备",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "USE_CHARACTER_SKILL",
            "available": false,
            "reason": "没有尚未使用的主动角色技能",
            "actionTypeText": "使用角色技能",
            "reasonText": "没有尚未使用的主动角色技能"
          },
          {
            "actionType": "USE_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "使用道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "USE_RAILWAY",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "使用铁路",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "WORK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "打工",
            "reasonText": "先完成待掷骰判定"
          }
        ],
        "pendingCheck": {
          "attemptNo": 1,
          "attributeType": null,
          "attributeValue": null,
          "authorizationRound": 0,
          "businessSourceId": 90000103,
          "businessType": "FOREST_MOVE",
          "canConfirm": true,
          "canDraw": false,
          "canReroll": true,
          "cancellationReason": null,
          "checkId": 8,
          "currentRoll": {
            "authorizationRound": 0,
            "rawDice": 6,
            "effectiveDice": 6,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:42.686665700",
            "origin": "PLAYER"
          },
          "diceProtocol": "SERVER_DICE_V1",
          "diceState": "ROLLED",
          "difficulty": null,
          "drawUnavailableReason": "ALREADY_GENERATED",
          "expiresAt": "2026-11-27T19:47:42",
          "fallbackUsed": false,
          "gameId": 1,
          "modifier": null,
          "nextRerollSocialCost": 0,
          "personalTurnNo": 8,
          "playerId": 1,
          "preparation": {
            "fromCellId": 90000103,
            "requestedTargetCellId": 90000101,
            "fromQ": 0,
            "fromR": 1,
            "targetQ": 0,
            "targetR": 0,
            "directionIndex": 4,
            "costSpeed": 1,
            "costCoins": 0,
            "businessType": "FOREST_MOVE",
            "sourceId": 90000103,
            "cellId": 90000103,
            "socialCost": 0,
            "operationId": "eee7c86f-b8ba-47a5-8686-97dbe7fb1078",
            "diceProtocol": "SERVER_DICE_V1",
            "serverDice": {
              "rolls": [
                {
                  "authorizationRound": 0,
                  "rawDice": 6,
                  "effectiveDice": 6,
                  "fixedEffectSource": null,
                  "fixedEffectId": null,
                  "generatedAt": "2026-11-27T19:45:42.686665700",
                  "origin": "PLAYER"
                }
              ],
              "phase": "ROLLED",
              "current": {
                "authorizationRound": 0,
                "rawDice": 6,
                "effectiveDice": 6,
                "fixedEffectSource": null,
                "fixedEffectId": null,
                "generatedAt": "2026-11-27T19:45:42.686665700",
                "origin": "PLAYER"
              }
            }
          },
          "questId": null,
          "questResolution": null,
          "remainingSocial": 2,
          "rerollChain": {
            "personalTurnNo": 8,
            "claimed": false,
            "checkId": null,
            "status": "UNCLAIMED",
            "freeUsed": false,
            "paidUsed": false
          },
          "rollType": "INITIAL",
          "settlementOperationId": null,
          "socialCost": 0,
          "stateVersion": 42,
          "status": "WAITING_ROLL"
        },
        "finalResult": null
      },
      "gameStatusText": "游戏中"
    },
    "questCheck": null,
    "questUpdates": [],
    "resultType": "CHECK_ROLL_PENDING",
    "resultTypeText": "CHECK_ROLL_PENDING",
    "shopBuy": null,
    "shopRefresh": null,
    "work": null
  },
  "errorCode": null,
  "msg": "success"
}
```

## 实际社交不足的预览

准备WORK后社交已为0。RESOURCE_NOT_ENOUGH返回精简data，属性/选项/stateVersion字段省略，不补null。

原始证据路径：`$.samples["workPreviewInsufficient"].response`。

请求：`GET /api/v1/games/1/checks/preview?actionType=WORK&attributeType=MAGIC`。

请求体：无。

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "canStart": false,
    "diceProtocol": "SERVER_DICE_V1",
    "unavailableReason": "资源不足",
    "unavailableReasonCode": "RESOURCE_NOT_ENOUGH",
    "actionType": "WORK"
  },
  "errorCode": null,
  "msg": "success"
}
```

## 重启后恢复待判定

GET的data直接是PendingCheckVO，不是data.pendingCheck。

原始证据路径：`$.samples["workRecovered"].response`。

请求：`GET /api/v1/games/1/checks/pending`。

请求体：无。

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "attemptNo": 1,
    "attributeType": "MAGIC",
    "attributeValue": 2,
    "authorizationRound": 0,
    "businessSourceId": 90000101,
    "businessType": "WORK",
    "canConfirm": true,
    "canDraw": false,
    "canReroll": false,
    "cancellationReason": null,
    "checkId": 6,
    "currentRoll": {
      "authorizationRound": 0,
      "rawDice": 1,
      "effectiveDice": 1,
      "fixedEffectSource": null,
      "fixedEffectId": null,
      "generatedAt": "2026-11-27T19:45:39.359084600",
      "origin": "PLAYER"
    },
    "diceProtocol": "SERVER_DICE_V1",
    "diceState": "ROLLED",
    "difficulty": 8,
    "drawUnavailableReason": "ALREADY_GENERATED",
    "expiresAt": "2026-11-27T19:47:39",
    "fallbackUsed": false,
    "gameId": 1,
    "modifier": 0,
    "nextRerollSocialCost": 0,
    "personalTurnNo": 6,
    "playerId": 1,
    "preparation": {
      "rule": {
        "id": 90000101,
        "cell_id": 90000104,
        "required_cell_tag": null,
        "attribute_type": "ANY",
        "difficulty": 8,
        "social_cost": 2,
        "reward_coins": 2,
        "created_at": "2026-11-27T19:44:56.143299",
        "updated_at": "2026-11-27T19:44:56.143299"
      },
      "businessType": "WORK",
      "sourceId": 90000101,
      "cellId": 90000104,
      "socialCost": 2,
      "operationId": "ef1b6b76-6445-4858-8475-4f7e43814e39",
      "diceProtocol": "SERVER_DICE_V1",
      "serverDice": {
        "rolls": [
          {
            "authorizationRound": 0,
            "rawDice": 1,
            "effectiveDice": 1,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:39.359084600",
            "origin": "PLAYER"
          }
        ],
        "phase": "ROLLED",
        "current": {
          "authorizationRound": 0,
          "rawDice": 1,
          "effectiveDice": 1,
          "fixedEffectSource": null,
          "fixedEffectId": null,
          "generatedAt": "2026-11-27T19:45:39.359084600",
          "origin": "PLAYER"
        }
      }
    },
    "questId": null,
    "questResolution": null,
    "remainingSocial": 0,
    "rerollChain": {
      "personalTurnNo": 6,
      "claimed": false,
      "checkId": null,
      "status": "UNCLAIMED",
      "freeUsed": false,
      "paidUsed": false
    },
    "rerollUnavailableReason": "NO_ACTIVE_SWEETIE_BELLE",
    "rollType": "INITIAL",
    "settlementOperationId": null,
    "socialCost": 2,
    "stateVersion": 31,
    "status": "WAITING_ROLL"
  },
  "errorCode": null,
  "msg": "success"
}
```

## 红方在已出点后发动

这是完整技能actions响应。读取data.playerViewState.engineState.pendingCheck；currentRoll保持，pendingFixedDice=6。原件中若还有data.pendingCheck镜像也保留，但不存在响应根pendingCheck。

原始证据路径：`$.samples["hongAfterPointSkill"].response`。

请求：`POST /api/v1/games/1/actions`。

实际请求体：

```json
{
  "payload": {},
  "actionType": "USE_CHARACTER_SKILL",
  "requestId": "3a3a4f29-2628-47b4-85b4-ac7e43414e80",
  "playerId": 1,
  "stateVersion": 31
}
```

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "actionType": "USE_CHARACTER_SKILL",
    "actionTypeText": "使用角色技能",
    "animations": [],
    "bossProgress": null,
    "deckDraws": [],
    "gameId": 1,
    "investigation": null,
    "itemSell": null,
    "itemUse": null,
    "logs": [
      "使用角色技能已完成。"
    ],
    "movement": null,
    "newStateVersion": 32,
    "nextAvailableActions": [
      {
        "actionType": "ABANDON_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "放弃任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "ACCEPT_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "接取任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DISCARD_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "弃置道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DISMISS_PARTNER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "遣散伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "DRAW_PARTNER_OFFER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "翻开伙伴候选",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "END_TURN",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "结束回合",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "EQUIP_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "装备道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "MOVE_ONE_STEP",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "移动",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "PAY_QUEST_RESOURCE",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "支付任务资源",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "PLAY_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "打出道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "QUEST_FULL_SOCIAL_CHECK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "满社交任务判定",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "QUEST_SOCIAL_CHECK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "任务判定",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RECRUIT_PARTNER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "招募伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RECRUIT_PARTNER_FROM_OFFER",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "从候选中招募伙伴",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "REFRESH_QUEST_OFFERS",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "刷新公共任务",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "RESOLVE_TURN_START_EFFECT",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "处理回合开始效果",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_BUY_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "购买商店道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_REFRESH",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "刷新商店",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SHOP_SELL_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "出售道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SUBMIT_QUEST",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "提交任务结算",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "SUBMIT_QUEST_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "提交任务道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "UNEQUIP_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "收回装备",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "USE_CHARACTER_SKILL",
        "available": false,
        "reason": "没有尚未使用的主动角色技能",
        "actionTypeText": "使用角色技能",
        "reasonText": "没有尚未使用的主动角色技能"
      },
      {
        "actionType": "USE_ITEM",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "使用道具",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "USE_RAILWAY",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "使用铁路",
        "reasonText": "先完成待掷骰判定"
      },
      {
        "actionType": "WORK",
        "available": false,
        "reason": "先完成待掷骰判定",
        "actionTypeText": "打工",
        "reasonText": "先完成待掷骰判定"
      }
    ],
    "oldStateVersion": 31,
    "partnerOffer": null,
    "partnerRecruit": null,
    "pendingCheck": {
      "attemptNo": 1,
      "attributeType": "MAGIC",
      "attributeValue": 2,
      "authorizationRound": 0,
      "businessSourceId": 90000101,
      "businessType": "WORK",
      "canConfirm": true,
      "canDraw": false,
      "canReroll": false,
      "cancellationReason": null,
      "checkId": 6,
      "currentRoll": {
        "authorizationRound": 0,
        "rawDice": 1,
        "effectiveDice": 1,
        "fixedEffectSource": null,
        "fixedEffectId": null,
        "generatedAt": "2026-11-27T19:45:39.359084600",
        "origin": "PLAYER"
      },
      "diceProtocol": "SERVER_DICE_V1",
      "diceState": "ROLLED",
      "difficulty": 8,
      "drawUnavailableReason": "ALREADY_GENERATED",
      "expiresAt": "2026-11-27T19:47:39",
      "fallbackUsed": false,
      "gameId": 1,
      "modifier": 0,
      "nextRerollSocialCost": 0,
      "pendingFixedDice": 6,
      "personalTurnNo": 6,
      "playerId": 1,
      "preparation": {
        "rule": {
          "id": 90000101,
          "cell_id": 90000104,
          "required_cell_tag": null,
          "attribute_type": "ANY",
          "difficulty": 8,
          "social_cost": 2,
          "reward_coins": 2,
          "created_at": "2026-11-27T19:44:56.143299",
          "updated_at": "2026-11-27T19:44:56.143299"
        },
        "businessType": "WORK",
        "sourceId": 90000101,
        "cellId": 90000104,
        "socialCost": 2,
        "operationId": "ef1b6b76-6445-4858-8475-4f7e43814e39",
        "diceProtocol": "SERVER_DICE_V1",
        "serverDice": {
          "rolls": [
            {
              "authorizationRound": 0,
              "rawDice": 1,
              "effectiveDice": 1,
              "fixedEffectSource": null,
              "fixedEffectId": null,
              "generatedAt": "2026-11-27T19:45:39.359084600",
              "origin": "PLAYER"
            }
          ],
          "phase": "ROLLED",
          "current": {
            "authorizationRound": 0,
            "rawDice": 1,
            "effectiveDice": 1,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:39.359084600",
            "origin": "PLAYER"
          }
        }
      },
      "questId": null,
      "questResolution": null,
      "remainingSocial": 0,
      "rerollChain": {
        "personalTurnNo": 6,
        "claimed": false,
        "checkId": null,
        "status": "UNCLAIMED",
        "freeUsed": false,
        "paidUsed": false
      },
      "rerollUnavailableReason": "NO_ACTIVE_SWEETIE_BELLE",
      "rollType": "INITIAL",
      "settlementOperationId": null,
      "socialCost": 2,
      "stateVersion": 32,
      "status": "WAITING_ROLL"
    },
    "playerFacingLogs": [
      "使用角色技能已完成"
    ],
    "playerFacingMessage": "你使用了角色技能。",
    "playerViewState": {
      "gameId": 1,
      "mapConfigId": 900001,
      "gameStatus": "RUNNING",
      "currentRound": 6,
      "currentTurnUserId": 1,
      "currentTurnSeq": 11,
      "stateVersion": 32,
      "winnerUserId": null,
      "players": [
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_HONG_FANG_SET_DICE_6",
          "characterSkillName": "神之一手",
          "characterSkillText": "将骰子点数变为6（一局一次）",
          "coins": 0,
          "currentCellCode": "V24",
          "currentCellId": 90000104,
          "currentCellName": "天气工厂",
          "currentCellNameText": "天气工厂",
          "currentSocialPoints": 0,
          "currentSpeedPoints": 2,
          "effectiveAttributes": {
            "strength": 3,
            "speed": 2,
            "social": 2,
            "charm": 3,
            "magic": 2,
            "mind": 2
          },
          "equivalentPrestige": 5,
          "initialCharacterCode": "INITIAL_HONG_FANG",
          "initialCharacterId": 105,
          "initialCharacterName": "红方",
          "initialCharacterTitle": "赌徒",
          "isConnected": 1,
          "nickname": "服务端骰甲",
          "playerId": 1,
          "prestige": 5,
          "turnOrder": 1,
          "userId": 1
        },
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_YE_LING_EXTRA_TURN_PENDING",
          "characterSkillName": "通宵",
          "characterSkillText": "获得一个额外回合（一局一次）",
          "coins": 0,
          "currentCellCode": "V21",
          "currentCellId": 90000101,
          "currentCellName": "市政厅",
          "currentCellNameText": "市政厅",
          "currentSocialPoints": 2,
          "currentSpeedPoints": 3,
          "effectiveAttributes": {
            "strength": 2,
            "speed": 3,
            "social": 2,
            "charm": 2,
            "magic": 3,
            "mind": 2
          },
          "equivalentPrestige": 0,
          "initialCharacterCode": "INITIAL_YE_LING",
          "initialCharacterId": 109,
          "initialCharacterName": "夜灵",
          "initialCharacterTitle": "夜骐",
          "isConnected": 1,
          "nickname": "服务端骰乙",
          "playerId": 2,
          "prestige": 0,
          "turnOrder": 2,
          "userId": 2
        }
      ],
      "engineState": {
        "engineVersion": "EVENT_V2",
        "batchId": "CORE_9_PUBLIC_SHOP",
        "connectionPolicy": {
          "heartbeatSeconds": 5,
          "reconnectWaitSeconds": 10,
          "initialGraceSeconds": 45,
          "timeoutSeconds": 15
        },
        "movementRulesVersion": 2,
        "questSubmissionVersion": 1,
        "partnerRecruitmentVersion": 1,
        "serverDiceVersion": 1,
        "phase": "MIDDLE",
        "phaseCursor": 0,
        "personalTurnNo": 6,
        "isExtraTurn": false,
        "pausedReason": null,
        "currentPlayerId": 1,
        "personalTurns": [
          {
            "personalTurnNo": 6,
            "playerId": 1
          },
          {
            "personalTurnNo": 5,
            "playerId": 2
          }
        ],
        "publicShop": {
          "cellId": null,
          "cellName": "公共商店",
          "refreshSocialCost": 2,
          "shelfSize": 3,
          "items": [
            {
              "shelfSlotId": 1,
              "itemId": 1017,
              "itemName": "药剂",
              "itemType": "CONSUMABLE",
              "itemCategory": "法器",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "使用后你的团队所有面板数值+1持续两回合",
              "itemTag": null,
              "itemTypeText": "消耗品"
            },
            {
              "shelfSlotId": 2,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            },
            {
              "shelfSlotId": 3,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            }
          ],
          "reservedItems": [],
          "cellNameText": "公共商店",
          "inventoryGameId": 1,
          "inventoryScope": "GAME",
          "stateVersion": 32
        },
        "shops": [
          {
            "cellId": null,
            "cellName": "公共商店",
            "refreshSocialCost": 2,
            "shelfSize": 3,
            "items": [
              {
                "shelfSlotId": 1,
                "itemId": 1017,
                "itemName": "药剂",
                "itemType": "CONSUMABLE",
                "itemCategory": "法器",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "使用后你的团队所有面板数值+1持续两回合",
                "itemTag": null,
                "itemTypeText": "消耗品"
              },
              {
                "shelfSlotId": 2,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              },
              {
                "shelfSlotId": 3,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              }
            ],
            "reservedItems": [],
            "cellNameText": "公共商店",
            "inventoryGameId": 1,
            "inventoryScope": "GAME",
            "stateVersion": 32
          }
        ],
        "shopAccessPoints": [
          {
            "cellId": 90000102,
            "cellNameText": "水晶集市",
            "cellName": "水晶集市"
          },
          {
            "cellId": 90000114,
            "cellNameText": "小马谷商店",
            "cellName": "小马谷商店"
          }
        ],
        "pendingReward": null,
        "availableActions": [
          {
            "actionType": "ABANDON_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "放弃任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "ACCEPT_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "接取任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DISCARD_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "弃置道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DISMISS_PARTNER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "遣散伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "DRAW_PARTNER_OFFER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "翻开伙伴候选",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "END_TURN",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "结束回合",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "EQUIP_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "装备道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "MOVE_ONE_STEP",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "移动",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "PAY_QUEST_RESOURCE",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "支付任务资源",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "PLAY_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "打出道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "QUEST_FULL_SOCIAL_CHECK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "满社交任务判定",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "QUEST_SOCIAL_CHECK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "任务判定",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RECRUIT_PARTNER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "招募伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RECRUIT_PARTNER_FROM_OFFER",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "从候选中招募伙伴",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "REFRESH_QUEST_OFFERS",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "刷新公共任务",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "RESOLVE_TURN_START_EFFECT",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "处理回合开始效果",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_BUY_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "购买商店道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_REFRESH",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "刷新商店",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SHOP_SELL_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "出售道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SUBMIT_QUEST",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "提交任务结算",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "SUBMIT_QUEST_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "提交任务道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "UNEQUIP_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "收回装备",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "USE_CHARACTER_SKILL",
            "available": false,
            "reason": "没有尚未使用的主动角色技能",
            "actionTypeText": "使用角色技能",
            "reasonText": "没有尚未使用的主动角色技能"
          },
          {
            "actionType": "USE_ITEM",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "使用道具",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "USE_RAILWAY",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "使用铁路",
            "reasonText": "先完成待掷骰判定"
          },
          {
            "actionType": "WORK",
            "available": false,
            "reason": "先完成待掷骰判定",
            "actionTypeText": "打工",
            "reasonText": "先完成待掷骰判定"
          }
        ],
        "pendingCheck": {
          "attemptNo": 1,
          "attributeType": "MAGIC",
          "attributeValue": 2,
          "authorizationRound": 0,
          "businessSourceId": 90000101,
          "businessType": "WORK",
          "canConfirm": true,
          "canDraw": false,
          "canReroll": false,
          "cancellationReason": null,
          "checkId": 6,
          "currentRoll": {
            "authorizationRound": 0,
            "rawDice": 1,
            "effectiveDice": 1,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:39.359084600",
            "origin": "PLAYER"
          },
          "diceProtocol": "SERVER_DICE_V1",
          "diceState": "ROLLED",
          "difficulty": 8,
          "drawUnavailableReason": "ALREADY_GENERATED",
          "expiresAt": "2026-11-27T19:47:39",
          "fallbackUsed": false,
          "gameId": 1,
          "modifier": 0,
          "nextRerollSocialCost": 0,
          "pendingFixedDice": 6,
          "personalTurnNo": 6,
          "playerId": 1,
          "preparation": {
            "rule": {
              "id": 90000101,
              "cell_id": 90000104,
              "required_cell_tag": null,
              "attribute_type": "ANY",
              "difficulty": 8,
              "social_cost": 2,
              "reward_coins": 2,
              "created_at": "2026-11-27T19:44:56.143299",
              "updated_at": "2026-11-27T19:44:56.143299"
            },
            "businessType": "WORK",
            "sourceId": 90000101,
            "cellId": 90000104,
            "socialCost": 2,
            "operationId": "ef1b6b76-6445-4858-8475-4f7e43814e39",
            "diceProtocol": "SERVER_DICE_V1",
            "serverDice": {
              "rolls": [
                {
                  "authorizationRound": 0,
                  "rawDice": 1,
                  "effectiveDice": 1,
                  "fixedEffectSource": null,
                  "fixedEffectId": null,
                  "generatedAt": "2026-11-27T19:45:39.359084600",
                  "origin": "PLAYER"
                }
              ],
              "phase": "ROLLED",
              "current": {
                "authorizationRound": 0,
                "rawDice": 1,
                "effectiveDice": 1,
                "fixedEffectSource": null,
                "fixedEffectId": null,
                "generatedAt": "2026-11-27T19:45:39.359084600",
                "origin": "PLAYER"
              }
            }
          },
          "questId": null,
          "questResolution": null,
          "remainingSocial": 0,
          "rerollChain": {
            "personalTurnNo": 6,
            "claimed": false,
            "checkId": null,
            "status": "UNCLAIMED",
            "freeUsed": false,
            "paidUsed": false
          },
          "rerollUnavailableReason": "NO_ACTIVE_SWEETIE_BELLE",
          "rollType": "INITIAL",
          "settlementOperationId": null,
          "socialCost": 2,
          "stateVersion": 32,
          "status": "WAITING_ROLL"
        },
        "finalResult": null
      },
      "gameStatusText": "游戏中"
    },
    "questCheck": null,
    "questUpdates": [],
    "resultType": "USE_CHARACTER_SKILL",
    "resultTypeText": "角色技能已生效",
    "shopBuy": null,
    "shopRefresh": null,
    "work": null
  },
  "errorCode": null,
  "msg": "success"
}
```

## 技能后准确刷新路径

GET /checks/pending的data即待判定，当前点、期限与技能回执玩家视图一致；使用新的stateVersion。

原始证据路径：`$.samples["hongPendingRefresh"].response`。

请求：`GET /api/v1/games/1/checks/pending`。

请求体：无。

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "attemptNo": 1,
    "attributeType": "MAGIC",
    "attributeValue": 2,
    "authorizationRound": 0,
    "businessSourceId": 90000101,
    "businessType": "WORK",
    "canConfirm": true,
    "canDraw": false,
    "canReroll": false,
    "cancellationReason": null,
    "checkId": 6,
    "currentRoll": {
      "authorizationRound": 0,
      "rawDice": 1,
      "effectiveDice": 1,
      "fixedEffectSource": null,
      "fixedEffectId": null,
      "generatedAt": "2026-11-27T19:45:39.359084600",
      "origin": "PLAYER"
    },
    "diceProtocol": "SERVER_DICE_V1",
    "diceState": "ROLLED",
    "difficulty": 8,
    "drawUnavailableReason": "ALREADY_GENERATED",
    "expiresAt": "2026-11-27T19:47:39",
    "fallbackUsed": false,
    "gameId": 1,
    "modifier": 0,
    "nextRerollSocialCost": 0,
    "pendingFixedDice": 6,
    "personalTurnNo": 6,
    "playerId": 1,
    "preparation": {
      "rule": {
        "id": 90000101,
        "cell_id": 90000104,
        "required_cell_tag": null,
        "attribute_type": "ANY",
        "difficulty": 8,
        "social_cost": 2,
        "reward_coins": 2,
        "created_at": "2026-11-27T19:44:56.143299",
        "updated_at": "2026-11-27T19:44:56.143299"
      },
      "businessType": "WORK",
      "sourceId": 90000101,
      "cellId": 90000104,
      "socialCost": 2,
      "operationId": "ef1b6b76-6445-4858-8475-4f7e43814e39",
      "diceProtocol": "SERVER_DICE_V1",
      "serverDice": {
        "rolls": [
          {
            "authorizationRound": 0,
            "rawDice": 1,
            "effectiveDice": 1,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:39.359084600",
            "origin": "PLAYER"
          }
        ],
        "phase": "ROLLED",
        "current": {
          "authorizationRound": 0,
          "rawDice": 1,
          "effectiveDice": 1,
          "fixedEffectSource": null,
          "fixedEffectId": null,
          "generatedAt": "2026-11-27T19:45:39.359084600",
          "origin": "PLAYER"
        }
      }
    },
    "questId": null,
    "questResolution": null,
    "remainingSocial": 0,
    "rerollChain": {
      "personalTurnNo": 6,
      "claimed": false,
      "checkId": null,
      "status": "UNCLAIMED",
      "freeUsed": false,
      "paidUsed": false
    },
    "rerollUnavailableReason": "NO_ACTIVE_SWEETIE_BELLE",
    "rollType": "INITIAL",
    "settlementOperationId": null,
    "socialCost": 2,
    "stateVersion": 32,
    "status": "WAITING_ROLL"
  },
  "errorCode": null,
  "msg": "success"
}
```

## 森林重投授权

/reroll的data直接为PendingCheckVO；WAITING_DRAW，currentRoll字段不存在，不是null。

原始证据路径：`$.samples["forestRerollAuthorized"].response`。

请求：`POST /api/v1/games/1/checks/8/reroll`。

实际请求体：

```json
{
  "stateVersion": 42,
  "requestId": "6c344ca2-bd01-4bc5-a24a-45035923b651",
  "authorizationRound": 0
}
```

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "attemptNo": 1,
    "attributeType": null,
    "attributeValue": null,
    "authorizationRound": 1,
    "businessSourceId": 90000103,
    "businessType": "FOREST_MOVE",
    "canConfirm": false,
    "canDraw": true,
    "canReroll": false,
    "cancellationReason": null,
    "checkId": 8,
    "confirmUnavailableReason": "AWAITING_SERVER_DRAW",
    "diceProtocol": "SERVER_DICE_V1",
    "diceState": "WAITING_DRAW",
    "difficulty": null,
    "expiresAt": "2026-11-27T19:47:42",
    "fallbackUsed": false,
    "gameId": 1,
    "modifier": null,
    "nextRerollSocialCost": 1,
    "personalTurnNo": 8,
    "playerId": 1,
    "preparation": {
      "fromCellId": 90000103,
      "requestedTargetCellId": 90000101,
      "fromQ": 0,
      "fromR": 1,
      "targetQ": 0,
      "targetR": 0,
      "directionIndex": 4,
      "costSpeed": 1,
      "costCoins": 0,
      "businessType": "FOREST_MOVE",
      "sourceId": 90000103,
      "cellId": 90000103,
      "socialCost": 0,
      "operationId": "eee7c86f-b8ba-47a5-8686-97dbe7fb1078",
      "diceProtocol": "SERVER_DICE_V1",
      "serverDice": {
        "rolls": [
          {
            "authorizationRound": 0,
            "rawDice": 6,
            "effectiveDice": 6,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:42.686665700",
            "origin": "PLAYER"
          }
        ],
        "phase": "WAITING_DRAW"
      }
    },
    "questId": null,
    "questResolution": null,
    "remainingSocial": 2,
    "rerollChain": {
      "personalTurnNo": 8,
      "claimed": true,
      "checkId": 8,
      "status": "OPEN",
      "freeUsed": true,
      "paidUsed": false
    },
    "rerollUnavailableReason": "AWAITING_SERVER_DRAW",
    "rollType": "INITIAL",
    "settlementOperationId": null,
    "socialCost": 0,
    "stateVersion": 43,
    "status": "WAITING_ROLL"
  },
  "errorCode": null,
  "msg": "success"
}
```

## 森林重投之后点击再次出点

/draw才产生本轮新点，data.currentRoll存在；原forestAfterReroll键已删除，用此准确名称。

原始证据路径：`$.samples["forestDrawGenerated"].response`。

请求：`POST /api/v1/games/1/checks/8/draw`。

实际请求体：

```json
{
  "stateVersion": 43,
  "requestId": "791f2b4f-c2fb-4335-bc31-8dfb227f944a",
  "authorizationRound": 1
}
```

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "attemptNo": 1,
    "attributeType": null,
    "attributeValue": null,
    "authorizationRound": 1,
    "businessSourceId": 90000103,
    "businessType": "FOREST_MOVE",
    "canConfirm": true,
    "canDraw": false,
    "canReroll": true,
    "cancellationReason": null,
    "checkId": 8,
    "currentRoll": {
      "authorizationRound": 1,
      "rawDice": 6,
      "effectiveDice": 6,
      "fixedEffectSource": null,
      "fixedEffectId": null,
      "generatedAt": "2026-11-27T19:45:42.757790600",
      "origin": "PLAYER"
    },
    "diceProtocol": "SERVER_DICE_V1",
    "diceState": "ROLLED",
    "difficulty": null,
    "drawUnavailableReason": "ALREADY_GENERATED",
    "expiresAt": "2026-11-27T19:47:42",
    "fallbackUsed": false,
    "gameId": 1,
    "modifier": null,
    "nextRerollSocialCost": 1,
    "personalTurnNo": 8,
    "playerId": 1,
    "preparation": {
      "fromCellId": 90000103,
      "requestedTargetCellId": 90000101,
      "fromQ": 0,
      "fromR": 1,
      "targetQ": 0,
      "targetR": 0,
      "directionIndex": 4,
      "costSpeed": 1,
      "costCoins": 0,
      "businessType": "FOREST_MOVE",
      "sourceId": 90000103,
      "cellId": 90000103,
      "socialCost": 0,
      "operationId": "eee7c86f-b8ba-47a5-8686-97dbe7fb1078",
      "diceProtocol": "SERVER_DICE_V1",
      "serverDice": {
        "rolls": [
          {
            "authorizationRound": 0,
            "rawDice": 6,
            "effectiveDice": 6,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:42.686665700",
            "origin": "PLAYER"
          },
          {
            "authorizationRound": 1,
            "rawDice": 6,
            "effectiveDice": 6,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:42.757790600",
            "origin": "PLAYER"
          }
        ],
        "phase": "ROLLED",
        "current": {
          "authorizationRound": 1,
          "rawDice": 6,
          "effectiveDice": 6,
          "fixedEffectSource": null,
          "fixedEffectId": null,
          "generatedAt": "2026-11-27T19:45:42.757790600",
          "origin": "PLAYER"
        }
      }
    },
    "questId": null,
    "questResolution": null,
    "remainingSocial": 2,
    "rerollChain": {
      "personalTurnNo": 8,
      "claimed": true,
      "checkId": 8,
      "status": "OPEN",
      "freeUsed": true,
      "paidUsed": false
    },
    "rollType": "INITIAL",
    "settlementOperationId": null,
    "socialCost": 0,
    "stateVersion": 44,
    "status": "WAITING_ROLL"
  },
  "errorCode": null,
  "msg": "success"
}
```

## QUEST最终确认

最终CheckRollResponse；判定结果按本次真实成败返回，不把确认当自动SUBMIT_QUEST。

原始证据路径：`$.samples["confirm.QUEST"].response`。

请求：`POST /api/v1/games/1/checks/1/confirm`。

实际请求体：

```json
{
  "stateVersion": 6,
  "requestId": "b96d582a-3667-4c47-bd7e-1a165a049ece",
  "authorizationRound": 0
}
```

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "pendingCheck": {
      "attemptNo": 1,
      "attributeType": "SOCIAL",
      "attributeValue": 2,
      "authorizationRound": 0,
      "businessSourceId": 1,
      "businessType": "QUEST",
      "canConfirm": false,
      "canDraw": false,
      "canReroll": false,
      "cancellationReason": null,
      "checkId": 1,
      "confirmUnavailableReason": "CHECK_FINALIZED",
      "currentRoll": {
        "authorizationRound": 0,
        "rawDice": 1,
        "effectiveDice": 1,
        "fixedEffectSource": null,
        "fixedEffectId": null,
        "generatedAt": "2026-11-27T19:45:37.477706300",
        "origin": "PLAYER"
      },
      "diceProtocol": "SERVER_DICE_V1",
      "diceState": "COMPLETED",
      "difficulty": 7,
      "drawUnavailableReason": "CHECK_FINALIZED",
      "expiresAt": "2026-11-27T19:47:37",
      "fallbackUsed": false,
      "gameId": 1,
      "modifier": 0,
      "nextRerollSocialCost": 0,
      "personalTurnNo": 2,
      "playerId": 1,
      "preparation": {
        "questCode": "OFFICIAL_QUEST_013",
        "businessType": "QUEST",
        "sourceId": 1,
        "cellId": 90000107,
        "socialCost": 2,
        "operationId": "1a4a8ac8-220e-4767-a318-1b81b7f27c21",
        "diceProtocol": "SERVER_DICE_V1",
        "serverDice": {
          "rolls": [
            {
              "authorizationRound": 0,
              "rawDice": 1,
              "effectiveDice": 1,
              "fixedEffectSource": null,
              "fixedEffectId": null,
              "generatedAt": "2026-11-27T19:45:37.477706300",
              "origin": "PLAYER"
            }
          ],
          "phase": "COMPLETED",
          "current": {
            "authorizationRound": 0,
            "rawDice": 1,
            "effectiveDice": 1,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:37.477706300",
            "origin": "PLAYER"
          }
        }
      },
      "questId": 113,
      "questResolution": "FAILED_ATTEMPT",
      "remainingSocial": 0,
      "rerollChain": {
        "personalTurnNo": 2,
        "claimed": false,
        "checkId": null,
        "status": "UNCLAIMED",
        "freeUsed": false,
        "paidUsed": false
      },
      "rerollUnavailableReason": "CHECK_FINALIZED",
      "rollType": "INITIAL",
      "settlementOperationId": "b96d582a-3667-4c47-bd7e-1a165a049ece",
      "socialCost": 2,
      "stateVersion": 7,
      "status": "COMPLETED"
    },
    "submittedDice": 1,
    "effectiveDice": 1,
    "checkResult": {
      "dice": 1,
      "attributeType": "SOCIAL",
      "attributeValue": 2,
      "modifier": 0,
      "finalValue": 3,
      "difficulty": 7,
      "success": false,
      "attributeTypeText": "社交"
    },
    "questUpdates": [],
    "playerViewState": {
      "gameId": 1,
      "mapConfigId": 900001,
      "gameStatus": "RUNNING",
      "currentRound": 2,
      "currentTurnUserId": 1,
      "currentTurnSeq": 3,
      "stateVersion": 7,
      "winnerUserId": null,
      "players": [
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_HONG_FANG_SET_DICE_6",
          "characterSkillName": "神之一手",
          "characterSkillText": "将骰子点数变为6（一局一次）",
          "coins": 0,
          "currentCellCode": "V27",
          "currentCellId": 90000107,
          "currentCellName": "方糖屋",
          "currentCellNameText": "方糖屋",
          "currentSocialPoints": 0,
          "currentSpeedPoints": 2,
          "effectiveAttributes": {
            "strength": 3,
            "speed": 2,
            "social": 2,
            "charm": 3,
            "magic": 2,
            "mind": 2
          },
          "equivalentPrestige": 0,
          "initialCharacterCode": "INITIAL_HONG_FANG",
          "initialCharacterId": 105,
          "initialCharacterName": "红方",
          "initialCharacterTitle": "赌徒",
          "isConnected": 1,
          "nickname": "服务端骰甲",
          "playerId": 1,
          "prestige": 0,
          "turnOrder": 1,
          "userId": 1
        },
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_YE_LING_EXTRA_TURN_PENDING",
          "characterSkillName": "通宵",
          "characterSkillText": "获得一个额外回合（一局一次）",
          "coins": 0,
          "currentCellCode": "V21",
          "currentCellId": 90000101,
          "currentCellName": "市政厅",
          "currentCellNameText": "市政厅",
          "currentSocialPoints": 2,
          "currentSpeedPoints": 3,
          "effectiveAttributes": {
            "strength": 2,
            "speed": 3,
            "social": 2,
            "charm": 2,
            "magic": 3,
            "mind": 2
          },
          "equivalentPrestige": 0,
          "initialCharacterCode": "INITIAL_YE_LING",
          "initialCharacterId": 109,
          "initialCharacterName": "夜灵",
          "initialCharacterTitle": "夜骐",
          "isConnected": 1,
          "nickname": "服务端骰乙",
          "playerId": 2,
          "prestige": 0,
          "turnOrder": 2,
          "userId": 2
        }
      ],
      "engineState": {
        "engineVersion": "EVENT_V2",
        "batchId": "CORE_9_PUBLIC_SHOP",
        "connectionPolicy": {
          "heartbeatSeconds": 5,
          "reconnectWaitSeconds": 10,
          "initialGraceSeconds": 45,
          "timeoutSeconds": 15
        },
        "movementRulesVersion": 2,
        "questSubmissionVersion": 1,
        "partnerRecruitmentVersion": 1,
        "serverDiceVersion": 1,
        "phase": "MIDDLE",
        "phaseCursor": 0,
        "personalTurnNo": 2,
        "isExtraTurn": false,
        "pausedReason": null,
        "currentPlayerId": 1,
        "personalTurns": [
          {
            "personalTurnNo": 2,
            "playerId": 1
          },
          {
            "personalTurnNo": 1,
            "playerId": 2
          }
        ],
        "publicShop": {
          "cellId": null,
          "cellName": "公共商店",
          "refreshSocialCost": 2,
          "shelfSize": 3,
          "items": [
            {
              "shelfSlotId": 1,
              "itemId": 1017,
              "itemName": "药剂",
              "itemType": "CONSUMABLE",
              "itemCategory": "法器",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "使用后你的团队所有面板数值+1持续两回合",
              "itemTag": null,
              "itemTypeText": "消耗品"
            },
            {
              "shelfSlotId": 2,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            },
            {
              "shelfSlotId": 3,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            }
          ],
          "reservedItems": [],
          "cellNameText": "公共商店",
          "inventoryGameId": 1,
          "inventoryScope": "GAME",
          "stateVersion": 7
        },
        "shops": [
          {
            "cellId": null,
            "cellName": "公共商店",
            "refreshSocialCost": 2,
            "shelfSize": 3,
            "items": [
              {
                "shelfSlotId": 1,
                "itemId": 1017,
                "itemName": "药剂",
                "itemType": "CONSUMABLE",
                "itemCategory": "法器",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "使用后你的团队所有面板数值+1持续两回合",
                "itemTag": null,
                "itemTypeText": "消耗品"
              },
              {
                "shelfSlotId": 2,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              },
              {
                "shelfSlotId": 3,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              }
            ],
            "reservedItems": [],
            "cellNameText": "公共商店",
            "inventoryGameId": 1,
            "inventoryScope": "GAME",
            "stateVersion": 7
          }
        ],
        "shopAccessPoints": [
          {
            "cellId": 90000102,
            "cellNameText": "水晶集市",
            "cellName": "水晶集市"
          },
          {
            "cellId": 90000114,
            "cellNameText": "小马谷商店",
            "cellName": "小马谷商店"
          }
        ],
        "pendingReward": null,
        "availableActions": [
          {
            "actionType": "ABANDON_QUEST",
            "available": false,
            "reason": "放弃任务需要1声望",
            "actionTypeText": "放弃任务",
            "reasonText": "放弃任务需要1声望"
          },
          {
            "actionType": "ACCEPT_QUEST",
            "available": false,
            "reason": "请先到任务板",
            "actionTypeText": "接取任务",
            "reasonText": "请先到任务板"
          },
          {
            "actionType": "DISCARD_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "弃置道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "DISMISS_PARTNER",
            "available": false,
            "reason": "没有可遣散的伙伴",
            "actionTypeText": "遣散伙伴",
            "reasonText": "没有可遣散的伙伴"
          },
          {
            "actionType": "DRAW_PARTNER_OFFER",
            "available": false,
            "reason": "请先到招募点",
            "actionTypeText": "翻开伙伴候选",
            "reasonText": "请先到招募点"
          },
          {
            "actionType": "END_TURN",
            "available": true,
            "reason": null,
            "actionTypeText": "结束回合",
            "reasonText": null
          },
          {
            "actionType": "EQUIP_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "装备道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "MOVE_ONE_STEP",
            "available": true,
            "reason": null,
            "actionTypeText": "移动",
            "reasonText": null
          },
          {
            "actionType": "PAY_QUEST_RESOURCE",
            "available": false,
            "reason": "当前位置没有对应任务行动",
            "actionTypeText": "支付任务资源",
            "reasonText": "当前位置没有对应任务行动"
          },
          {
            "actionType": "PLAY_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "打出道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "QUEST_FULL_SOCIAL_CHECK",
            "available": false,
            "reason": "当前位置没有对应任务行动",
            "actionTypeText": "满社交任务判定",
            "reasonText": "当前位置没有对应任务行动"
          },
          {
            "actionType": "QUEST_SOCIAL_CHECK",
            "available": true,
            "reason": null,
            "actionTypeText": "任务判定",
            "reasonText": null
          },
          {
            "actionType": "RECRUIT_PARTNER",
            "available": false,
            "reason": "没有待领候选",
            "actionTypeText": "招募伙伴",
            "reasonText": "没有待领候选"
          },
          {
            "actionType": "RECRUIT_PARTNER_FROM_OFFER",
            "available": false,
            "reason": "没有待领候选",
            "actionTypeText": "从候选中招募伙伴",
            "reasonText": "没有待领候选"
          },
          {
            "actionType": "REFRESH_QUEST_OFFERS",
            "available": false,
            "reason": "请先到任务板",
            "actionTypeText": "刷新公共任务",
            "reasonText": "请先到任务板"
          },
          {
            "actionType": "RESOLVE_TURN_START_EFFECT",
            "available": false,
            "reason": "没有待领候选",
            "actionTypeText": "处理回合开始效果",
            "reasonText": "没有待领候选"
          },
          {
            "actionType": "SHOP_BUY_ITEM",
            "available": false,
            "reason": "请先到商店",
            "actionTypeText": "购买商店道具",
            "reasonText": "请先到商店"
          },
          {
            "actionType": "SHOP_REFRESH",
            "available": false,
            "reason": "请先到商店",
            "actionTypeText": "刷新商店",
            "reasonText": "请先到商店"
          },
          {
            "actionType": "SHOP_SELL_ITEM",
            "available": false,
            "reason": "请先到商店",
            "actionTypeText": "出售道具",
            "reasonText": "请先到商店"
          },
          {
            "actionType": "SUBMIT_QUEST",
            "available": false,
            "reason": "没有当前可提交的已达成任务",
            "actionTypeText": "提交任务结算",
            "reasonText": "没有当前可提交的已达成任务"
          },
          {
            "actionType": "SUBMIT_QUEST_ITEM",
            "available": false,
            "reason": "当前位置没有对应任务行动",
            "actionTypeText": "提交任务道具",
            "reasonText": "当前位置没有对应任务行动"
          },
          {
            "actionType": "UNEQUIP_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "收回装备",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "USE_CHARACTER_SKILL",
            "available": true,
            "reason": null,
            "actionTypeText": "使用角色技能",
            "reasonText": null
          },
          {
            "actionType": "USE_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "使用道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "USE_RAILWAY",
            "available": false,
            "reason": "当前位置没有合法铁路目标",
            "actionTypeText": "使用铁路",
            "reasonText": "当前位置没有合法铁路目标"
          },
          {
            "actionType": "WORK",
            "available": false,
            "reason": "当前位置不是打工点",
            "actionTypeText": "打工",
            "reasonText": "当前位置不是打工点"
          }
        ],
        "pendingCheck": null,
        "finalResult": null
      },
      "gameStatusText": "游戏中"
    },
    "playerFacingMessage": "任务判定失败，可在满足原费用时重试。",
    "idempotentReplay": false,
    "deckDraws": [],
    "logs": [
      "任务判定失败，可在满足原费用时重试。"
    ],
    "pendingRewardsCreated": []
  },
  "errorCode": null,
  "msg": "success"
}
```

## WORK最终确认

workResult展示本次实际收入，不能用余额替代。

原始证据路径：`$.samples["confirm.WORK"].response`。

请求：`POST /api/v1/games/1/checks/6/confirm`。

实际请求体：

```json
{
  "stateVersion": 32,
  "requestId": "50cb5061-4f6a-4fb4-9cd6-ae32c5b0721a",
  "authorizationRound": 0
}
```

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "pendingCheck": {
      "attemptNo": 1,
      "attributeType": "MAGIC",
      "attributeValue": 2,
      "authorizationRound": 0,
      "businessSourceId": 90000101,
      "businessType": "WORK",
      "canConfirm": false,
      "canDraw": false,
      "canReroll": false,
      "cancellationReason": null,
      "checkId": 6,
      "confirmUnavailableReason": "CHECK_FINALIZED",
      "currentRoll": {
        "authorizationRound": 0,
        "rawDice": 1,
        "effectiveDice": 1,
        "fixedEffectSource": null,
        "fixedEffectId": null,
        "generatedAt": "2026-11-27T19:45:39.359084600",
        "origin": "PLAYER"
      },
      "diceProtocol": "SERVER_DICE_V1",
      "diceState": "COMPLETED",
      "difficulty": 8,
      "drawUnavailableReason": "CHECK_FINALIZED",
      "expiresAt": "2026-11-27T19:47:39",
      "fallbackUsed": false,
      "gameId": 1,
      "modifier": 0,
      "nextRerollSocialCost": 0,
      "pendingFixedDice": 6,
      "personalTurnNo": 6,
      "playerId": 1,
      "preparation": {
        "rule": {
          "id": 90000101,
          "cell_id": 90000104,
          "required_cell_tag": null,
          "attribute_type": "ANY",
          "difficulty": 8,
          "social_cost": 2,
          "reward_coins": 2,
          "created_at": "2026-11-27T19:44:56.143299",
          "updated_at": "2026-11-27T19:44:56.143299"
        },
        "businessType": "WORK",
        "sourceId": 90000101,
        "cellId": 90000104,
        "socialCost": 2,
        "operationId": "ef1b6b76-6445-4858-8475-4f7e43814e39",
        "diceProtocol": "SERVER_DICE_V1",
        "serverDice": {
          "rolls": [
            {
              "authorizationRound": 0,
              "rawDice": 1,
              "effectiveDice": 1,
              "fixedEffectSource": null,
              "fixedEffectId": null,
              "generatedAt": "2026-11-27T19:45:39.359084600",
              "origin": "PLAYER"
            }
          ],
          "phase": "COMPLETED",
          "current": {
            "authorizationRound": 0,
            "rawDice": 1,
            "effectiveDice": 1,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:39.359084600",
            "origin": "PLAYER"
          }
        }
      },
      "questId": null,
      "questResolution": null,
      "remainingSocial": 0,
      "rerollChain": {
        "personalTurnNo": 6,
        "claimed": false,
        "checkId": null,
        "status": "UNCLAIMED",
        "freeUsed": false,
        "paidUsed": false
      },
      "rerollUnavailableReason": "CHECK_FINALIZED",
      "rollType": "INITIAL",
      "settlementOperationId": "50cb5061-4f6a-4fb4-9cd6-ae32c5b0721a",
      "socialCost": 2,
      "stateVersion": 33,
      "status": "COMPLETED"
    },
    "submittedDice": 1,
    "effectiveDice": 1,
    "checkResult": {
      "dice": 1,
      "attributeType": "MAGIC",
      "attributeValue": 2,
      "modifier": 0,
      "finalValue": 3,
      "difficulty": 8,
      "success": false,
      "attributeTypeText": "魔法"
    },
    "questUpdates": [],
    "playerViewState": {
      "gameId": 1,
      "mapConfigId": 900001,
      "gameStatus": "RUNNING",
      "currentRound": 6,
      "currentTurnUserId": 1,
      "currentTurnSeq": 11,
      "stateVersion": 33,
      "winnerUserId": null,
      "players": [
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_HONG_FANG_SET_DICE_6",
          "characterSkillName": "神之一手",
          "characterSkillText": "将骰子点数变为6（一局一次）",
          "coins": 0,
          "currentCellCode": "V24",
          "currentCellId": 90000104,
          "currentCellName": "天气工厂",
          "currentCellNameText": "天气工厂",
          "currentSocialPoints": 0,
          "currentSpeedPoints": 2,
          "effectiveAttributes": {
            "strength": 3,
            "speed": 2,
            "social": 2,
            "charm": 3,
            "magic": 2,
            "mind": 2
          },
          "equivalentPrestige": 5,
          "initialCharacterCode": "INITIAL_HONG_FANG",
          "initialCharacterId": 105,
          "initialCharacterName": "红方",
          "initialCharacterTitle": "赌徒",
          "isConnected": 1,
          "nickname": "服务端骰甲",
          "playerId": 1,
          "prestige": 5,
          "turnOrder": 1,
          "userId": 1
        },
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_YE_LING_EXTRA_TURN_PENDING",
          "characterSkillName": "通宵",
          "characterSkillText": "获得一个额外回合（一局一次）",
          "coins": 0,
          "currentCellCode": "V21",
          "currentCellId": 90000101,
          "currentCellName": "市政厅",
          "currentCellNameText": "市政厅",
          "currentSocialPoints": 2,
          "currentSpeedPoints": 3,
          "effectiveAttributes": {
            "strength": 2,
            "speed": 3,
            "social": 2,
            "charm": 2,
            "magic": 3,
            "mind": 2
          },
          "equivalentPrestige": 0,
          "initialCharacterCode": "INITIAL_YE_LING",
          "initialCharacterId": 109,
          "initialCharacterName": "夜灵",
          "initialCharacterTitle": "夜骐",
          "isConnected": 1,
          "nickname": "服务端骰乙",
          "playerId": 2,
          "prestige": 0,
          "turnOrder": 2,
          "userId": 2
        }
      ],
      "engineState": {
        "engineVersion": "EVENT_V2",
        "batchId": "CORE_9_PUBLIC_SHOP",
        "connectionPolicy": {
          "heartbeatSeconds": 5,
          "reconnectWaitSeconds": 10,
          "initialGraceSeconds": 45,
          "timeoutSeconds": 15
        },
        "movementRulesVersion": 2,
        "questSubmissionVersion": 1,
        "partnerRecruitmentVersion": 1,
        "serverDiceVersion": 1,
        "phase": "MIDDLE",
        "phaseCursor": 0,
        "personalTurnNo": 6,
        "isExtraTurn": false,
        "pausedReason": null,
        "currentPlayerId": 1,
        "personalTurns": [
          {
            "personalTurnNo": 6,
            "playerId": 1
          },
          {
            "personalTurnNo": 5,
            "playerId": 2
          }
        ],
        "publicShop": {
          "cellId": null,
          "cellName": "公共商店",
          "refreshSocialCost": 2,
          "shelfSize": 3,
          "items": [
            {
              "shelfSlotId": 1,
              "itemId": 1017,
              "itemName": "药剂",
              "itemType": "CONSUMABLE",
              "itemCategory": "法器",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "使用后你的团队所有面板数值+1持续两回合",
              "itemTag": null,
              "itemTypeText": "消耗品"
            },
            {
              "shelfSlotId": 2,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            },
            {
              "shelfSlotId": 3,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            }
          ],
          "reservedItems": [],
          "cellNameText": "公共商店",
          "inventoryGameId": 1,
          "inventoryScope": "GAME",
          "stateVersion": 33
        },
        "shops": [
          {
            "cellId": null,
            "cellName": "公共商店",
            "refreshSocialCost": 2,
            "shelfSize": 3,
            "items": [
              {
                "shelfSlotId": 1,
                "itemId": 1017,
                "itemName": "药剂",
                "itemType": "CONSUMABLE",
                "itemCategory": "法器",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "使用后你的团队所有面板数值+1持续两回合",
                "itemTag": null,
                "itemTypeText": "消耗品"
              },
              {
                "shelfSlotId": 2,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              },
              {
                "shelfSlotId": 3,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              }
            ],
            "reservedItems": [],
            "cellNameText": "公共商店",
            "inventoryGameId": 1,
            "inventoryScope": "GAME",
            "stateVersion": 33
          }
        ],
        "shopAccessPoints": [
          {
            "cellId": 90000102,
            "cellNameText": "水晶集市",
            "cellName": "水晶集市"
          },
          {
            "cellId": 90000114,
            "cellNameText": "小马谷商店",
            "cellName": "小马谷商店"
          }
        ],
        "pendingReward": null,
        "availableActions": [
          {
            "actionType": "ABANDON_QUEST",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "放弃任务",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "ACCEPT_QUEST",
            "available": false,
            "reason": "请先到任务板",
            "actionTypeText": "接取任务",
            "reasonText": "请先到任务板"
          },
          {
            "actionType": "DISCARD_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "弃置道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "DISMISS_PARTNER",
            "available": false,
            "reason": "没有可遣散的伙伴",
            "actionTypeText": "遣散伙伴",
            "reasonText": "没有可遣散的伙伴"
          },
          {
            "actionType": "DRAW_PARTNER_OFFER",
            "available": false,
            "reason": "请先到招募点",
            "actionTypeText": "翻开伙伴候选",
            "reasonText": "请先到招募点"
          },
          {
            "actionType": "END_TURN",
            "available": true,
            "reason": null,
            "actionTypeText": "结束回合",
            "reasonText": null
          },
          {
            "actionType": "EQUIP_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "装备道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "MOVE_ONE_STEP",
            "available": true,
            "reason": null,
            "actionTypeText": "移动",
            "reasonText": null
          },
          {
            "actionType": "PAY_QUEST_RESOURCE",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "支付任务资源",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "PLAY_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "打出道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "QUEST_FULL_SOCIAL_CHECK",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "满社交任务判定",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "QUEST_SOCIAL_CHECK",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "任务判定",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "RECRUIT_PARTNER",
            "available": false,
            "reason": "没有待领候选",
            "actionTypeText": "招募伙伴",
            "reasonText": "没有待领候选"
          },
          {
            "actionType": "RECRUIT_PARTNER_FROM_OFFER",
            "available": false,
            "reason": "没有待领候选",
            "actionTypeText": "从候选中招募伙伴",
            "reasonText": "没有待领候选"
          },
          {
            "actionType": "REFRESH_QUEST_OFFERS",
            "available": false,
            "reason": "请先到任务板",
            "actionTypeText": "刷新公共任务",
            "reasonText": "请先到任务板"
          },
          {
            "actionType": "RESOLVE_TURN_START_EFFECT",
            "available": false,
            "reason": "没有待领候选",
            "actionTypeText": "处理回合开始效果",
            "reasonText": "没有待领候选"
          },
          {
            "actionType": "SHOP_BUY_ITEM",
            "available": false,
            "reason": "请先到商店",
            "actionTypeText": "购买商店道具",
            "reasonText": "请先到商店"
          },
          {
            "actionType": "SHOP_REFRESH",
            "available": false,
            "reason": "请先到商店",
            "actionTypeText": "刷新商店",
            "reasonText": "请先到商店"
          },
          {
            "actionType": "SHOP_SELL_ITEM",
            "available": false,
            "reason": "请先到商店",
            "actionTypeText": "出售道具",
            "reasonText": "请先到商店"
          },
          {
            "actionType": "SUBMIT_QUEST",
            "available": false,
            "reason": "没有当前可提交的已达成任务",
            "actionTypeText": "提交任务结算",
            "reasonText": "没有当前可提交的已达成任务"
          },
          {
            "actionType": "SUBMIT_QUEST_ITEM",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "提交任务道具",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "UNEQUIP_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "收回装备",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "USE_CHARACTER_SKILL",
            "available": false,
            "reason": "没有尚未使用的主动角色技能",
            "actionTypeText": "使用角色技能",
            "reasonText": "没有尚未使用的主动角色技能"
          },
          {
            "actionType": "USE_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "使用道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "USE_RAILWAY",
            "available": false,
            "reason": "当前位置没有合法铁路目标",
            "actionTypeText": "使用铁路",
            "reasonText": "当前位置没有合法铁路目标"
          },
          {
            "actionType": "WORK",
            "available": false,
            "reason": "打工所需社交点不足",
            "actionTypeText": "打工",
            "reasonText": "打工所需社交点不足"
          }
        ],
        "pendingCheck": null,
        "finalResult": null
      },
      "gameStatusText": "游戏中"
    },
    "playerFacingMessage": "打工判定失败，没有打工收入。",
    "idempotentReplay": false,
    "deckDraws": [],
    "logs": [
      "打工判定失败，没有打工收入。"
    ],
    "pendingRewardsCreated": [],
    "workResult": {
      "socialCost": 2,
      "remainingSocial": 0,
      "rewardCoins": 0,
      "coinsAfter": 0,
      "checkLog": {
        "dice": 1,
        "attributeType": "MAGIC",
        "attributeValue": 2,
        "modifier": 0,
        "finalValue": 3,
        "difficulty": 8,
        "success": false,
        "attributeTypeText": "魔法"
      },
      "forceEndTurn": false
    }
  },
  "errorCode": null,
  "msg": "success"
}
```

## PARTNER_RECRUIT最终确认

最终结构及实际候选队列，仍待玩家选择，不自动招募。

原始证据路径：`$.samples["confirm.PARTNER_RECRUIT"].response`。

请求：`POST /api/v1/games/1/checks/7/confirm`。

实际请求体：

```json
{
  "stateVersion": 37,
  "requestId": "6644c08e-d96a-4f5d-8e78-6dcf2107ec29",
  "authorizationRound": 0
}
```

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "pendingCheck": {
      "attemptNo": 1,
      "attributeType": "SOCIAL",
      "attributeValue": 2,
      "authorizationRound": 0,
      "businessSourceId": 90000103,
      "businessType": "PARTNER_RECRUIT",
      "canConfirm": false,
      "canDraw": false,
      "canReroll": false,
      "cancellationReason": null,
      "checkId": 7,
      "confirmUnavailableReason": "CHECK_FINALIZED",
      "currentRoll": {
        "authorizationRound": 0,
        "rawDice": 2,
        "effectiveDice": 6,
        "fixedEffectSource": "PREPARED_OVERRIDE",
        "fixedEffectId": null,
        "generatedAt": "2026-11-27T19:45:42.223437800",
        "origin": "PLAYER"
      },
      "diceProtocol": "SERVER_DICE_V1",
      "diceState": "COMPLETED",
      "difficulty": 0,
      "drawUnavailableReason": "CHECK_FINALIZED",
      "expiresAt": "2026-11-27T19:47:42",
      "fallbackUsed": false,
      "fixedDice": 6,
      "gameId": 1,
      "modifier": 0,
      "nextRerollSocialCost": 0,
      "personalTurnNo": 7,
      "playerId": 1,
      "preparation": {
        "bands": [
          4,
          6,
          8
        ],
        "counts": [
          1,
          2,
          3,
          4
        ],
        "businessType": "PARTNER_RECRUIT",
        "sourceId": 90000103,
        "cellId": 90000103,
        "socialCost": 2,
        "operationId": "ac23eae8-4cf2-4323-a22c-e38b99b019c9",
        "diceProtocol": "SERVER_DICE_V1",
        "serverDice": {
          "rolls": [
            {
              "authorizationRound": 0,
              "rawDice": 2,
              "effectiveDice": 6,
              "fixedEffectSource": "PREPARED_OVERRIDE",
              "fixedEffectId": null,
              "generatedAt": "2026-11-27T19:45:42.223437800",
              "origin": "PLAYER"
            }
          ],
          "phase": "COMPLETED",
          "current": {
            "authorizationRound": 0,
            "rawDice": 2,
            "effectiveDice": 6,
            "fixedEffectSource": "PREPARED_OVERRIDE",
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:42.223437800",
            "origin": "PLAYER"
          }
        }
      },
      "questId": null,
      "questResolution": null,
      "remainingSocial": 0,
      "rerollChain": {
        "personalTurnNo": 7,
        "claimed": false,
        "checkId": null,
        "status": "UNCLAIMED",
        "freeUsed": false,
        "paidUsed": false
      },
      "rerollUnavailableReason": "CHECK_FINALIZED",
      "rollType": "INITIAL",
      "settlementOperationId": "6644c08e-d96a-4f5d-8e78-6dcf2107ec29",
      "socialCost": 2,
      "stateVersion": 38,
      "status": "COMPLETED"
    },
    "submittedDice": 2,
    "effectiveDice": 6,
    "checkResult": {
      "dice": 6,
      "attributeType": "SOCIAL",
      "attributeValue": 2,
      "modifier": 0,
      "finalValue": 8,
      "difficulty": 0,
      "success": true,
      "attributeTypeText": "社交"
    },
    "questUpdates": [],
    "playerViewState": {
      "gameId": 1,
      "mapConfigId": 900001,
      "gameStatus": "RUNNING",
      "currentRound": 7,
      "currentTurnUserId": 1,
      "currentTurnSeq": 13,
      "stateVersion": 38,
      "winnerUserId": null,
      "players": [
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_HONG_FANG_SET_DICE_6",
          "characterSkillName": "神之一手",
          "characterSkillText": "将骰子点数变为6（一局一次）",
          "coins": 0,
          "currentCellCode": "V23",
          "currentCellId": 90000103,
          "currentCellName": "伙伴招募处",
          "currentCellNameText": "伙伴招募处",
          "currentSocialPoints": 0,
          "currentSpeedPoints": 2,
          "effectiveAttributes": {
            "strength": 3,
            "speed": 2,
            "social": 2,
            "charm": 3,
            "magic": 2,
            "mind": 2
          },
          "equivalentPrestige": 5,
          "initialCharacterCode": "INITIAL_HONG_FANG",
          "initialCharacterId": 105,
          "initialCharacterName": "红方",
          "initialCharacterTitle": "赌徒",
          "isConnected": 1,
          "nickname": "服务端骰甲",
          "playerId": 1,
          "prestige": 5,
          "turnOrder": 1,
          "userId": 1
        },
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_YE_LING_EXTRA_TURN_PENDING",
          "characterSkillName": "通宵",
          "characterSkillText": "获得一个额外回合（一局一次）",
          "coins": 0,
          "currentCellCode": "V21",
          "currentCellId": 90000101,
          "currentCellName": "市政厅",
          "currentCellNameText": "市政厅",
          "currentSocialPoints": 2,
          "currentSpeedPoints": 3,
          "effectiveAttributes": {
            "strength": 2,
            "speed": 3,
            "social": 2,
            "charm": 2,
            "magic": 3,
            "mind": 2
          },
          "equivalentPrestige": 0,
          "initialCharacterCode": "INITIAL_YE_LING",
          "initialCharacterId": 109,
          "initialCharacterName": "夜灵",
          "initialCharacterTitle": "夜骐",
          "isConnected": 1,
          "nickname": "服务端骰乙",
          "playerId": 2,
          "prestige": 0,
          "turnOrder": 2,
          "userId": 2
        }
      ],
      "engineState": {
        "engineVersion": "EVENT_V2",
        "batchId": "CORE_9_PUBLIC_SHOP",
        "connectionPolicy": {
          "heartbeatSeconds": 5,
          "reconnectWaitSeconds": 10,
          "initialGraceSeconds": 45,
          "timeoutSeconds": 15
        },
        "movementRulesVersion": 2,
        "questSubmissionVersion": 1,
        "partnerRecruitmentVersion": 1,
        "serverDiceVersion": 1,
        "phase": "MIDDLE",
        "phaseCursor": 0,
        "personalTurnNo": 7,
        "isExtraTurn": false,
        "pausedReason": null,
        "currentPlayerId": 1,
        "personalTurns": [
          {
            "personalTurnNo": 7,
            "playerId": 1
          },
          {
            "personalTurnNo": 6,
            "playerId": 2
          }
        ],
        "publicShop": {
          "cellId": null,
          "cellName": "公共商店",
          "refreshSocialCost": 2,
          "shelfSize": 3,
          "items": [
            {
              "shelfSlotId": 1,
              "itemId": 1017,
              "itemName": "药剂",
              "itemType": "CONSUMABLE",
              "itemCategory": "法器",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "使用后你的团队所有面板数值+1持续两回合",
              "itemTag": null,
              "itemTypeText": "消耗品"
            },
            {
              "shelfSlotId": 2,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            },
            {
              "shelfSlotId": 3,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            }
          ],
          "reservedItems": [],
          "cellNameText": "公共商店",
          "inventoryGameId": 1,
          "inventoryScope": "GAME",
          "stateVersion": 38
        },
        "shops": [
          {
            "cellId": null,
            "cellName": "公共商店",
            "refreshSocialCost": 2,
            "shelfSize": 3,
            "items": [
              {
                "shelfSlotId": 1,
                "itemId": 1017,
                "itemName": "药剂",
                "itemType": "CONSUMABLE",
                "itemCategory": "法器",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "使用后你的团队所有面板数值+1持续两回合",
                "itemTag": null,
                "itemTypeText": "消耗品"
              },
              {
                "shelfSlotId": 2,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              },
              {
                "shelfSlotId": 3,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              }
            ],
            "reservedItems": [],
            "cellNameText": "公共商店",
            "inventoryGameId": 1,
            "inventoryScope": "GAME",
            "stateVersion": 38
          }
        ],
        "shopAccessPoints": [
          {
            "cellId": 90000102,
            "cellNameText": "水晶集市",
            "cellName": "水晶集市"
          },
          {
            "cellId": 90000114,
            "cellNameText": "小马谷商店",
            "cellName": "小马谷商店"
          }
        ],
        "pendingReward": {
          "rewardId": 2,
          "playerId": 1,
          "kind": "PARTNER",
          "sourceType": "PARTNER_RECRUIT",
          "drawResult": {
            "drawBatchId": "c5f71241-1901-4fba-84f9-ebfcd9d7c47e",
            "deckType": "PARTNER",
            "source": "PARTNER_RECRUIT",
            "requestedCount": 3,
            "actualCount": 3,
            "shortage": false,
            "shortageCode": null,
            "message": null
          },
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
              "offerId": 1,
              "cardId": 6,
              "partnerId": 45,
              "canExecute": true,
              "executeUnavailableReason": null,
              "capacitySatisfied": true,
              "configuration": {
                "id": 45,
                "partner_code": "SWEETIE_BELLE",
                "partner_name": "甜贝儿",
                "partner_type": "NORMAL",
                "source_deck": "NORMAL",
                "description": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次） | 可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                "sort_order": 32,
                "attr_strength": "-",
                "attr_speed": "-",
                "attr_magic": "3",
                "attr_charm": "5",
                "attr_mind": "4",
                "attr_social": "-",
                "recruit_condition": "花费4声望或花费一个蝴蝶结",
                "skill_one": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次）",
                "skill_two": null,
                "bond_skill": "可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                "enabled": 1,
                "created_at": "2026-06-10T08:26:01",
                "updated_at": "2026-06-10T08:26:01"
              },
              "attributes": {
                "partner_id": 45,
                "attr_strength": "-",
                "attr_speed": "-",
                "attr_magic": "3",
                "attr_charm": "5",
                "attr_mind": "4",
                "attr_social": "-",
                "created_at": "2026-06-11T10:06:26",
                "updated_at": "2026-06-11T10:06:26"
              },
              "skills": [
                {
                  "id": 19916,
                  "partner_id": 45,
                  "skill_type": "NORMAL",
                  "skill_slot": 1,
                  "skill_text": "“帮助”：你的回合时，在你投骰子后可重投一次，之后花费1社交点可再次重投一次（一回合一次）",
                  "effect_id": "SWEETIE_BELLE_ACTIVE_REROLL_CHAIN",
                  "effect_config": null,
                  "trigger_timing": "BEFORE_FINAL_CONFIRMATION",
                  "enabled": 1,
                  "sort_order": 1,
                  "created_at": "2026-07-19T18:28:16",
                  "updated_at": "2026-07-19T18:28:16",
                  "source_effect_id": "SWEETIE_BELLE_FREE_REROLL_ON_FAILED_CHECK",
                  "source_trigger_timing": "CHECK_REROLL_ON_FAIL",
                  "rules": {
                    "paidRerolls": 1,
                    "chainPerPersonalTurn": 1,
                    "paidSocialCost": 1,
                    "freeRerolls": 1,
                    "successRestriction": false,
                    "timeoutSeconds": 120
                  }
                },
                {
                  "id": 19958,
                  "partner_id": 45,
                  "skill_type": "BOND",
                  "skill_slot": 1,
                  "skill_text": "可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                  "effect_id": "BOND_CMC_GAIN_PRESTIGE_8",
                  "effect_config": null,
                  "trigger_timing": "BOND_ON_ACTIVE",
                  "enabled": 1,
                  "sort_order": 10,
                  "created_at": "2026-07-19T18:28:16",
                  "updated_at": "2026-07-19T18:28:16",
                  "required_partners": [
                    "APPLE_BLOOM",
                    "SCOOTALOO",
                    "SWEETIE_BELLE"
                  ],
                  "reward_prestige": 8,
                  "runtime_enabled": false,
                  "unavailable_reason": "DEPENDENCY_NOT_ADMITTED"
                }
              ],
              "recruitConditions": [
                {
                  "id": 20009,
                  "partner_id": 45,
                  "condition_type": "DEFAULT_PRESTIGE",
                  "cost_prestige": 4,
                  "cost_coins": null,
                  "cost_social": null,
                  "required_item_id": null,
                  "required_item_category": null,
                  "required_item_quantity": 0,
                  "consume_item": 0,
                  "attribute_type": null,
                  "required_attribute_value": null,
                  "history_event_type": null,
                  "target_cell_name_contains": null,
                  "target_cell_tag": null,
                  "check_attribute_type": null,
                  "check_difficulty": null,
                  "enabled": 1,
                  "sort_order": 1,
                  "created_at": "2026-07-19T18:28:16",
                  "updated_at": "2026-07-19T18:28:16",
                  "conditionIndex": 1,
                  "method": "DEFAULT_PRESTIGE",
                  "conditionSatisfied": true,
                  "requiresOrganization": false,
                  "canExecute": true,
                  "unavailableReasonCode": null,
                  "unavailableReason": null,
                  "cost": {
                    "prestige": 4,
                    "coins": 0,
                    "social": 0,
                    "itemQuantity": 0
                  },
                  "displayText": "4 声望",
                  "requirements": {
                    "lowestEquivalentPrestige": false,
                    "item": null
                  },
                  "eligibleItems": [],
                  "ineligibleItems": []
                },
                {
                  "id": 20072,
                  "partner_id": 45,
                  "condition_type": "ITEM_SPEND",
                  "cost_prestige": null,
                  "cost_coins": null,
                  "cost_social": null,
                  "required_item_id": 1028,
                  "required_item_category": null,
                  "required_item_quantity": 1,
                  "consume_item": 1,
                  "attribute_type": null,
                  "required_attribute_value": null,
                  "history_event_type": null,
                  "target_cell_name_contains": null,
                  "target_cell_tag": null,
                  "check_attribute_type": null,
                  "check_difficulty": null,
                  "enabled": 1,
                  "sort_order": 2,
                  "created_at": "2026-07-19T18:28:16",
                  "updated_at": "2026-07-19T18:28:16",
                  "runtime_enabled": false,
                  "unavailable_reason": "DEPENDENCY_NOT_ADMITTED",
                  "conditionIndex": 2,
                  "method": "ITEM_SPEND",
                  "conditionSatisfied": false,
                  "requiresOrganization": false,
                  "canExecute": false,
                  "unavailableReasonCode": "DEPENDENCY_NOT_ADMITTED",
                  "unavailableReason": "该招募方式的依赖尚未开放",
                  "cost": {
                    "prestige": 0,
                    "coins": 0,
                    "social": 0,
                    "itemQuantity": 0
                  },
                  "displayText": "消耗 1 件蝴蝶结",
                  "requirements": {
                    "lowestEquivalentPrestige": false,
                    "item": {
                      "itemId": 1028,
                      "itemCategory": null,
                      "quantity": 1,
                      "consumed": true
                    }
                  },
                  "eligibleItems": [],
                  "ineligibleItems": []
                }
              ]
            },
            {
              "offerId": 1,
              "cardId": 5,
              "partnerId": 44,
              "canExecute": true,
              "executeUnavailableReason": null,
              "capacitySatisfied": true,
              "configuration": {
                "id": 44,
                "partner_code": "SCOOTALOO",
                "partner_name": "飞板璐",
                "partner_type": "NORMAL",
                "source_deck": "NORMAL",
                "description": "永不停歇：若你上回合没有使用行动点，则下回合团队速度+3；若上回合你没有使用社交点，则下回合团队社交+3（不可叠加） | 可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                "sort_order": 31,
                "attr_strength": "3",
                "attr_speed": "3",
                "attr_magic": "-",
                "attr_charm": "-",
                "attr_mind": null,
                "attr_social": "3",
                "recruit_condition": "花费4声望或花费一个滑板",
                "skill_one": "永不停歇：若你上回合没有使用行动点，则下回合团队速度+3；若上回合你没有使用社交点，则下回合团队社交+3（不可叠加）",
                "skill_two": null,
                "bond_skill": "可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                "enabled": 1,
                "created_at": "2026-06-10T08:26:01",
                "updated_at": "2026-06-10T08:26:01"
              },
              "attributes": {
                "partner_id": 44,
                "attr_strength": "3",
                "attr_speed": "3",
                "attr_magic": "-",
                "attr_charm": "-",
                "attr_mind": null,
                "attr_social": "3",
                "created_at": "2026-06-11T10:06:26",
                "updated_at": "2026-06-11T10:06:26"
              },
              "skills": [
                {
                  "id": 19915,
                  "partner_id": 44,
                  "skill_type": "NORMAL",
                  "skill_slot": 1,
                  "skill_text": "永不停歇：若你上回合没有使用行动点，则下回合团队速度+3；若上回合你没有使用社交点，则下回合团队社交+3（不可叠加）",
                  "effect_id": "SCOOTALOO_UNUSED_RESOURCE_NEXT_TURN_BONUS",
                  "effect_config": null,
                  "trigger_timing": "TURN_END",
                  "enabled": 1,
                  "sort_order": 1,
                  "created_at": "2026-07-19T18:28:16",
                  "updated_at": "2026-07-19T18:28:16"
                },
                {
                  "id": 19957,
                  "partner_id": 44,
                  "skill_type": "BOND",
                  "skill_slot": 1,
                  "skill_text": "可爱军团：若你同时拥有可爱军团，则立即获得8点声望",
                  "effect_id": "BOND_CMC_GAIN_PRESTIGE_8",
                  "effect_config": null,
                  "trigger_timing": "BOND_ON_ACTIVE",
                  "enabled": 1,
                  "sort_order": 10,
                  "created_at": "2026-07-19T18:28:16",
                  "updated_at": "2026-07-19T18:28:16",
                  "runtime_enabled": false
                }
              ],
              "recruitConditions": [
                {
                  "id": 20008,
                  "partner_id": 44,
                  "condition_type": "DEFAULT_PRESTIGE",
                  "cost_prestige": 4,
                  "cost_coins": null,
                  "cost_social": null,
                  "required_item_id": null,
                  "required_item_category": null,
                  "required_item_quantity": 0,
                  "consume_item": 0,
                  "attribute_type": null,
                  "required_attribute_value": null,
                  "history_event_type": null,
                  "target_cell_name_contains": null,
                  "target_cell_tag": null,
                  "check_attribute_type": null,
                  "check_difficulty": null,
                  "enabled": 1,
                  "sort_order": 1,
                  "created_at": "2026-07-19T18:28:16",
                  "updated_at": "2026-07-19T18:28:16",
                  "conditionIndex": 1,
                  "method": "DEFAULT_PRESTIGE",
                  "conditionSatisfied": true,
                  "requiresOrganization": false,
                  "canExecute": true,
                  "unavailableReasonCode": null,
                  "unavailableReason": null,
                  "cost": {
                    "prestige": 4,
                    "coins": 0,
                    "social": 0,
                    "itemQuantity": 0
                  },
                  "displayText": "4 声望",
                  "requirements": {
                    "lowestEquivalentPrestige": false,
                    "item": null
                  },
                  "eligibleItems": [],
                  "ineligibleItems": []
                },
                {
                  "id": 20071,
                  "partner_id": 44,
                  "condition_type": "ITEM_SPEND",
                  "cost_prestige": null,
                  "cost_coins": null,
                  "cost_social": null,
                  "required_item_id": 1014,
                  "required_item_category": null,
                  "required_item_quantity": 1,
                  "consume_item": 1,
                  "attribute_type": null,
                  "required_attribute_value": null,
                  "history_event_type": null,
                  "target_cell_name_contains": null,
                  "target_cell_tag": null,
                  "check_attribute_type": null,
                  "check_difficulty": null,
                  "enabled": 1,
                  "sort_order": 2,
                  "created_at": "2026-07-19T18:28:16",
                  "updated_at": "2026-07-19T18:28:16",
                  "runtime_enabled": false,
                  "unavailable_reason": "DEPENDENCY_NOT_ADMITTED",
                  "conditionIndex": 2,
                  "method": "ITEM_SPEND",
                  "conditionSatisfied": false,
                  "requiresOrganization": false,
                  "canExecute": false,
                  "unavailableReasonCode": "DEPENDENCY_NOT_ADMITTED",
                  "unavailableReason": "该招募方式的依赖尚未开放",
                  "cost": {
                    "prestige": 0,
                    "coins": 0,
                    "social": 0,
                    "itemQuantity": 0
                  },
                  "displayText": "消耗 1 件滑板",
                  "requirements": {
                    "lowestEquivalentPrestige": false,
                    "item": {
                      "itemId": 1014,
                      "itemCategory": null,
                      "quantity": 1,
                      "consumed": true
                    }
                  },
                  "eligibleItems": [],
                  "ineligibleItems": []
                }
              ]
            },
            {
              "offerId": 1,
              "cardId": 3,
              "partnerId": 36,
              "canExecute": true,
              "executeUnavailableReason": null,
              "capacitySatisfied": true,
              "configuration": {
                "id": 36,
                "partner_code": "CHEESE_SANDWICH",
                "partner_name": "起司派",
                "partner_type": "NORMAL",
                "source_deck": "NORMAL",
                "description": "派对策划师：你招募伙伴时，花费的声望-1 | 派对争锋：若你拥有萍琪派，则你招募伙伴时，花费的声望再-1",
                "sort_order": 23,
                "attr_strength": "-",
                "attr_speed": "3",
                "attr_magic": "-",
                "attr_charm": "-",
                "attr_mind": "-",
                "attr_social": "5",
                "recruit_condition": "花费3声望或花费一个杂物",
                "skill_one": "派对策划师：你招募伙伴时，花费的声望-1",
                "skill_two": null,
                "bond_skill": "派对争锋：若你拥有萍琪派，则你招募伙伴时，花费的声望再-1",
                "enabled": 1,
                "created_at": "2026-06-10T08:26:01",
                "updated_at": "2026-06-10T08:26:01"
              },
              "attributes": {
                "partner_id": 36,
                "attr_strength": "-",
                "attr_speed": "3",
                "attr_magic": "-",
                "attr_charm": "-",
                "attr_mind": "-",
                "attr_social": "5",
                "created_at": "2026-06-11T10:06:26",
                "updated_at": "2026-06-11T10:06:26"
              },
              "skills": [
                {
                  "id": 19907,
                  "partner_id": 36,
                  "skill_type": "NORMAL",
                  "skill_slot": 1,
                  "skill_text": "派对策划师：你招募伙伴时，花费的声望-1",
                  "effect_id": "CHEESE_RECRUIT_PRESTIGE_COST_MINUS_1",
                  "effect_config": null,
                  "trigger_timing": "RECRUIT_COST",
                  "enabled": 1,
                  "sort_order": 1,
                  "created_at": "2026-07-19T18:28:16",
                  "updated_at": "2026-07-19T18:28:16"
                },
                {
                  "id": 19949,
                  "partner_id": 36,
                  "skill_type": "BOND",
                  "skill_slot": 1,
                  "skill_text": "派对争锋：若你拥有萍琪派，则你招募伙伴时，花费的声望再-1",
                  "effect_id": "BOND_CHEESE_PINKIE_RECRUIT_PRESTIGE_COST_MINUS_1",
                  "effect_config": null,
                  "trigger_timing": "RECRUIT_COST",
                  "enabled": 1,
                  "sort_order": 10,
                  "created_at": "2026-07-19T18:28:16",
                  "updated_at": "2026-07-19T18:28:16",
                  "runtime_enabled": false
                }
              ],
              "recruitConditions": [
                {
                  "id": 20000,
                  "partner_id": 36,
                  "condition_type": "DEFAULT_PRESTIGE",
                  "cost_prestige": 3,
                  "cost_coins": null,
                  "cost_social": null,
                  "required_item_id": null,
                  "required_item_category": null,
                  "required_item_quantity": 0,
                  "consume_item": 0,
                  "attribute_type": null,
                  "required_attribute_value": null,
                  "history_event_type": null,
                  "target_cell_name_contains": null,
                  "target_cell_tag": null,
                  "check_attribute_type": null,
                  "check_difficulty": null,
                  "enabled": 1,
                  "sort_order": 1,
                  "created_at": "2026-07-19T18:28:16",
                  "updated_at": "2026-07-19T18:28:16",
                  "conditionIndex": 1,
                  "method": "DEFAULT_PRESTIGE",
                  "conditionSatisfied": true,
                  "requiresOrganization": false,
                  "canExecute": true,
                  "unavailableReasonCode": null,
                  "unavailableReason": null,
                  "cost": {
                    "prestige": 3,
                    "coins": 0,
                    "social": 0,
                    "itemQuantity": 0
                  },
                  "displayText": "3 声望",
                  "requirements": {
                    "lowestEquivalentPrestige": false,
                    "item": null
                  },
                  "eligibleItems": [],
                  "ineligibleItems": []
                },
                {
                  "id": 20063,
                  "partner_id": 36,
                  "condition_type": "ITEM_CATEGORY_SPEND",
                  "cost_prestige": null,
                  "cost_coins": null,
                  "cost_social": null,
                  "required_item_id": null,
                  "required_item_category": "杂物",
                  "required_item_quantity": 1,
                  "consume_item": 1,
                  "attribute_type": null,
                  "required_attribute_value": null,
                  "history_event_type": null,
                  "target_cell_name_contains": null,
                  "target_cell_tag": null,
                  "check_attribute_type": null,
                  "check_difficulty": null,
                  "enabled": 1,
                  "sort_order": 2,
                  "created_at": "2026-07-19T18:28:16",
                  "updated_at": "2026-07-19T18:28:16",
                  "conditionIndex": 2,
                  "method": "ITEM_CATEGORY_SPEND",
                  "conditionSatisfied": false,
                  "requiresOrganization": false,
                  "canExecute": false,
                  "unavailableReasonCode": "NO_ELIGIBLE_ITEM",
                  "unavailableReason": "没有可消耗的手牌杂物",
                  "cost": {
                    "prestige": 0,
                    "coins": 0,
                    "social": 0,
                    "itemQuantity": 1
                  },
                  "displayText": "消耗 1 件杂物",
                  "requirements": {
                    "lowestEquivalentPrestige": false,
                    "item": {
                      "itemId": null,
                      "itemCategory": "杂物",
                      "quantity": 1,
                      "consumed": true
                    }
                  },
                  "eligibleItems": [],
                  "ineligibleItems": []
                }
              ]
            }
          ]
        },
        "availableActions": [
          {
            "actionType": "ABANDON_QUEST",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "放弃任务",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "ACCEPT_QUEST",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "接取任务",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "DISCARD_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "弃置道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "DISMISS_PARTNER",
            "available": false,
            "reason": "没有可遣散的伙伴",
            "actionTypeText": "遣散伙伴",
            "reasonText": "没有可遣散的伙伴"
          },
          {
            "actionType": "DRAW_PARTNER_OFFER",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "翻开伙伴候选",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "END_TURN",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "结束回合",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "EQUIP_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "装备道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "MOVE_ONE_STEP",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "移动",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "PAY_QUEST_RESOURCE",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "支付任务资源",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "PLAY_ITEM",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "打出道具",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "QUEST_FULL_SOCIAL_CHECK",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "满社交任务判定",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "QUEST_SOCIAL_CHECK",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "任务判定",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "RECRUIT_PARTNER",
            "available": true,
            "reason": null,
            "actionTypeText": "招募伙伴",
            "reasonText": null
          },
          {
            "actionType": "RECRUIT_PARTNER_FROM_OFFER",
            "available": true,
            "reason": null,
            "actionTypeText": "从候选中招募伙伴",
            "reasonText": null
          },
          {
            "actionType": "REFRESH_QUEST_OFFERS",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "刷新公共任务",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "RESOLVE_TURN_START_EFFECT",
            "available": true,
            "reason": null,
            "actionTypeText": "处理回合开始效果",
            "reasonText": null
          },
          {
            "actionType": "SHOP_BUY_ITEM",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "购买商店道具",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "SHOP_REFRESH",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "刷新商店",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "SHOP_SELL_ITEM",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "出售道具",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "SUBMIT_QUEST",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "提交任务结算",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "SUBMIT_QUEST_ITEM",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "提交任务道具",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "UNEQUIP_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "收回装备",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "USE_CHARACTER_SKILL",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "使用角色技能",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "USE_ITEM",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "使用道具",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "USE_RAILWAY",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "使用铁路",
            "reasonText": "先处理队首奖励"
          },
          {
            "actionType": "WORK",
            "available": false,
            "reason": "先处理队首奖励",
            "actionTypeText": "打工",
            "reasonText": "先处理队首奖励"
          }
        ],
        "pendingCheck": null,
        "finalResult": null
      },
      "gameStatusText": "游戏中"
    },
    "playerFacingMessage": "招募判定已完成，请处理实际抽出的伙伴候选。",
    "idempotentReplay": false,
    "deckDraws": [
      {
        "drawBatchId": "c5f71241-1901-4fba-84f9-ebfcd9d7c47e",
        "deckType": "PARTNER",
        "source": "PARTNER_RECRUIT",
        "requestedCount": 3,
        "actualCount": 3,
        "shortage": false,
        "shortageCode": null,
        "message": null
      }
    ],
    "logs": [
      "招募判定已完成，请处理实际抽出的伙伴候选。"
    ],
    "partnerOfferId": 1,
    "pendingRewardsCreated": [
      {
        "rewardId": 2,
        "kind": "PARTNER",
        "sourceType": "PARTNER_RECRUIT",
        "sourceId": 1,
        "claimCount": 1
      }
    ]
  },
  "errorCode": null,
  "msg": "success"
}
```

## FOREST_MOVE最终确认

checkResult=null，movement为权威MOVED/STAYED位移结果。

原始证据路径：`$.samples["confirm.FOREST_MOVE"].response`。

请求：`POST /api/v1/games/1/checks/8/confirm`。

实际请求体：

```json
{
  "stateVersion": 44,
  "requestId": "823fb645-117b-4475-a2e8-85c656610517",
  "authorizationRound": 1
}
```

完整HTTP响应JSON：

```json
{
  "code": 1,
  "data": {
    "pendingCheck": {
      "attemptNo": 1,
      "attributeType": null,
      "attributeValue": null,
      "authorizationRound": 1,
      "businessSourceId": 90000103,
      "businessType": "FOREST_MOVE",
      "canConfirm": false,
      "canDraw": false,
      "canReroll": false,
      "cancellationReason": null,
      "checkId": 8,
      "confirmUnavailableReason": "CHECK_FINALIZED",
      "currentRoll": {
        "authorizationRound": 1,
        "rawDice": 6,
        "effectiveDice": 6,
        "fixedEffectSource": null,
        "fixedEffectId": null,
        "generatedAt": "2026-11-27T19:45:42.757790600",
        "origin": "PLAYER"
      },
      "diceProtocol": "SERVER_DICE_V1",
      "diceState": "COMPLETED",
      "difficulty": null,
      "drawUnavailableReason": "CHECK_FINALIZED",
      "expiresAt": "2026-11-27T19:47:42",
      "fallbackUsed": false,
      "gameId": 1,
      "modifier": null,
      "nextRerollSocialCost": 1,
      "personalTurnNo": 8,
      "playerId": 1,
      "preparation": {
        "fromCellId": 90000103,
        "requestedTargetCellId": 90000101,
        "fromQ": 0,
        "fromR": 1,
        "targetQ": 0,
        "targetR": 0,
        "directionIndex": 4,
        "costSpeed": 1,
        "costCoins": 0,
        "businessType": "FOREST_MOVE",
        "sourceId": 90000103,
        "cellId": 90000103,
        "socialCost": 0,
        "operationId": "eee7c86f-b8ba-47a5-8686-97dbe7fb1078",
        "diceProtocol": "SERVER_DICE_V1",
        "serverDice": {
          "rolls": [
            {
              "authorizationRound": 0,
              "rawDice": 6,
              "effectiveDice": 6,
              "fixedEffectSource": null,
              "fixedEffectId": null,
              "generatedAt": "2026-11-27T19:45:42.686665700",
              "origin": "PLAYER"
            },
            {
              "authorizationRound": 1,
              "rawDice": 6,
              "effectiveDice": 6,
              "fixedEffectSource": null,
              "fixedEffectId": null,
              "generatedAt": "2026-11-27T19:45:42.757790600",
              "origin": "PLAYER"
            }
          ],
          "phase": "COMPLETED",
          "current": {
            "authorizationRound": 1,
            "rawDice": 6,
            "effectiveDice": 6,
            "fixedEffectSource": null,
            "fixedEffectId": null,
            "generatedAt": "2026-11-27T19:45:42.757790600",
            "origin": "PLAYER"
          }
        }
      },
      "questId": null,
      "questResolution": null,
      "remainingSocial": 2,
      "rerollChain": {
        "personalTurnNo": 8,
        "claimed": true,
        "checkId": 8,
        "status": "CLOSED",
        "freeUsed": true,
        "paidUsed": false
      },
      "rerollUnavailableReason": "CHECK_FINALIZED",
      "rollType": "INITIAL",
      "settlementOperationId": "823fb645-117b-4475-a2e8-85c656610517",
      "socialCost": 0,
      "stateVersion": 45,
      "status": "COMPLETED"
    },
    "submittedDice": 6,
    "effectiveDice": 6,
    "checkResult": null,
    "questUpdates": [],
    "playerViewState": {
      "gameId": 1,
      "mapConfigId": 900001,
      "gameStatus": "RUNNING",
      "currentRound": 8,
      "currentTurnUserId": 1,
      "currentTurnSeq": 15,
      "stateVersion": 45,
      "winnerUserId": null,
      "players": [
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_HONG_FANG_SET_DICE_6",
          "characterSkillName": "神之一手",
          "characterSkillText": "将骰子点数变为6（一局一次）",
          "coins": 0,
          "currentCellCode": "V22",
          "currentCellId": 90000102,
          "currentCellName": "水晶集市",
          "currentCellNameText": "水晶集市",
          "currentSocialPoints": 2,
          "currentSpeedPoints": 1,
          "effectiveAttributes": {
            "strength": 3,
            "speed": 2,
            "social": 2,
            "charm": 5,
            "magic": 3,
            "mind": 4
          },
          "equivalentPrestige": 5,
          "initialCharacterCode": "INITIAL_HONG_FANG",
          "initialCharacterId": 105,
          "initialCharacterName": "红方",
          "initialCharacterTitle": "赌徒",
          "isConnected": 1,
          "nickname": "服务端骰甲",
          "playerId": 1,
          "prestige": 1,
          "turnOrder": 1,
          "userId": 1
        },
        {
          "activeItemEffects": [],
          "characterSkillEffectId": "CHARACTER_YE_LING_EXTRA_TURN_PENDING",
          "characterSkillName": "通宵",
          "characterSkillText": "获得一个额外回合（一局一次）",
          "coins": 0,
          "currentCellCode": "V21",
          "currentCellId": 90000101,
          "currentCellName": "市政厅",
          "currentCellNameText": "市政厅",
          "currentSocialPoints": 2,
          "currentSpeedPoints": 3,
          "effectiveAttributes": {
            "strength": 2,
            "speed": 3,
            "social": 2,
            "charm": 2,
            "magic": 3,
            "mind": 2
          },
          "equivalentPrestige": 0,
          "initialCharacterCode": "INITIAL_YE_LING",
          "initialCharacterId": 109,
          "initialCharacterName": "夜灵",
          "initialCharacterTitle": "夜骐",
          "isConnected": 1,
          "nickname": "服务端骰乙",
          "playerId": 2,
          "prestige": 0,
          "turnOrder": 2,
          "userId": 2
        }
      ],
      "engineState": {
        "engineVersion": "EVENT_V2",
        "batchId": "CORE_9_PUBLIC_SHOP",
        "connectionPolicy": {
          "heartbeatSeconds": 5,
          "reconnectWaitSeconds": 10,
          "initialGraceSeconds": 45,
          "timeoutSeconds": 15
        },
        "movementRulesVersion": 2,
        "questSubmissionVersion": 1,
        "partnerRecruitmentVersion": 1,
        "serverDiceVersion": 1,
        "phase": "MIDDLE",
        "phaseCursor": 0,
        "personalTurnNo": 8,
        "isExtraTurn": false,
        "pausedReason": null,
        "currentPlayerId": 1,
        "personalTurns": [
          {
            "personalTurnNo": 8,
            "playerId": 1
          },
          {
            "personalTurnNo": 7,
            "playerId": 2
          }
        ],
        "publicShop": {
          "cellId": null,
          "cellName": "公共商店",
          "refreshSocialCost": 2,
          "shelfSize": 3,
          "items": [
            {
              "shelfSlotId": 1,
              "itemId": 1017,
              "itemName": "药剂",
              "itemType": "CONSUMABLE",
              "itemCategory": "法器",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "使用后你的团队所有面板数值+1持续两回合",
              "itemTag": null,
              "itemTypeText": "消耗品"
            },
            {
              "shelfSlotId": 2,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            },
            {
              "shelfSlotId": 3,
              "itemId": 1013,
              "itemName": "魔法书",
              "itemType": "EQUIPMENT",
              "itemCategory": "书籍",
              "buyPrice": 2,
              "sellPrice": 1,
              "description": "装备后团队魔法+2",
              "itemTag": null,
              "itemTypeText": "装备"
            }
          ],
          "reservedItems": [],
          "cellNameText": "公共商店",
          "inventoryGameId": 1,
          "inventoryScope": "GAME",
          "stateVersion": 45
        },
        "shops": [
          {
            "cellId": null,
            "cellName": "公共商店",
            "refreshSocialCost": 2,
            "shelfSize": 3,
            "items": [
              {
                "shelfSlotId": 1,
                "itemId": 1017,
                "itemName": "药剂",
                "itemType": "CONSUMABLE",
                "itemCategory": "法器",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "使用后你的团队所有面板数值+1持续两回合",
                "itemTag": null,
                "itemTypeText": "消耗品"
              },
              {
                "shelfSlotId": 2,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              },
              {
                "shelfSlotId": 3,
                "itemId": 1013,
                "itemName": "魔法书",
                "itemType": "EQUIPMENT",
                "itemCategory": "书籍",
                "buyPrice": 2,
                "sellPrice": 1,
                "description": "装备后团队魔法+2",
                "itemTag": null,
                "itemTypeText": "装备"
              }
            ],
            "reservedItems": [],
            "cellNameText": "公共商店",
            "inventoryGameId": 1,
            "inventoryScope": "GAME",
            "stateVersion": 45
          }
        ],
        "shopAccessPoints": [
          {
            "cellId": 90000102,
            "cellNameText": "水晶集市",
            "cellName": "水晶集市"
          },
          {
            "cellId": 90000114,
            "cellNameText": "小马谷商店",
            "cellName": "小马谷商店"
          }
        ],
        "pendingReward": null,
        "availableActions": [
          {
            "actionType": "ABANDON_QUEST",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "放弃任务",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "ACCEPT_QUEST",
            "available": false,
            "reason": "请先到任务板",
            "actionTypeText": "接取任务",
            "reasonText": "请先到任务板"
          },
          {
            "actionType": "DISCARD_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "弃置道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "DISMISS_PARTNER",
            "available": true,
            "reason": null,
            "actionTypeText": "遣散伙伴",
            "reasonText": null
          },
          {
            "actionType": "DRAW_PARTNER_OFFER",
            "available": false,
            "reason": "请先到招募点",
            "actionTypeText": "翻开伙伴候选",
            "reasonText": "请先到招募点"
          },
          {
            "actionType": "END_TURN",
            "available": true,
            "reason": null,
            "actionTypeText": "结束回合",
            "reasonText": null
          },
          {
            "actionType": "EQUIP_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "装备道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "MOVE_ONE_STEP",
            "available": true,
            "reason": null,
            "actionTypeText": "移动",
            "reasonText": null
          },
          {
            "actionType": "PAY_QUEST_RESOURCE",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "支付任务资源",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "PLAY_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "打出道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "QUEST_FULL_SOCIAL_CHECK",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "满社交任务判定",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "QUEST_SOCIAL_CHECK",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "任务判定",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "RECRUIT_PARTNER",
            "available": false,
            "reason": "没有待领候选",
            "actionTypeText": "招募伙伴",
            "reasonText": "没有待领候选"
          },
          {
            "actionType": "RECRUIT_PARTNER_FROM_OFFER",
            "available": false,
            "reason": "没有待领候选",
            "actionTypeText": "从候选中招募伙伴",
            "reasonText": "没有待领候选"
          },
          {
            "actionType": "REFRESH_QUEST_OFFERS",
            "available": false,
            "reason": "请先到任务板",
            "actionTypeText": "刷新公共任务",
            "reasonText": "请先到任务板"
          },
          {
            "actionType": "RESOLVE_TURN_START_EFFECT",
            "available": false,
            "reason": "没有待领候选",
            "actionTypeText": "处理回合开始效果",
            "reasonText": "没有待领候选"
          },
          {
            "actionType": "SHOP_BUY_ITEM",
            "available": true,
            "reason": null,
            "actionTypeText": "购买商店道具",
            "reasonText": null
          },
          {
            "actionType": "SHOP_REFRESH",
            "available": true,
            "reason": null,
            "actionTypeText": "刷新商店",
            "reasonText": null
          },
          {
            "actionType": "SHOP_SELL_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "出售道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "SUBMIT_QUEST",
            "available": false,
            "reason": "没有当前可提交的已达成任务",
            "actionTypeText": "提交任务结算",
            "reasonText": "没有当前可提交的已达成任务"
          },
          {
            "actionType": "SUBMIT_QUEST_ITEM",
            "available": false,
            "reason": "没有进行中的任务",
            "actionTypeText": "提交任务道具",
            "reasonText": "没有进行中的任务"
          },
          {
            "actionType": "UNEQUIP_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "收回装备",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "USE_CHARACTER_SKILL",
            "available": false,
            "reason": "没有尚未使用的主动角色技能",
            "actionTypeText": "使用角色技能",
            "reasonText": "没有尚未使用的主动角色技能"
          },
          {
            "actionType": "USE_ITEM",
            "available": false,
            "reason": "没有可操作的道具",
            "actionTypeText": "使用道具",
            "reasonText": "没有可操作的道具"
          },
          {
            "actionType": "USE_RAILWAY",
            "available": false,
            "reason": "当前位置没有合法铁路目标",
            "actionTypeText": "使用铁路",
            "reasonText": "当前位置没有合法铁路目标"
          },
          {
            "actionType": "WORK",
            "available": false,
            "reason": "当前位置不是打工点",
            "actionTypeText": "打工",
            "reasonText": "当前位置不是打工点"
          }
        ],
        "pendingCheck": null,
        "finalResult": null
      },
      "gameStatusText": "游戏中"
    },
    "playerFacingMessage": "森林方向骰已结算，已移动到实际落点。",
    "idempotentReplay": false,
    "deckDraws": [],
    "logs": [
      "森林方向骰已结算，已移动到实际落点。"
    ],
    "movement": {
      "actualTargetCellCode": "V22",
      "actualTargetCellId": 90000102,
      "actualTargetCellName": "水晶集市",
      "coinsAfter": 0,
      "costCoins": 0,
      "costSpeed": 1,
      "fromCellCode": "V23",
      "fromCellId": 90000103,
      "fromCellName": "伙伴招募处",
      "movementOutcome": "MOVED",
      "remainingSpeed": 1,
      "requestedTargetCellCode": "V21",
      "requestedTargetCellId": 90000101,
      "requestedTargetCellName": "市政厅"
    },
    "pendingRewardsCreated": []
  },
  "errorCode": null,
  "msg": "success"
}
```

## 验证边界

本轮结果、修改位置和发布JAR影响见[样例修正验收](服务端权威投骰_样例修正验收.md)。不是全项目测试或线上验收；原发布JAR及原验收目录不因修正文档而覆盖。

