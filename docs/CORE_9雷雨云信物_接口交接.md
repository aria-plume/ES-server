# CORE_9 雷雨云、信物接口交接

2026-12-15追加：[道具装备资格与信物结果提示窄修](CORE_9道具资格与信物提示_窄修验收.md)已在本地小专项验证，未部署。信物预留、主动放弃、超时按实际结果提示；旧样例保留历史证据，不回写。请求与字段不变。

2026-12-15，本地后端完成、尚未部署。本轮只新增1024/1029，新局30种普通商店道具、每种2张共60张，公共货架仍3格；旧局不补卡或回填。未改Godot或客户端项目，待接口复核后另行通知客户端策划。

## 逐实例使用资格

沿用认证`GET /api/v1/games/{gameId}/items?playerId=...`：`data.items[].useEligibility`。`GET .../player-view`的`data.engineState.itemUseVersion=1`、`itemUses[]`返回同一资格。普通读取不扣卡、不创建待办、不续时或写事件。

|字段|类型/含义|
|---|---|
|playerItemId / itemId|long，真实持有实例 / 本局配置身份|
|canUse / canPlay|boolean，分别用于USE_ITEM / PLAY_ITEM；不是交易或其他技能的资格|
|unavailableReasonCode / unavailableReason|string或null，USE_ITEM不可用码/说明|
|playUnavailableReasonCode|string或null，PLAY_ITEM不可用码|
|allowedOutOfTurn|boolean，只有1029为true；不代表忽略全局阻塞|
|timingPolicy|string，OWN_MIDDLE / GLOBAL_IDLE_MIDDLE；精确准入策略，不由客户端或任意模板值授予权限|
|targetCells|long[]，雷雨云合法中心格；其他/不可用时[]|
|tokenCandidates|已翻伙伴候选array；无资格/其他道具时[]|

availableActions的USE_ITEM/PLAY_ITEM按上述逐实例规则汇总；提交仍在对局锁内重查。装备的canUse为false，PLAY_ITEM只作为原EQUIP_ITEM兼容，仍受本人回合、装备/替换/卸装次数等原规则限制；在奖励整理窗口应走既有EQUIP_ITEM，不能借PLAY扩大权限。消耗品兼容PLAY与USE，均由实际playerItemId决定，不接受客户端itemId、费用或资格。

普通主动消耗品仍限本人正常MIDDLE；1021仅原偷窃免罚待办，1023/1030仅出售。常见原因：NOT_YOUR_TURN、MIDDLE_REQUIRED、PLAYER_OFFLINE、GAME_PAUSED、GAME_FINISHED、REWARD_PENDING、CHECK_ROLL_PENDING、THEFT_PENDING、HAND_REQUIRED、ITEM_INSTANCE_NOT_AVAILABLE、ITEM_NOT_ADMITTED、USE_EQUIPMENT_ACTION、UNEQUIP_LIMIT_USED、SELL_TRIGGER_ONLY、THEFT_PENALTY_ONLY、NO_LEGAL_TARGET、TOKEN_NO_ELIGIBLE_PARTNER。原错误包装不变，写入拒绝沿用ACTION_NOT_AVAILABLE/PARAM_INVALID等；不要解析中文文本推规则。

## 1024 雷雨云

仍用`POST /api/v1/games/{gameId}/actions`，完整外层为requestId/playerId/stateVersion/actionType/payload。以下为字段示意，不是HTTP原包：

```json
{"requestId":"new-unique-id","playerId":101,"stateVersion":12,"actionType":"USE_ITEM","payload":{"playerItemId":501,"targetCellId":100001}}
```

PLAY_ITEM兼容同一payload。仅本人正常MIDDLE、本人本局真实HAND实卡；中心可选任一本局合法格，不要求玩家身处中心。不额外扣金币/社交/行动值，成功消耗一张；失败整体回滚。范围为中心及按既有普通道路资格一步相邻格，包含合法森林邻接，不用剩余行动点、不投森林骰，不跨缝/铁路/传送。放置时将实际影响格冻结到本局运行效果，公共map_cell不变。

`player-view.data.engineState.thunderclouds`：

- `markers[]`：mapEffectId、sourcePlayerId、playerItemId、gameItemCardId、centerCellId（均long），cellIds（long[]），difficultyModifier=2，scope=ALL_PLAYERS。仅返回仍ACTIVE的云；移除后不在此列表。
- `players[]`：playerId、mapEffectIds（当前所在地覆盖的云）、difficultyModifier。该数值表示**固定难度判定**的区域增量，不是森林/招募/玩家对抗的修正。进出按真实位置动态展示，离开不删除云。

使用者也受影响；蝴蝶结不拦格子效果。每片+2，与眼镜相减并用。预览/准备新增`cloudDifficultyModifier`；本人待判定的`preparation.cloudDifficultyModifier/cloudMapEffectIds`冻结来源，最终difficulty=原基础难度-眼镜减免+云增量。任务、打工、故事书、偷地点采用同源计算；森林方向、招募分档和偷玩家双方总值不加此难度。

最终确认的**有效骰面**为1或6，解除覆盖该投掷地点的全部云，其他云保留，本次仍按冻结难度结算。投掷地点来自准备快照，森林为出发格，不按落点；不要求判定成功。红方将当前骰面改6有效；机遇skillBonus、森林directionDice或最终值不属于骰面。未确认/重投作废/预览/取消不解除；正常确认和系统最终结算共用入口。双人对抗单方确认只锁结果，不提前清云；双方全部确认后的唯一结算按双方保存的骰面处理，避免整场取消仍提前清云，不重复移除。

