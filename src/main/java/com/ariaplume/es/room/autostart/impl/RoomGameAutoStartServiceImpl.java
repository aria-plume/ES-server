package com.ariaplume.es.room.autostart.impl;

import com.ariaplume.es.character.constant.CharacterConstants;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.investigation.service.InvestigationCardDeckService;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.room.autostart.RoomGameAutoStartService;
import com.ariaplume.es.room.constant.RoomConstants;
import com.ariaplume.es.room.entity.Room;
import com.ariaplume.es.room.entity.RoomMember;
import com.ariaplume.es.room.mapper.RoomMapper;
import com.ariaplume.es.room.mapper.RoomMemberMapper;
import com.ariaplume.es.shop.entity.GameItemCard;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.entity.ShopShelfItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.ShopShelfMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class RoomGameAutoStartServiceImpl implements RoomGameAutoStartService {

    @org.springframework.beans.factory.annotation.Autowired
    private com.ariaplume.es.game.engine.EngineInitializer engineInitializer;

    private static final int DEFAULT_SHOP_ITEM_COUNT = 3;
    private static final String SHOP_CELL_TAG = "SHOP";
    private static final String START_CELL_TAG = "START";

    private final RoomMapper roomMapper;
    private final RoomMemberMapper roomMemberMapper;
    private final CharacterConfigMapper characterConfigMapper;
    private final GameSessionMapper gameSessionMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameItemCardMapper gameItemCardMapper;
    private final ItemConfigMapper itemConfigMapper;
    private final ShopShelfMapper shopShelfMapper;
    private final MapCellMapper mapCellMapper;
    private final InvestigationCardDeckService investigationCardDeckService;
    private final CharacterSkillService characterSkillService;

    public RoomGameAutoStartServiceImpl(RoomMapper roomMapper,
                                        RoomMemberMapper roomMemberMapper,
                                        CharacterConfigMapper characterConfigMapper,
                                        GameSessionMapper gameSessionMapper,
                                        GamePlayerMapper gamePlayerMapper,
                                        GameItemCardMapper gameItemCardMapper,
                                        ItemConfigMapper itemConfigMapper,
                                        ShopShelfMapper shopShelfMapper,
                                        MapCellMapper mapCellMapper,
                                        InvestigationCardDeckService investigationCardDeckService,
                                        CharacterSkillService characterSkillService) {
        this.roomMapper = roomMapper;
        this.roomMemberMapper = roomMemberMapper;
        this.characterConfigMapper = characterConfigMapper;
        this.gameSessionMapper = gameSessionMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameItemCardMapper = gameItemCardMapper;
        this.itemConfigMapper = itemConfigMapper;
        this.shopShelfMapper = shopShelfMapper;
        this.mapCellMapper = mapCellMapper;
        this.investigationCardDeckService = investigationCardDeckService;
        this.characterSkillService = characterSkillService;
    }

    @Override
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Long processExpiredRoom(Long roomId) {
        if (engineInitializer != null) return engineInitializer.expiredRoom(roomId);
        Room room = roomMapper.selectByIdForUpdate(roomId);
        if (room == null
                || !RoomConstants.ROOM_STATUS_CHARACTER_SELECTING.equals(room.getStatus())
                || room.getCurrentGameId() != null
                || room.getCharacterSelectionDeadline() == null) {
            return null;
        }

        List<RoomMember> members = roomMemberMapper.selectActiveRoomMembersByRoomId(roomId);
        if (members.size() < 2) {
            resetInsufficientRoom(roomId);
            return null;
        }

        Map<Long, CharacterConfig> characters = assignMissingCharacters(roomId, members);
        List<RoomMember> turnOrderMembers = new ArrayList<>(members);
        Collections.shuffle(turnOrderMembers);

        GameSession gameSession = createGameSession(turnOrderMembers.get(0).getUserId());
        initializeItemDeck(gameSession.getId());
        investigationCardDeckService.initializeDeck(gameSession.getId());
        initializeDefaultShopShelf(gameSession.getId(), gameSession.getMapConfigId());
        createGamePlayers(gameSession, turnOrderMembers, characters);

        int updatedRows = roomMapper.updateCharacterSelectingToInGame(roomId, gameSession.getId());
        if (updatedRows != 1) {
            throw new BusinessException(ErrorCode.ROOM_STATE_CONFLICT);
        }
        return gameSession.getId();
    }

    private void resetInsufficientRoom(Long roomId) {
        int updatedRows = roomMapper.resetCharacterSelectingToWaiting(roomId);
        if (updatedRows == 1) {
            roomMemberMapper.resetActiveMembersForNextGame(roomId);
        }
    }

    private Map<Long, CharacterConfig> assignMissingCharacters(Long roomId,
                                                               List<RoomMember> members) {
        List<CharacterConfig> enabledCharacters = characterConfigMapper.selectEnabledInitial();
        Map<Long, CharacterConfig> charactersById = new HashMap<>();
        for (CharacterConfig character : enabledCharacters) {
            charactersById.put(character.getId(), character);
        }

        Set<Long> occupiedCharacterIds = new HashSet<>();
        List<RoomMember> unselectedMembers = new ArrayList<>();
        for (RoomMember member : members) {
            Long selectedCharacterId = member.getSelectedCharacterId();
            if (selectedCharacterId == null) {
                unselectedMembers.add(member);
                continue;
            }
            if (!charactersById.containsKey(selectedCharacterId)) {
                throw new BusinessException(ErrorCode.CHARACTER_NOT_INITIAL);
            }
            if (!occupiedCharacterIds.add(selectedCharacterId)) {
                throw new BusinessException(ErrorCode.ROOM_CHARACTER_DUPLICATED);
            }
        }

        List<CharacterConfig> remainingCharacters = enabledCharacters.stream()
                .filter(character -> !occupiedCharacterIds.contains(character.getId()))
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        if (remainingCharacters.size() < unselectedMembers.size()) {
            throw new BusinessException(ErrorCode.ROOM_INITIAL_CHARACTERS_NOT_ENOUGH);
        }
        Collections.shuffle(remainingCharacters);

        for (int index = 0; index < unselectedMembers.size(); index++) {
            RoomMember member = unselectedMembers.get(index);
            CharacterConfig character = remainingCharacters.get(index);
            try {
                int updatedRows = roomMemberMapper.updateSelectedCharacter(
                        roomId,
                        member.getUserId(),
                        character.getId()
                );
                if (updatedRows != 1) {
                    throw new BusinessException(ErrorCode.ROOM_STATE_CONFLICT);
                }
            } catch (DuplicateKeyException exception) {
                throw new BusinessException(ErrorCode.ROOM_CHARACTER_DUPLICATED);
            }
            member.setSelectedCharacterId(character.getId());
        }
        return charactersById;
    }

    private GameSession createGameSession(Long firstTurnUserId) {
        GameSession gameSession = new GameSession();
        gameSession.setMapConfigId(1L);
        gameSession.setStatus(GameConstants.GAME_STATUS_RUNNING);
        gameSession.setCurrentRound(1);
        gameSession.setCurrentTurnUserId(firstTurnUserId);
        gameSession.setCurrentTurnSeq(1L);
        gameSession.setStateVersion(1L);
        gameSession.setWinnerUserId(null);
        gameSession.setEndedAt(null);
        gameSessionMapper.insert(gameSession);
        return gameSession;
    }

    private void createGamePlayers(GameSession gameSession,
                                   List<RoomMember> turnOrderMembers,
                                   Map<Long, CharacterConfig> charactersById) {
        MapCell startCell = mapCellMapper.selectFirstByMapAndTag(
                gameSession.getMapConfigId(),
                START_CELL_TAG
        );
        if (startCell == null) {
            startCell = mapCellMapper.selectById(1L);
        }
        if (startCell == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "当前地图没有出生点");
        }

        for (int index = 0; index < turnOrderMembers.size(); index++) {
            RoomMember member = turnOrderMembers.get(index);
            CharacterConfig character = charactersById.get(member.getSelectedCharacterId());
            if (character == null
                    || !CharacterConstants.ENABLED.equals(character.getEnabled())
                    || !CharacterConstants.CHARACTER_TYPE_INITIAL.equals(character.getCharacterType())) {
                throw new BusinessException(ErrorCode.CHARACTER_NOT_INITIAL);
            }

            GamePlayer gamePlayer = new GamePlayer();
            gamePlayer.setGameId(gameSession.getId());
            gamePlayer.setUserId(member.getUserId());
            gamePlayer.setInitialCharacterId(member.getSelectedCharacterId());
            gamePlayer.setTurnOrder(index + 1);
            gamePlayer.setCurrentCellId(startCell.getId());
            gamePlayer.setCoins(0);
            gamePlayer.setPrestige(0);
            gamePlayer.setCurrentSpeedPoints(character.getAttrSpeed());
            gamePlayer.setCurrentSocialPoints(character.getAttrSocial());
            gamePlayer.setIsConnected(1);
            gamePlayerMapper.insert(gamePlayer);
            characterSkillService.initializeStartGameSkill(gameSession, gamePlayer);
        }
    }

    private void initializeItemDeck(Long gameId) {
        if (gameItemCardMapper.countByGameId(gameId) == 0) {
            gameItemCardMapper.insertInitialDeckCards(gameId);
        }
    }

    private void initializeDefaultShopShelf(Long gameId, Long mapConfigId) {
        for (MapCell mapCell : mapCellMapper.selectByMapId(mapConfigId)) {
            if (hasInteractionTag(mapCell, SHOP_CELL_TAG)) {
                initializeShopShelf(gameId, mapCell.getId());
            }
        }
    }

    private void initializeShopShelf(Long gameId, Long cellId) {
        List<ShopShelfItem> existingItems = shopShelfMapper.selectShelfItems(gameId, cellId);
        for (int slotNo = existingItems.size() + 1; slotNo <= DEFAULT_SHOP_ITEM_COUNT; slotNo++) {
            GameItemCard itemCard = drawItemCard(gameId);
            if (itemCard == null) {
                return;
            }
            ItemConfig itemConfig = itemConfigMapper.selectById(itemCard.getItemId());
            if (itemConfig == null) {
                gameItemCardMapper.discardCard(itemCard.getId(), "INVALID_CONFIG");
                continue;
            }
            shopShelfMapper.insertShelfItem(gameId, cellId, slotNo, itemConfig.getId(), itemCard.getId());
            int currentSlotNo = slotNo;
            ShopShelfItem shelfItem = shopShelfMapper.selectShelfItems(gameId, cellId).stream()
                    .filter(item -> currentSlotNo == item.getSlotNo())
                    .findFirst()
                    .orElse(null);
            if (shelfItem != null) {
                gameItemCardMapper.moveToShelf(itemCard.getId(), shelfItem.getShelfSlotId());
            }
        }
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }
        for (String tag : cell.getInteractionTags().split(",")) {
            if (expectedTag.equalsIgnoreCase(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private GameItemCard drawItemCard(Long gameId) {
        GameItemCard itemCard = gameItemCardMapper.selectRandomDeckCard(gameId);
        if (itemCard != null) {
            return itemCard;
        }
        gameItemCardMapper.reshuffleDiscardIntoDeck(gameId);
        return gameItemCardMapper.selectRandomDeckCard(gameId);
    }
}
