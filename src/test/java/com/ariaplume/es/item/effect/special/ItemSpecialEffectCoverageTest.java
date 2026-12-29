package com.ariaplume.es.item.effect.special;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import javax.sql.DataSource;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@SpringBootTest(properties="spring.sql.init.mode=never")
class ItemSpecialEffectCoverageTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource formalItemDataSource() throws Exception{return EngineTestDatabase.create();}
    }
    @Autowired EngineStore store;
    @Autowired GameResourceCopies copies;
    @Test void 正式十三种道具完整配置通过实际开局校验(){
        copies.validateTemplates(900001);
        assertEquals(Set.of(1003L,1004L,1005L,1007L,1008L,1009L,1010L,1011L,1012L,1013L,1014L,1015L,1016L,1017L,1018L,1020L,1023L,1025L,1027L,1030L,1031L),EngineAdmission.ITEMS);
        for(long id:EngineAdmission.ITEMS){
            var item=store.one("SELECT * FROM item_config WHERE id=?",id);
            assertEquals(1,n(item,"enabled"));assertEquals(2,n(item,"deck_copy_count"));
            if(EngineItemRules.NEW_ITEMS.contains(id)){EngineItemRules.verifyNew(item);continue;}
            if(EngineItemRules.NEXT_ITEMS.containsKey(id)){EngineItemRules.verifyNext(item);continue;}
            assertNull(item.get("special_effect_id"));
            if(id==1017)EngineItemRules.verifyPotion(EngineItemRules.freezePotion(item));
            else if(id==1013 || id==1018)assertEquals("EQUIPMENT",s(item,"item_type"));
            else {assertEquals("CONSUMABLE",s(item,"item_type"));assertEquals("TURN",s(item,"attribute_duration_type"));assertEquals(1,n(item,"attribute_duration_value"));}
        }
    }
    @Test void 未准入公共模板保留但不能成为正式处理器() throws Exception {
        String seed=Files.readString(Path.of("src/main/resources/db/official_item_deck_seed.sql"),StandardCharsets.UTF_8);
        for(String effect:List.of("SOMBRA_CRYSTAL_HEART","STORYBOOK_AFTER_QUEST_MAGIC_REVEAL","WISH_BOOK_EXTRA_STEAL_MIND_MINUS_1_ONCE"))
            assertTrue(seed.contains(effect));
        var admission=new EngineAdmission();
        for(var item:store.rows("SELECT * FROM item_config"))
            assertEquals(EngineAdmission.ITEMS.contains(n(item,"id")),admission.admitted(ResourceKind.ITEM,item));
        assertThrows(ClassNotFoundException.class,()->Class.forName("com.ariaplume.es.item.effect.special.ItemSpecialEffectRegistry"));
    }
}
