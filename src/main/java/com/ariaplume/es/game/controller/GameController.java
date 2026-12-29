package com.ariaplume.es.game.controller;

import com.ariaplume.es.common.result.Result;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.service.GameService;
import com.ariaplume.es.game.vo.ActionLogVO;
import com.ariaplume.es.game.vo.AvailableActionVO;
import com.ariaplume.es.game.vo.CheckLogDetailVO;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.map.vo.MapCellVO;
import com.ariaplume.es.partner.vo.PlayerPartnerListResponse;
import com.ariaplume.es.quest.vo.PlayerQuestListResponse;
import com.ariaplume.es.quest.vo.QuestOfferListResponse;
import com.ariaplume.es.shop.vo.CurrentShopResponse;
import com.ariaplume.es.shop.vo.PlayerInventoryResponse;
import com.ariaplume.es.work.vo.CurrentWorkResponse;
import com.ariaplume.es.rule.check.PendingCheckService;
import com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest;
import com.ariaplume.es.rule.check.vo.CheckRollResponse;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class GameController {

    private final GameService gameService;
    private final PendingCheckService pendingCheckService;
    private final com.ariaplume.es.game.engine.check.EngineCheckFacade engineChecks;

    public GameController(GameService gameService,
                          PendingCheckService pendingCheckService,com.ariaplume.es.game.engine.check.EngineCheckFacade engineChecks) {
        this.gameService = gameService;
        this.pendingCheckService = pendingCheckService;
        this.engineChecks = engineChecks;
    }

    @GetMapping("/api/v1/games/{gameId}/player-view")
    public Result<PlayerViewResponse> getPlayerView(
            @PathVariable Long gameId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.getPlayerView(gameId, authorizationHeader));
    }

    @GetMapping("/api/v1/games/{gameId}/players/{playerId}/public-detail")
    public Result<com.ariaplume.es.game.vo.PlayerPublicDetailVO> getPlayerPublicDetail(
            @PathVariable Long gameId,
            @PathVariable Long playerId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.getPlayerPublicDetail(gameId, playerId, authorizationHeader));
    }

    @GetMapping("/api/v1/games/{gameId}/action-logs")
    public Result<List<ActionLogVO>> getActionLogs(
            @PathVariable Long gameId,
            @RequestParam(value = "limit", required = false) Integer limit,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.getActionLogs(gameId, limit, authorizationHeader));
    }

    @GetMapping("/api/v1/games/{gameId}/check-logs")
    public Result<List<CheckLogDetailVO>> getCheckLogs(
            @PathVariable Long gameId,
            @RequestParam(value = "limit", required = false) Integer limit,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.getCheckLogs(gameId, limit, authorizationHeader));
    }

    @GetMapping("/api/v1/games/{gameId}/work/current")
    public Result<CurrentWorkResponse> getCurrentWork(
            @PathVariable Long gameId,
            @RequestParam("playerId") Long playerId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.getCurrentWork(gameId, playerId, authorizationHeader));
    }

    @GetMapping("/api/v1/games/{gameId}/shop/current")
    public Result<CurrentShopResponse> getCurrentShop(
            @PathVariable Long gameId,
            @RequestParam("playerId") Long playerId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.getCurrentShop(gameId, playerId, authorizationHeader));
    }

    @GetMapping("/api/v1/games/{gameId}/items")
    public Result<PlayerInventoryResponse> getPlayerInventory(
            @PathVariable Long gameId,
            @RequestParam("playerId") Long playerId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.getPlayerInventory(gameId, playerId, authorizationHeader));
    }

    @GetMapping("/api/v1/games/{gameId}/quests")
    public Result<PlayerQuestListResponse> getPlayerQuests(
            @PathVariable Long gameId,
            @RequestParam("playerId") Long playerId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.getPlayerQuests(gameId, playerId, authorizationHeader));
    }

    @GetMapping("/api/v1/games/{gameId}/quest-offers")
    public Result<QuestOfferListResponse> getQuestOffers(
            @PathVariable Long gameId,
            @RequestParam("playerId") Long playerId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.getQuestOffers(gameId, playerId, authorizationHeader));
    }

    @GetMapping("/api/v1/games/{gameId}/partners")
    public Result<PlayerPartnerListResponse> getPlayerPartners(
            @PathVariable Long gameId,
            @RequestParam("playerId") Long playerId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.getPlayerPartners(gameId, playerId, authorizationHeader));
    }

    @GetMapping("/api/v1/games/{gameId}/available-actions")
    public Result<List<AvailableActionVO>> getAvailableActions(
            @PathVariable Long gameId,
            @RequestParam("playerId") Long playerId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.getAvailableActions(gameId, playerId, authorizationHeader));
    }

    @GetMapping("/api/v1/games/{gameId}/players/{playerId}/movable-cells")
    public Result<List<MapCellVO>> getMovableCells(
            @PathVariable Long gameId,
            @PathVariable Long playerId,
            @RequestParam(defaultValue = "MOVE_ONE_STEP") String actionType,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.getMovableCells(gameId, playerId, authorizationHeader,actionType));
    }

    @PostMapping("/api/v1/games/{gameId}/players/{playerId}/connection")
    public Result<PlayerViewResponse> updatePlayerConnection(
            @PathVariable Long gameId,
            @PathVariable Long playerId,
            @RequestParam("connected") Boolean connected,
            @RequestBody(required = false) com.ariaplume.es.game.dto.PlayerConnectionRequest request,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.updatePlayerConnection(gameId, playerId, connected, request, authorizationHeader));
    }

    @PostMapping("/api/v1/games/{gameId}/actions")
    public Result<GameActionResponse> submitAction(
            @PathVariable Long gameId,
            @Valid @RequestBody GameActionRequest request,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(gameService.submitAction(gameId, request, authorizationHeader));
    }

    @GetMapping("/api/v1/games/{gameId}/checks/pending")
    public Result<PendingCheckVO> getPendingCheck(
            @PathVariable Long gameId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(pendingCheckService.getPendingCheck(gameId, authorizationHeader));
    }
    @GetMapping("/api/v1/games/{gameId}/checks/preview")
    public Result<java.util.Map<String,Object>> previewCheck(@PathVariable Long gameId,@RequestParam String actionType,
            @RequestParam(required=false) Long questId,@RequestParam(required=false) Long playerQuestId,
            @RequestParam(required=false) Long targetCellId,@RequestParam(required=false) String attributeType,
            @RequestHeader(value="Authorization",required=false) String authorization){return Result.success(engineChecks.preview(gameId,actionType,questId,playerQuestId,targetCellId,attributeType,authorization));}

    @PostMapping("/api/v1/games/{gameId}/checks/{checkId}/roll")
    public Result<CheckRollResponse> submitCheckRoll(
            @PathVariable Long gameId,
            @PathVariable Long checkId,
            @Valid @RequestBody SubmitCheckRollRequest request,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(pendingCheckService.submitRoll(gameId, checkId, request, authorizationHeader));
    }
    @PostMapping("/api/v1/games/{gameId}/checks/{checkId}/draw")
    public Result<PendingCheckVO> drawServerDice(@PathVariable Long gameId,@PathVariable Long checkId,
            @Valid @RequestBody com.ariaplume.es.rule.check.dto.ServerDiceRequest request,
            @RequestHeader(value="Authorization",required=false) String authorization){return Result.success(engineChecks.draw(gameId,checkId,request,authorization));}
    @PostMapping("/api/v1/games/{gameId}/checks/{checkId}/confirm")
    public Result<CheckRollResponse> confirmServerDice(@PathVariable Long gameId,@PathVariable Long checkId,
            @Valid @RequestBody com.ariaplume.es.rule.check.dto.ServerDiceRequest request,
            @RequestHeader(value="Authorization",required=false) String authorization){return Result.success(engineChecks.confirm(gameId,checkId,request,authorization));}
    @PostMapping("/api/v1/games/{gameId}/checks/{checkId}/reroll")
    public Result<PendingCheckVO> requestCheckReroll(@PathVariable Long gameId,@PathVariable Long checkId,
            @Valid @RequestBody com.ariaplume.es.rule.check.dto.RequestCheckReroll request,
            @RequestHeader(value="Authorization",required=false) String authorizationHeader) {
        return Result.success(engineChecks.reroll(gameId,checkId,request,authorizationHeader));
    }
}
