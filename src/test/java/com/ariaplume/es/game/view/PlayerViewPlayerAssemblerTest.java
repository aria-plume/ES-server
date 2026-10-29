package com.ariaplume.es.game.view;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.vo.PlayerViewPlayerVO;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import com.ariaplume.es.rule.prestige.EquivalentPrestigeBreakdown;
import com.ariaplume.es.rule.prestige.EquivalentPrestigeService;
import com.ariaplume.es.shop.mapper.ItemEffectStateMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.user.entity.AppUser;
import com.ariaplume.es.user.mapper.AppUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerViewPlayerAssemblerTest {

    @Mock private MapCellMapper mapCellMapper;
    @Mock private CharacterConfigMapper characterConfigMapper;
    @Mock private AppUserMapper appUserMapper;
    @Mock private EquivalentPrestigeService equivalentPrestigeService;
    @Mock private TeamAttributeService teamAttributeService;
    @Mock private PlayerItemMapper playerItemMapper;
    @Mock private ItemEffectStateMapper itemEffectStateMapper;

    private PlayerViewPlayerAssembler assembler;

    @BeforeEach
    void setUp() {
        assembler = new PlayerViewPlayerAssembler(
                mapCellMapper,
                characterConfigMapper,
                appUserMapper,
                equivalentPrestigeService,
                teamAttributeService,
                playerItemMapper,
                itemEffectStateMapper
        );
    }

    @Test
    void includesNicknameAndCurrentEffectiveAttributes() {
        GamePlayer player = player();
        CharacterConfig character = character();
        AppUser user = new AppUser();
        user.setNickname("玩家A");
        MapCell cell = new MapCell();
        cell.setCellCode("A10");
        cell.setCellName("市政厅");

        when(characterConfigMapper.selectById(101L)).thenReturn(character);
        when(appUserMapper.selectById(3L)).thenReturn(user);
        when(mapCellMapper.selectById(100010L)).thenReturn(cell);
        when(equivalentPrestigeService.calculate(9L, 7L))
                .thenReturn(new EquivalentPrestigeBreakdown(9L, 7L, 4, 2, 0));
        when(teamAttributeService.resolveBestAttribute(eq(9L), eq(7L), eq(101L), anyString()))
                .thenAnswer(invocation -> teamValue(invocation.getArgument(3)));
        when(playerItemMapper.sumEquippedCheckModifier(eq(9L), eq(7L), anyString()))
                .thenAnswer(invocation -> "SPEED".equals(invocation.getArgument(2)) ? 2 : 0);
        when(itemEffectStateMapper.sumActiveTurnBonus(eq(9L), eq(7L), anyString()))
                .thenAnswer(invocation -> "MAGIC".equals(invocation.getArgument(2)) ? 1 : 0);

        PlayerViewPlayerVO result = assembler.assemble(player);

        assertEquals("玩家A", result.getNickname());
        assertEquals(2, result.getEffectiveAttributes().getStrength());
        assertEquals(6, result.getEffectiveAttributes().getSpeed());
        assertEquals(3, result.getEffectiveAttributes().getSocial());
        assertEquals(2, result.getEffectiveAttributes().getCharm());
        assertEquals(6, result.getEffectiveAttributes().getMagic());
        assertEquals(4, result.getEffectiveAttributes().getMind());
        assertEquals(6, result.getEquivalentPrestige());
        assertEquals("A10", result.getCurrentCellCode());
    }

    private int teamValue(String attributeType) {
        return switch (attributeType) {
            case "STRENGTH" -> 2;
            case "SPEED" -> 4;
            case "SOCIAL" -> 3;
            case "CHARM" -> 2;
            case "MAGIC" -> 5;
            case "MIND" -> 4;
            default -> 0;
        };
    }

    private GamePlayer player() {
        GamePlayer player = new GamePlayer();
        player.setId(7L);
        player.setGameId(9L);
        player.setUserId(3L);
        player.setInitialCharacterId(101L);
        player.setCurrentCellId(100010L);
        player.setTurnOrder(1);
        player.setCoins(5);
        player.setPrestige(4);
        player.setCurrentSpeedPoints(4);
        player.setCurrentSocialPoints(3);
        player.setIsConnected(1);
        return player;
    }

    private CharacterConfig character() {
        CharacterConfig character = new CharacterConfig();
        character.setId(101L);
        character.setCode("INITIAL_TEST");
        character.setName("测试角色");
        return character;
    }
}
