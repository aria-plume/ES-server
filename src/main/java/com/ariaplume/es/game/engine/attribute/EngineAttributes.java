package com.ariaplume.es.game.engine.attribute;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
@Primary
public class EngineAttributes implements TeamAttributeService {
    private final EngineStore store;
    private final AttributeCalculator calculator=new AttributeCalculator();
    public EngineAttributes(EngineStore store){this.store=store;}
    public AttributeCalculator.Result calculate(long gameId,long playerId) {
        var state=store.state(gameId);
        var p=store.player(gameId,playerId);
        var character=store.admitted(gameId,ResourceKind.CHARACTER,n(p,"initial_character_id"));
        var partners=new ArrayList<Map<String,Object>>();
        boolean scootaloo=false;
        for(var owned:store.rows("SELECT partner_id FROM player_partner WHERE game_id=? AND player_id=? AND status='ACTIVE'",gameId,playerId)) {
            long id=n(owned,"partner_id");var definition=store.admitted(gameId,ResourceKind.PARTNER,id);
            if("SCOOTALOO".equals(s(definition,"partner_code")))scootaloo=true;
            partners.add(store.config(gameId,ResourceKind.PARTNER_ATTRIBUTE,id));
        }
        var equipment=new ArrayList<Map<String,Object>>();
        for(var owned:store.rows("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND location='EQUIPPED'",gameId,playerId))
            equipment.add(store.admitted(gameId,ResourceKind.ITEM,n(owned,"item_id")));
        long turn=n(store.clock(gameId,playerId),"personal_turn_no");
        var effects=new ArrayList<Map<String,Object>>();
        if(scootaloo && n(state,"current_player_id")==playerId)
            effects.add(com.ariaplume.es.game.engine.resource.EnginePartnerPassives.scootaloo(store,gameId,playerId,turn));
        effects.addAll(store.rows("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND player_id=? AND status='ACTIVE' "
                +"AND starts_personal_turn<=? AND (expires_personal_turn IS NULL OR expires_personal_turn>=?) ORDER BY priority,id",gameId,playerId,turn,turn)
                .stream().map(e->object(e.get("payload_json"))).toList());
        return calculator.calculate(character,partners,equipment,effects);
    }
    @Override public int resolveBestAttribute(Long gameId,Long playerId,Long characterId,String attributeType) {
        var value=calculate(gameId,playerId).highest().get(attributeType.toLowerCase(Locale.ROOT));
        if(value==null)throw new IllegalArgumentException("未知六维");return value;
    }
    @Override public int resolveLowestMind(Long gameId,Long playerId,Long characterId){return calculate(gameId,playerId).lowestMind();}
}
