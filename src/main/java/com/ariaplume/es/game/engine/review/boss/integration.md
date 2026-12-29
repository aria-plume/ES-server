# 反派接线：未审核，本地开发中

主服务BossReviewService implements ReviewModule，key=boss。不得把本文件当已接通或已验收。

开发1号需接入（本组不写共享文件）：

- 初始化模块initialize、查询view、统一/actions和start/end/fact按ReviewModule契约。
- 判定：本组通过EngineChecks.createPartnerSkill创建原SERVER_DICE_V1待骰，sourceId为本模块game_runtime_effect行ID。请在PARTNER_SKILL上下文判定之前分流`boolean ownsCheck(PendingGameCheck c)`、`boolean validCheck(PendingGameCheck c)`；结算已权威落库后调用`void checkResolved(PendingGameCheck c)`。不能将这类source当player_partner。原draw/confirm/reroll、技能、版本与原单恢复不变。回调只读取已COMPLETED的权威行，不收客户端胜败。
- 对抗：冥影双方判定仍复用原待骰；双方均完成才比较最终值，平局反派胜（待审）；由`checkResolved`协调唯一结果。对方也须能在非本人回合处理自己的这类待骰；不开放其他行动。
- 面板：`Map<String,Integer> panel(game,player)`给反派自身面板；`int adjustAttribute(game,player,key,current)`给提雷克/无序修正；应在原装备/伙伴计算后接，不二次修改已发点。
- 判定难度：`int difficultyModifier(game,player)`，无序/小蝶无序与和煦羁绊；只在准备时冻结一次。
- 地图：`boolean blocks(game,player,cell)`封锁只挡其他玩家，不能影响已在格上的人。
- 时机：`String actionBlock(game,player,action)`限制无序禁止移动/社交；`boolean partnerDisabled(game,player)`供星光禁用属性/技能/羁绊/遣散（身份和实卡仍保留）。
- `int capacityBonus(game,player)`邪茧+3；`long recruitRecipient(game,player,partnerId)`在实际付费前决定渗透归属，命中时由原招募事务返还/免收原费用并将同一实卡交给反派原FIFO，不能新造卡。用`void recruitmentIntercepted(game,originalPlayer,partnerId)`消耗一次渗透并开放补选。
- 对外`grantShadow(game,player)`只允许调查来源在原事务内调用；`owns(game,player,"SHADOW_LOCK")`仅已激活；`hasVillain`不把小蝶转化的无序算反派。偷窃组失败事件调用`shadowFailure(game,owner,"THEFT")`，本组对抗失败同源计数；三败关闭。
- 来源1032/1036/水晶爱心实卡：需ReviewSupport按指定牌ID供货且原实卡状态链可用。1032只作为BOSS_OPEN支付，不改变普通道具使用分发；BOSS_USE_HARMONY/BOSS_USE_HEART是本模块动作，客户端不自报范围/成败。

所有方法仅此类内实现，调用由开发1号窄接。配置使用game_copy_boss和伙伴副本，不读运行时公共模板。状态仅game_runtime_effect内REVIEW_BOSS持久化，原事务/锁保护；不新增服务外数据库。

进度更新：主类已写入，未编译/验收。复用PartnerRosterService.equivalentPrestige；061通过任务组hasFreeRelease/consumeFreeRelease取得资格。THEFT_RESOLVED仅本类消费，shadowLock=true、success=false、按theftId去重。

新增签名：`List<Long> borrowedPartnerIds(game,player)`给星光仅借技能来源（不借属性/身份/费用）；`int convertedPartnerSlots(game,player)`给小蝶无序伙伴占栏。BOSS_BORROW只接受两个真实失效伙伴实例。共享技能扩展请只复用其已实现技能，不重新按中文解释效果。交换的实卡转为OFFER并走REVIEW_PARTNER_GRANT，需修复该来源的Pending通用finishSelection不要尝试UPDATE不存在的player_partner_offer（ReviewSupport自身也是此来源），且不回调theft.received。不要用THEFT_TRANSFER假装一次偷窃。

START的恐惧/混沌创建待骰后应阻断后续阶段，原确认回调后再恢复原START游标；恐惧失败的skip_turns须在当前START被消费，不延期到下一回合。这里未另写投骰框架。

更新：恐惧失败已直接调用原phases.skipCurrent，不再写skip_turns；永夜判定难度参数为0，回调仅比较服务端effectiveDice与上一轮恐惧失败修正后的阈值，不把魔法加骰算成功。START生成的反派待骰必须允许在START阶段确认（当前EngineCheckContext里boss分支仅MIDDLE仍需改为其创建阶段）；确认后恢复原START游标。

