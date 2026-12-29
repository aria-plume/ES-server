package com.ariaplume.es.game.engine.review.team;

import com.ariaplume.es.game.engine.partner.PartnerActiveEffect;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.util.*;

import static com.ariaplume.es.game.engine.review.team.TeamDecisions.*;

@Configuration(proxyBeanMethods=false)
class TeamActions {
    private record Choice(String effectId,Set<String> parameterKeys,TeamReviewService team) implements PartnerActiveEffect {
        public Frequency frequency(){return Frequency.GAME_ONCE;}
        public Map<String,Integer> cost(Context c){return Map.of();}
        public String reason(Context c,Map<String,Object> params){return team.unavailable(c,params);}
        public Map<String,Object> options(Context c){return Map.of("choices",team.choices(c));}
        public Map<String,Object> execute(Context c,Map<String,Object> params){return team.choose(c,params);}
    }
    @Bean PartnerActiveEffect rewriteHistory(TeamReviewService team){
        return new Choice(REWRITE,Set.of("targetPlayerPartnerId","targetSkillEffectId","asPartnerCode"),team);
    }
    @Bean PartnerActiveEffect copyPartnerSkill(TeamReviewService team){
        return new Choice(COPY,Set.of("sourcePlayerPartnerId","borrowedEffectId"),team);
    }
    @Bean PartnerActiveEffect masterSister(TeamReviewService team){
        return new Choice(MASTER,Set.of("choice","targetPlayerPartnerId"),team);
    }
}
