package com.gaas.threeKingdoms.controller;



import com.gaas.threeKingdoms.controller.dto.*;
import com.gaas.threeKingdoms.presenter.*;
import com.gaas.threeKingdoms.usecase.*;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@CrossOrigin
public class GameController {

    private final StartGameUseCase startGameUseCase;
    private final DiscardCardUseCase discardCardUseCase;
    private final FinishActionUseCase finishActionUseCase;
    private final MonarchChooseGeneralUseCase monarchChooseGeneralUseCase;
    private final OthersChoosePlayerGeneralUseCase othersChoosePlayerGeneralUseCase;
    private final PlayCardUseCase playCardUseCase;
    private final PlayWardCardUseCase playWardCardUseCase;
    private final FindGameByIdUseCase findGameUseCase;
    private final UseEquipmentUseCase useEquipmentUseCase;
    private final ChooseHorseUseCase chooseHorseUseCase;
    private final UseBorrowedSwordEffectUseCase useBorrowedSwordEffectUseCase;
    private final UseDismantleUseCase useDismantleUseCase;
    private final ChooseCardFromBountifulHarvestUseCase chooseCardFromBountifulHarvestUseCase;
    private final UseSnatchUseCase useSnatchUseCase;
    private final ActivateYinYangSwordsUseCase activateYinYangSwordsUseCase;
    private final UseYinYangSwordsEffectUseCase useYinYangSwordsEffectUseCase;
    private final UseGreenDragonCrescentBladeEffectUseCase useGreenDragonCrescentBladeEffectUseCase;
    private final UseStonePiercingAxeEffectUseCase useStonePiercingAxeEffectUseCase;
    private final UseJianXiongEffectUseCase useJianXiongEffectUseCase;
    private final UseHuJiaEffectUseCase useHuJiaEffectUseCase;
    private final UseSkillEffectUseCase useSkillEffectUseCase;
    private final UseViperSpearKillUseCase useViperSpearKillUseCase;
    private final UseHeavenlyDoubleHalberdKillUseCase useHeavenlyDoubleHalberdKillUseCase;

    @Autowired
    private WebSocketBroadCast webSocketBroadCast;

    @Autowired
    private SimpMessagingTemplate template;


