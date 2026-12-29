package com.ariaplume.es.game.engine.resource;

import java.util.LinkedHashMap;
import java.util.Map;

import static com.ariaplume.es.game.engine.EngineStore.s;

// 仅新局副本对齐已确认的独立反派卡规则，不回写公共模板或历史副本。
public final class EngineBossRules {
    private EngineBossRules() { }

    public static Map<String,Object> freeze(Map<String,Object> source) {
        var result=new LinkedHashMap<>(source);
        switch(s(source,"boss_code")) {
            case "NIGHTMARE_MOON" -> {
                result.put("benefit_skill","永夜：本人正常回合开始可选择掷骰，基础需要4点，上轮每有一人恐惧失败则降低1点，最低1点；成功获得一个额外回合，额外回合不能使用。");
                result.put("reward_description","所有正派玩家获得3声望，通过判定最多的玩家获得一个随机伙伴或4声望。");
                result.put("defeat_reward_prestige",3);
            }
            case "DISCORD" -> {
                result.put("suppression_skill","混沌之王：回合开始投骰，1使其他玩家无法移动，2禁止其他玩家社交行为，3使其团队心灵-2，4使其判定难度+2，持续本回合；5选择将一名玩家移动到另一名玩家位置；6自行选择获得3声望或5金币，放弃或超时默认3声望。");
                result.put("reward_description","所有正派玩家获得3声望。");
                result.put("defeat_reward_prestige",3);
            }
            case "KING_SOMBRA" -> {
                result.put("suppression_skill","我的帝国：其他玩家购买道具或乘铁路实际支付金币时获得相应金币，两次本人回合开始之间合计最多5金币。");
                result.put("benefit_skill","风暴封锁：每个本人回合可花费4金币封锁一格，所有玩家均不得进入，持续至下次本人回合开始。");
                result.put("main_quest_description","将道具牌堆中的一张真实实卡视为水晶爱心，放入当前牌堆中部。黑晶王不能购买、刷新或偷取该牌；出现在商店时，正派玩家可花费1社交获得，在黑晶王两格范围内使用将其击败。");
                result.put("defeat_reward_prestige",0);
            }
            case "QUEEN_CHRYSALIS" -> {
                result.put("reward_description","所有正派玩家获得2声望。拥有银甲或音韵的玩家获得一个随机伙伴或4声望，同时拥有则获得双倍奖励。");
                result.put("defeat_reward_prestige",2);
            }
            case "LORD_TIREK" -> {
                result.put("suppression_skill","力量汲取：每有5声望，本人团队数值+2、对手团队数值-1，均不含心灵；减值最低到2，原本低于2的数值不会被抬高。");
                result.put("reward_description","所有正派玩家获得3声望。提交道具最多的玩家获得一个随机伙伴或4声望，并列均获奖励。");
                result.put("defeat_reward_prestige",3);
            }
            case "SHADOW_LOCK" -> {
                result.put("reward_description","所有正派玩家获得3声望，对抗胜利次数最多的正派玩家获得一个随机伙伴或4声望。");
                result.put("defeat_reward_prestige",3);
            }
            case "STARLIGHT_GLIMMER_BOSS" -> {
                result.put("suppression_skill","众生平等：招募时锁定其他玩家当时持有的伙伴实例，使其失效且不可遣散，包括不视为伙伴的实例；之后新获得的伙伴不被锁定。");
                result.put("benefit_skill","剥夺可爱标志：本人回合开始可选择最多两名现有被禁用的生效伙伴，借用其适用技能至本回合结束，不获得其身份或羁绊；可跳过。");
                result.put("reward_description","所有正派玩家获得3声望，最先找回个性的玩家获得一个随机伙伴或4声望。");
                result.put("defeat_reward_prestige",3);
            }
            default -> { }
        }
        return result;
    }
}