事实为THUNDERCLOUD_PLACED、THUNDERCLOUD_REMOVED及原ITEM_USED/实卡弃置；本批不为放云另建公共观战流程，地图状态仍通过原player-view轮询。原判定公开难度/结果与本次实际结算一致。

## 1029 信物

允许本人或非本人回合的正常MIDDLE，使用者连接有效且对局未暂停。**全局**无WAITING_ROLL、FIFO、偷窃协调或其他阻塞才可发动，不只看用卡者自己。不给普通用卡、装备、交易或技能授予回合外权限。

```json
{"requestId":"new-token-use-id","playerId":102,"stateVersion":13,"actionType":"USE_ITEM","payload":{"playerItemId":502}}
```

这是字段示意。先只查询资格，无候选返回TOKEN_NO_ELIGIBLE_PARTNER且不耗卡；有候选成功发动即消耗该信物，创建仅属于使用者的`kind/sourceType=TOKEN_CHOICE`独占FIFO。原当前玩家、个人回合、阶段不切换；全局其他玩法/actions写入（包括整理、再次发动、END）阻塞，读取/心跳/重连/原系统终止保留。不会向全桌增加招募响应窗。

候选来自本局全员**最近已结案的真正PARTNER_RECRUIT批次**，不回找更早批次。按原rewardId/offerId、展示事实及同次结案操作的DECK_CARD_RETURNED实卡事实关联；排除已选、RESERVED或不再处于有效DECK的卡，不解析文案或暴露牌序。若最近记录不完整，明确GAME_SNAPSHOT_MISSING，不从旧批次猜补。

`engineState.partnerToken`包含eligibleCandidates及本人reservedPartners。TOKEN_CHOICE的本人`pendingReward.candidates[]`保存cardId/gamePartnerCardId（同一个真实伙伴实卡ID）、partnerId、offerId、sourceRewardId、face（本局已公开卡面白名单）、expiresAt。非所有者的待办候选仍为[]；明牌不授予代操作权。

选择/放弃仍走原/actions：

```json
{"actionType":"RESOLVE_TURN_START_EFFECT","payload":{"rewardId":601,"cardId":701}}
```

```json
{"actionType":"RESOLVE_TURN_START_EFFECT","payload":{"rewardId":601,"abandon":true}}
```

以上也是payload示意，必须带真实外层requestId/playerId/stateVersion。rewardId是当前TOKEN_CHOICE，不是来源招募奖励；cardId不是partnerId或playerPartnerId。服务端单独持久化30秒期限，GET/重连不续时；掉线不会提前放弃。到期后的提交按超时放弃、不预留。不退卡；选择、放弃或超时**均不调用END、不切换原行动者**。原普通掉线/回合规则在解除阻塞后的后续调度仍照常，不将信物持有人离线误当作结束当前玩家的理由。

选择成功在同一事务将指定实卡DECK→RESERVED，并完整洗剩余牌堆，建立本人TOKEN_RESERVATION运行记录；不复制、不直接招募、不占伙伴栏、不改原收益。reservedPartners逐条含reservationId、cardId/gamePartnerCardId、partnerId、sourceRewardId、offerId、choiceRewardId、playerItemId、face。不同信物可预留不同实卡，旧rewardId不能选择新批次。

本人下一次正常招募先按原判定/天琴/牌堆规则抽正常候选，再一次性追加全部预留。普通牌堆0张也展示预留。最终仍`kind=PARTNER, sourceType=PARTNER_RECRUIT`、只可选1位、正常费用/资格/容量；`candidates[].candidateSource=NORMAL_DRAW/TOKEN_RESERVED`，预留项另有tokenReservationId。原公共CANDIDATES_REVEALED.payload.reward.candidates亦保留这两个可选字段及offerId。

deckDraws/drawResult.actualCount仅代表正常抽牌，可能为0而候选不为空；不是总候选数或可领取份数。claimCount仍1，未领取不算已获得。预留被追加后机会消耗，未选/整批放弃随该次招募立即归还洗牌，不恢复预留。对应事实TOKEN_ACTIVATED、TOKEN_PARTNER_RESERVED、TOKEN_RESERVATION_ADDED、TOKEN_CHOICE_ABANDONED，以及原实卡/招募/领奖事实；不扩大新观战架构。

## 事务、恢复与交付

沿用原对局锁、stateVersion、requestId指纹和首次响应重放。扣卡、标记/预留、洗牌、待办、判定、事件及回执同事务；错误回滚，原单可重试。同ID异内容仍冲突；新选择用新ID。迟到旧响应不能覆盖更新版本，查询只恢复持久化状态。

本批无新增表/字段/配置更新；运行状态复用game_map_effect_state、game_runtime_effect、game_partner_card的字符串状态RESERVED及原FIFO/事实表。公共模板旧文案未重导；新局副本保留source_description并采用本次核定说明（云对所有人、信物主动30秒），不改卡图。历史CORE_9结构仍是前提；只读预检见`src/main/resources/db/core9_cloud_token_preflight.sql`，本轮未在运行库或MySQL执行。

[7项最小隔离验收及修改位置](CORE_9雷雨云信物_验收记录.md)、[完整服务级样例，非HTTP](CORE_9雷雨云信物_隔离样例.md)。尚未部署，Godot未适配。需要用户决策的点：本轮未发现。