    @PostMapping("/api/games")
    public ResponseEntity<?> createGame(@RequestBody GameRequest gameRequest) {
        CreateGamePresenter createGamePresenter = new CreateGamePresenter();
        GetGeneralCardPresenter getMonarchGeneralCardPresenter = new GetGeneralCardPresenter();
        startGameUseCase.execute(gameRequest.toUseCaseRequest(), createGamePresenter, getMonarchGeneralCardPresenter);
        webSocketBroadCast.pushCreateGameEventToAllPlayers(createGamePresenter);
        webSocketBroadCast.pushMonarchGetGeneralCardsEvent(getMonarchGeneralCardPresenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @GetMapping("/api/games/{gameId}")
    public ResponseEntity<?> findGameById(@RequestParam String playerId, @PathVariable String gameId) {
        FindGamePresenter findGamePresenter = new FindGamePresenter();
        findGameUseCase.findGameById(gameId, playerId, findGamePresenter);
        webSocketBroadCast.pushFindGameEvent(findGamePresenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:monarchChooseGeneral")
    public ResponseEntity<?> chooseGeneralByMonarch(@PathVariable String gameId, @RequestBody ChooseGeneralRequest request) {
        MonarchChooseGeneralCardPresenter monarchChooseGeneralCardPresenter = new MonarchChooseGeneralCardPresenter();
        GeneralSelectionStatusPresenter selectionStatusPresenter = new GeneralSelectionStatusPresenter();
        monarchChooseGeneralUseCase.execute(gameId, request.toMonarchChooseGeneralRequest(), monarchChooseGeneralCardPresenter, selectionStatusPresenter);
        webSocketBroadCast.pushMonarchChooseGeneralsCardEvent(monarchChooseGeneralCardPresenter);
        webSocketBroadCast.pushGeneralSelectionStatusEvent(selectionStatusPresenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:otherChooseGeneral")
    public ResponseEntity<?> chooseGeneralByOthers(@PathVariable String gameId, @RequestBody ChooseGeneralRequest request) {
        InitialEndPresenter initialEndPresenter = new InitialEndPresenter();
        RoundStartPresenter roundStartPresenter = new RoundStartPresenter();
        GeneralSelectionStatusPresenter selectionStatusPresenter = new GeneralSelectionStatusPresenter();
        othersChoosePlayerGeneralUseCase.execute(gameId, request.toMonarchChooseGeneralRequest(), initialEndPresenter, roundStartPresenter, selectionStatusPresenter);
        // 進度先推（選將中；最後一位時 allSelected=true），再推開局事件
        webSocketBroadCast.pushGeneralSelectionStatusEvent(selectionStatusPresenter);
        webSocketBroadCast.pushInitialEndEvent(initialEndPresenter);
        webSocketBroadCast.pushPlayerTakeTurnEvent(roundStartPresenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:playCard")
    public ResponseEntity<?> playerPlayCard(@PathVariable String gameId, @RequestBody PlayCardRequest playRequest) {
        PlayCardPresenter playCardPresenter = new PlayCardPresenter();
        playCardUseCase.execute(gameId,playRequest.toPlayCardRequest(),playCardPresenter);
        webSocketBroadCast.pushPlayerCardEvent(playCardPresenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:finishAction")
    public ResponseEntity<?> finishAction(@PathVariable String gameId, @RequestBody FinishRoundRequest finishRoundRequest) {
        FinishActionPresenter finishActionPresenter = new FinishActionPresenter();
        finishActionUseCase.execute(gameId,finishRoundRequest.getPlayerId(), finishActionPresenter);
        webSocketBroadCast.pushFinishActionEvent(finishActionPresenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:discardCards")
    public ResponseEntity<?> discardCards(@PathVariable String gameId, @RequestBody JsonNode body) {
        DiscardCardRequest request = DiscardCardRequest.from(body);
        DiscardPresenter discardPresenter = new DiscardPresenter();
        discardCardUseCase.execute(gameId, request.getPlayerId(), request.getCardIds(), discardPresenter);
        webSocketBroadCast.pushDiscardEvent(discardPresenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:useEquipmentEffect")
    public ResponseEntity<?> playerUseEquipmentEffect(@PathVariable String gameId, @RequestBody UseEquipmentRequest useEquipmentRequest) {
        UseEquipmentEffectPresenter equipmentEffectPresenter = new UseEquipmentEffectPresenter();
        useEquipmentUseCase.execute(gameId,useEquipmentRequest.toUseEquipmentRequest(), equipmentEffectPresenter);
        webSocketBroadCast.pushEquipmentEffectEvent(equipmentEffectPresenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:chooseHorseCard")
    public ResponseEntity<?> playerChooseHorseCard(@PathVariable String gameId, @RequestBody ChooseHorseRequest chooseHorseRequest) {
        ChooseHorsePresenter chooseHorsePresenter = new ChooseHorsePresenter();
        chooseHorseUseCase.execute(gameId, chooseHorseRequest.toChooseHorseRequest(), chooseHorsePresenter);
        webSocketBroadCast.pushChooseHorseEvent(chooseHorsePresenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:useBorrowedSwordEffect")
    public ResponseEntity<?> playerUseBorrowedSwordEffect(@PathVariable String gameId, @RequestBody UseBorrowedSwordRequest useBorrowedSwordRequest) {
        UseBorrowedSwordEffectPresenter borrowedSwordEffectPresenter = new UseBorrowedSwordEffectPresenter();
        useBorrowedSwordEffectUseCase.execute(gameId, useBorrowedSwordRequest.toUseBorrowedSwordRequest(), borrowedSwordEffectPresenter);
        webSocketBroadCast.pushUseBorrowedSwordEffectEvent(borrowedSwordEffectPresenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:useDismantleEffect")
    public ResponseEntity<?> playerUseDismantleEffect(@PathVariable String gameId, @RequestBody UseDismantleRequest useDismantleRequest) {
        UseDismantlePresenter useDismantlePresenter = new UseDismantlePresenter();
        useDismantleUseCase.execute(gameId, useDismantleRequest.toUseDismantleRequest(), useDismantlePresenter);
        webSocketBroadCast.pushUseDismantleEvent(useDismantlePresenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:useSnatchEffect")
    public ResponseEntity<?> playerUseSnatchEffect(@PathVariable String gameId, @RequestBody UseSnatchRequest useSnatchRequest) {
        UseSnatchPresenter useSnatchPresenter = new UseSnatchPresenter();
        useSnatchUseCase.execute(gameId, useSnatchRequest.toUseSnatchRequest(), useSnatchPresenter);
        webSocketBroadCast.pushUseSnatchEvent(useSnatchPresenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:activateYinYangSwords")
    public ResponseEntity<?> playerActivateYinYangSwords(@PathVariable String gameId, @RequestBody ActivateYinYangSwordsRequest request) {
        ActivateYinYangSwordsPresenter presenter = new ActivateYinYangSwordsPresenter();
        activateYinYangSwordsUseCase.execute(gameId, request.toActivateYinYangSwordsRequest(), presenter);
        webSocketBroadCast.pushActivateYinYangSwordsEvent(presenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:useYinYangSwordsEffect")
    public ResponseEntity<?> playerUseYinYangSwordsEffect(@PathVariable String gameId, @RequestBody UseYinYangSwordsEffectRequest request) {
        UseYinYangSwordsEffectPresenter presenter = new UseYinYangSwordsEffectPresenter();
        useYinYangSwordsEffectUseCase.execute(gameId, request.toUseYinYangSwordsEffectRequest(), presenter);
        webSocketBroadCast.pushUseYinYangSwordsEffectEvent(presenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:useGreenDragonCrescentBladeEffect")
    public ResponseEntity<?> playerUseGreenDragonCrescentBladeEffect(@PathVariable String gameId, @RequestBody UseGreenDragonCrescentBladeEffectRequest request) {
        UseGreenDragonCrescentBladeEffectPresenter presenter = new UseGreenDragonCrescentBladeEffectPresenter();
        useGreenDragonCrescentBladeEffectUseCase.execute(gameId, request.toUseGreenDragonCrescentBladeEffectRequest(), presenter);
        webSocketBroadCast.pushUseGreenDragonCrescentBladeEffectEvent(presenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:useStonePiercingAxeEffect")
    public ResponseEntity<?> playerUseStonePiercingAxeEffect(@PathVariable String gameId, @RequestBody UseStonePiercingAxeEffectRequest request) {
        UseStonePiercingAxeEffectPresenter presenter = new UseStonePiercingAxeEffectPresenter();
        useStonePiercingAxeEffectUseCase.execute(gameId, request.toUseStonePiercingAxeEffectRequest(), presenter);
        webSocketBroadCast.pushUseStonePiercingAxeEffectEvent(presenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:useJianXiongEffect")
    public ResponseEntity<?> playerUseJianXiongEffect(@PathVariable String gameId, @RequestBody UseJianXiongEffectRequest request) {
        UseJianXiongEffectPresenter presenter = new UseJianXiongEffectPresenter();
        useJianXiongEffectUseCase.execute(gameId, request.toUseJianXiongEffectRequest(), presenter);
        webSocketBroadCast.pushUseJianXiongEffectEvent(presenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:useSkillEffect")
    public ResponseEntity<?> playerUseSkillEffect(@PathVariable String gameId, @RequestBody UseSkillEffectRequest request) {
        UseSkillEffectPresenter presenter = new UseSkillEffectPresenter();
        useSkillEffectUseCase.execute(gameId, request.toUseSkillEffectRequest(), presenter);
        webSocketBroadCast.pushUseSkillEffectEvent(presenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:useHuJiaEffect")
    public ResponseEntity<?> playerUseHuJiaEffect(@PathVariable String gameId, @RequestBody UseHuJiaEffectRequest request) {
        UseHuJiaEffectPresenter presenter = new UseHuJiaEffectPresenter();
        useHuJiaEffectUseCase.execute(gameId, request.toUseHuJiaEffectRequest(), presenter);
        webSocketBroadCast.pushUseHuJiaEffectEvent(presenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:useViperSpearKill")
    public ResponseEntity<?> playerUseViperSpearKill(@PathVariable String gameId, @RequestBody UseViperSpearKillRequest request) {
        UseViperSpearKillPresenter presenter = new UseViperSpearKillPresenter();
        useViperSpearKillUseCase.execute(gameId, request.toUseViperSpearKillRequest(), presenter);
        webSocketBroadCast.pushUseViperSpearKillEvent(presenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:useHeavenlyDoubleHalberdKill")
    public ResponseEntity<?> playerUseHeavenlyDoubleHalberdKill(@PathVariable String gameId, @RequestBody UseHeavenlyDoubleHalberdKillRequest request) {
        UseHeavenlyDoubleHalberdKillPresenter presenter = new UseHeavenlyDoubleHalberdKillPresenter();
        useHeavenlyDoubleHalberdKillUseCase.execute(gameId, request.toUseHeavenlyDoubleHalberdKillRequest(), presenter);
        webSocketBroadCast.pushUseHeavenlyDoubleHalberdKillEvent(presenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:chooseCardFromBountifulHarvest")
    public ResponseEntity<?> playerChooseCardFromBountifulHarvest(@PathVariable String gameId, @RequestBody ChooseCardFromBountifulHarvestRequest chooseCardFromBountifulHarvestRequest) {
        ChooseCardFromBountifulHarvestPresenter chooseCardFromBountifulHarvestPresenter = new ChooseCardFromBountifulHarvestPresenter();
        chooseCardFromBountifulHarvestUseCase.execute(gameId, chooseCardFromBountifulHarvestRequest.toChooseCardFromBountifulHarvestRequest(), chooseCardFromBountifulHarvestPresenter);
        webSocketBroadCast.pushChooseCardFromBountifulHarvest(chooseCardFromBountifulHarvestPresenter);
        return ResponseEntity.ok(HttpStatus.OK);
    }

    @PostMapping("/api/games/{gameId}/player:playWardCard")
    public ResponseEntity<?> playerPlayWardCard(@PathVariable String gameId, @RequestBody PlayWardCardRequest playWardCardRequest) {
        PlayWardCardPresenter playWarCardPresenter = new PlayWardCardPresenter();
        playWardCardUseCase.execute(gameId, playWardCardRequest.toPlayWardCardRequest(), playWarCardPresenter);
        webSocketBroadCast.pushPlayWardCardEvent(playWarCardPresenter);
        return ResponseEntity.ok().build();
    }
}
