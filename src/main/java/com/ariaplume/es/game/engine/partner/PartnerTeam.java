package com.ariaplume.es.game.engine.partner;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.resource.EngineEquipmentEligibility;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class PartnerTeam {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.boss.BossReviewService boss;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.SkillDispatcher skills;
    private final PartnerIdentity identities;
    private final EngineStore store;
    private final EngineEquipmentEligibility equipment;
    public PartnerTeam(PartnerIdentity identities,EngineStore store,EngineEquipmentEligibility equipment){this.identities=identities;this.store=store;this.equipment=equipment;}
    public record State(int capacity,int used,int partners){public boolean legal(){return used<=capacity;}}
    public State current(long game,long player){return projected(game,player,null,null,null);}
    public State projected(long game,long player,Long incoming,Long removed,List<Map<String,Object>> heldItems){
        var roster=new ArrayList<>(identities.held(game,player));if(removed!=null)roster.removeIf(p->n(p,"id")==removed);if(incoming!=null)roster.add(identities.incoming(incoming));
        var identityRules=identities.rulesForRoster(game,roster);int slots=0,partners=0;for(var p:roster){var id=identities.identity(p,roster,Set.of(),identityRules);slots=Math.addExact(slots,id.slots());if(id.partner())partners++;}
        var items=heldItems==null?store.rows("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND location IN('HAND','EQUIPPED') ORDER BY id",game,player):heldItems;
        var excluded=removed==null?Set.<Long>of():Set.of(removed);
        slots=Math.addExact(slots,boss.convertedPartnerSlots(game,player,excluded));
        for(var item:equipment.effective(game,player,items,Set.of(),partners==0,excluded))if(n(item,"item_id")==1007)slots=Math.addExact(slots,1);
        int bonus=skills.sum(new com.ariaplume.es.game.engine.skill.SkillContext(game,player,com.ariaplume.es.game.engine.skill.SkillContext.Timing.CAPACITY,Map.of(),removed==null?Set.of():Set.of(removed)),"partnerCapacity");
        int capacity=Math.addExact(Math.addExact(identities.capacity(game,roster),bonus),boss.capacityBonus(game,player));if(capacity<0)throw new IllegalArgumentException("伙伴容量不可为负");
        return new State(capacity,slots,partners);
    }
    public boolean canReceive(long game,long player,long partner,Long replace){return projected(game,player,partner,replace,null).legal();}
    public Map<String,Object> view(long game,long player){var s=current(game,player);return Map.of("capacity",s.capacity(),"used",s.used(),"partnerCount",s.partners());}
}
