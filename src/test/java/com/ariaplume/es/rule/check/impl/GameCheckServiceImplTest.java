package com.ariaplume.es.rule.check.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.character.service.result.CharacterCheckModifierResult;
import com.ariaplume.es.effect.mapper.GameMapEffectStateMapper;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.mapper.GameCheckLogMapper;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.item.effect.check.ItemCheckModifierResult;
import com.ariaplume.es.item.effect.check.ItemCheckModifierService;
import com.ariaplume.es.map.service.MapDistanceService;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.partner.service.PartnerCheckModifierService;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.event.GameCheckCompletedEvent;
import com.ariaplume.es.rule.check.vo.GameCheckAttemptResult;
import com.ariaplume.es.rule.check.vo.GameCheckPreparation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GameCheckServiceImplTest {

    @Mock private CharacterConfigMapper characterConfigMapper;
    @Mock private GameCheckLogMapper gameCheckLogMapper;
    @Mock private GameSessionMapper gameSessionMapper;
    @Mock private GameMapEffectStateMapper gameMapEffectStateMapper;
    @Mock private MapDistanceService mapDistanceService;
    @Mock private ItemCheckModifierService itemCheckModifierService;
    @Mock private PartnerCheckModifierService partnerCheckModifierService;
    @Mock private CharacterSkillService characterSkillService;
    @Mock private TeamAttributeService teamAttributeService;
    @Mock private PlayerEffectStateMapper playerEffectStateMapper;
    @Mock private PartnerSkillMapper partnerSkillMapper;
    @Mock private GamePlayerMapper gamePlayerMapper;
    @Mock private ApplicationEventPublisher eventPublisher;

    private GameCheckServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new GameCheckServiceImpl(
                characterConfigMapper, gameCheckLogMapper, gameSessionMapper,
                gameMapEffectStateMapper, mapDistanceService, itemCheckModifierService,
                partnerCheckModifierService, characterSkillService, teamAttributeService,
                playerEffectStateMapper, partnerSkillMapper, gamePlayerMapper, eventPublisher
        );
    }

    @Test
    void 客户端骰点只参与计算且成功后只发布一次最终事件() {
        GameCheckCommand command = command();
        prepareDefaults(command, null);
        GameCheckPreparation preparation = service.prepareCheck(command);

        GameCheckAttemptResult result = service.submitPreparedRoll(command, preparation, 4);

        assertTrue(result.finalResult());
        assertTrue(result.checkLog().getSuccess());
        assertEquals(4, result.checkLog().getDice());
        assertEquals(7, result.checkLog().getFinalValue());
        verify(gameCheckLogMapper).insert(any());
        verify(eventPublisher).publishEvent(any(GameCheckCompletedEvent.class));
    }

    @Test
    void 固定骰点效果覆盖客户端点数但保留一次最终结算() {
        GameCheckCommand command = command();
        prepareDefaults(command, 6);
        GameCheckPreparation preparation = service.prepareCheck(command);

        GameCheckAttemptResult result = service.submitPreparedRoll(command, preparation, 1);

        assertEquals(6, result.checkLog().getDice());
        assertTrue(result.checkLog().getSuccess());
        verify(gameCheckLogMapper).insert(any());
    }

    @Test
    void 免费重掷产生新的待掷状态且首次失败不写最终日志事件() {
        GameCheckCommand command = command();
        prepareDefaults(command, null);
        when(partnerSkillMapper.countActivePlayerEffect(anyLong(), anyLong(), anyString())).thenReturn(1);
        when(playerEffectStateMapper.countActiveByTargetAndEffect(anyLong(), anyLong(), anyString())).thenReturn(0);
        GameCheckPreparation preparation = service.prepareCheck(command);

        GameCheckAttemptResult result = service.submitPreparedRoll(command, preparation, 1);

        assertFalse(result.finalResult());
        assertEquals("FREE_REROLL", result.nextRollType());
        verify(gameCheckLogMapper, never()).insert(any());
        verify(eventPublisher, never()).publishEvent(any());
        verify(playerEffectStateMapper).insert(any());
    }

    @Test
    void 非法骰点被拒绝且不产生日志() {
        assertThrows(RuntimeException.class, () -> service.submitPreparedRoll(
                command(), new GameCheckPreparation("SOCIAL", 3, 0, 5, null), 7
        ));
        verify(gameCheckLogMapper, never()).insert(any());
    }

    private void prepareDefaults(GameCheckCommand command, Integer diceOverride) {
        CharacterConfig character = new CharacterConfig();
        character.setId(3L);
        when(characterConfigMapper.selectById(3L)).thenReturn(character);
        when(partnerCheckModifierService.resolveAndConsumeAttributeOverride(command)).thenReturn(null);
        when(teamAttributeService.resolveBestAttribute(1L, 2L, 3L, "SOCIAL")).thenReturn(3);
        when(itemCheckModifierService.resolveModifiers(any(), any()))
                .thenReturn(new ItemCheckModifierResult(0, 0));
        when(characterSkillService.resolveAndConsumeCheckModifier(any()))
                .thenReturn(new CharacterCheckModifierResult(0, diceOverride));
        when(partnerCheckModifierService.resolveDifficultyModifier(any())).thenReturn(0);
        when(playerEffectStateMapper.selectActiveByTargetAndEffect(anyLong(), anyLong(), anyString()))
                .thenReturn(List.of());
    }

    private GameCheckCommand command() {
        return new GameCheckCommand(1L, 2L, 3L, null, 10L, "QUEST_SOCIAL", "SOCIAL", 6, 0);
    }
}