compile-3已实际通过（本组独占target/review-boss-20261216，未执行测试）。继续修订后将重做编译，测试仅交集成跑BossReviewLifecycleTest。入场paymentSource可显式KEY/QUEST061/COZY，不能免费入口同时提交钥匙；缺省有钥匙ID走KEY，否则061优先，最后和煦。候选包含turnSeq；BOSS_CANCEL或正常/离线END清除待选，开牌费用不退。已翻候选同局可见，不跨轮拖延；待选期间actionBlock阻止其他普通行动。

爱心接口：`isHeart(game,gameItemCardId)`供所有玩家普通购买/使用时拒绝把爱心当底层道具；黑晶王还须按`forbiddenShopCard`禁止刷新/偷取它。`heartPresentation(game)`仅当真实货架出现时返回心卡身份/货架位/1社交，不能把未出现的实卡ID泄漏给其他玩家。BOSS_TAKE_HEART实际调用EngineInventory.acquireItem，校验容量，原实卡SHELF→HAND；不是直接塞道具。

和煦两个effectId已通过本目录BossPartnerEffects注册；返回资格投影，实际-1仅由difficultyModifier统一准备时冻结，不能再次叠加projection的bossBondDifficultyModifier。铁路事件已校正为RAILWAY_FARE。黑晶王分币移到统一关闭结算，谐律之源击败也同样分币；整币余数暂按正派回合顺序分配（未审核）。梦魇主线成功后本个人回合可继续免费换种类判定，失败清续判权限。

邪茧增加`boolean infiltrationPrestige(game,originalPlayer,partnerId)`：BOSS_INFILTRATE可另传prestigeCodes（partnerCodes子集），提前密选这些命中改拿4声望（临时未审核时点，避免开非本人普通行动）。原招募事务若此值true，要返还/免收原费用、将同一候选实卡正常退回，不交原玩家或邪茧；再调用recruitmentIntercepted（唯一在此落4声望和消费密选）。false走同一实卡给recruitRecipient的正常领取路径。不得两个分支同时执行。infiltrationPrestige名单同样不对其他玩家暴露。

小蝶无序补齐独立转换状态：获得/激活小蝶时或START，DISCORD从active转convertedDiscord，释放唯一反派槽，不发击败奖励；原卡本局不再翻出。友好混沌仍走原待骰CHAOS_FRIENDLY；若同轮还要恐惧，先恐惧，成功后才友好混沌，失败直接原END。失去小蝶时若反派槽空则START恢复无序反派；槽被占用时保留休眠状态不挤掉另一反派（待审保守冲突处理）。convertedDiscord及panel/convertedPartnerSlots给身份与面板组读取，不能变造一张普通伙伴实卡。待审状态中effective明确标出是否仍有小蝶。

停写前身份组7/9自查：save仅在反派身份/禁用集合/借技或转换归属变化时，给全体玩家保留旧装备资格快照，写状态后调用原EngineEquipmentChanges.reconcile(...,true)；不是对每次进度变化开免费整理。partnerDisabled仍只读本模块状态。星光borrowableCandidates和提交都限制ACTIVE、当前被禁用、存在PartnerIdentity.borrowableRule允许的普通技能；PENDING_ACTIVE拒绝，borrowedPartnerIds每次重新过滤已失效的选择。

仍需集成核验：邪茧容量+3解除可能造成纯伙伴栏超限，原FORCED_ORGANIZE目标和免费解决须支持实际伙伴整理，不能只弃道具；处于禁用状态的伙伴不能用普通主动遣散，但免费强制整理须有明确窄权限。请开发1号处理公共Pending/PartnerRoster接线，本组未越界修改。

击败额外奖励已改原FIFO：`OPTIONAL/REVIEW_BOSS_DEFEAT`，候选cardId=1随机伙伴/2四声望。请在PendingDispatcher注册该精确来源到`boss.resolveReward(PendingRequest)`，禁止按普通OPTIONAL空payload结算成假成功。BOSS_REWARD已从公开动作集合移除，不走旁路。黑晶王无全员4；星光只第一位解禁拿额外奖励；邪茧按每位正派实际持有银甲/音韵逐张奖励（同时持有两份），其余按各自卡面。

`BossReviewLifecycleTest`已提供真实/action链给集成；本组只做compile自查，未另跑全量。compile-2目前被其他组正在写入的PartnerQuestExchange/RockhoofExchange缺类挡住，未改它们。
