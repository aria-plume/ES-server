package com.ariaplume.es.game.engine.partner;
import com.ariaplume.es.game.vo.CheckLogVO;
import java.util.*;

// 扩展注册不等于正式卡准入；实际业务仍使用原投骰、待办及奖励入口。
public interface PartnerActiveEffect {
    enum Frequency { UNLIMITED, GAME_ONCE }
    record Context(long game,long player,long instance,Map<String,Object> owned,Map<String,Object> skill,Long checkId){public Context(long game,long player,long instance,Map<String,Object> owned,Map<String,Object> skill){this(game,player,instance,owned,skill,null);}}
    record Check(String attribute,int difficulty){}
    String effectId();
    Frequency frequency();
    Set<String> parameterKeys();
    String reason(Context context,Map<String,Object> parameters);
    Map<String,Object> options(Context context);
    Map<String,Integer> cost(Context context);
    default boolean allowDuringCheck(){return false;}
    default Check check(Context context,Map<String,Object> parameters){return null;}
    Map<String,Object> execute(Context context,Map<String,Object> parameters);
    default Map<String,Object> complete(Context context,Map<String,Object> parameters,CheckLogVO result){throw new IllegalArgumentException("该技能未登记判定续接");}
}
