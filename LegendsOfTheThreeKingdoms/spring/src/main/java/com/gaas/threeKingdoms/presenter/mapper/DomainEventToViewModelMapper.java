package com.gaas.threeKingdoms.presenter.mapper;

import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.presenter.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

public class DomainEventToViewModelMapper {

    private final Map<Class<? extends DomainEvent>, Function<DomainEvent, ViewModel<?>>> eventToViewModelMappers;

    public DomainEventToViewModelMapper() {
        eventToViewModelMappers = new HashMap<>();

        eventToViewModelMappers.put(PlayCardEvent.class, event -> {
            PlayCardEvent playCardEvent = (PlayCardEvent) event;
            return new PlayCardPresenter.PlayCardViewModel(
                    new PlayCardPresenter.PlayCardDataViewModel(
                            playCardEvent.getPlayerId(),
                            playCardEvent.getTargetPlayerId(),
                            playCardEvent.getCardId(),
                            playCardEvent.getPlayType()
                    ), playCardEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(PlayerDamagedEvent.class, event -> {
            PlayerDamagedEvent playerDamagedEvent = (PlayerDamagedEvent) event;
            return new PlayCardPresenter.PlayerDamagedViewModel(
                    new PlayCardPresenter.PlayerDamagedDataViewModel(
                            playerDamagedEvent.getPlayerId(),
                            playerDamagedEvent.getFrom(),
                            playerDamagedEvent.getTo()
                    ), playerDamagedEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(AskKillEvent.class, event -> {
            AskKillEvent askKillEvent = (AskKillEvent) event;
            return new PlayCardPresenter.AskKillViewModel(
                    new PlayCardPresenter.AskKillDataViewModel(
                            askKillEvent.getPlayerId()
                    ), askKillEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(AskDodgeEvent.class, event -> {
            AskDodgeEvent askDodgeEvent = (AskDodgeEvent) event;
            return new PlayCardPresenter.AskDodgeViewModel(
                    new PlayCardPresenter.AskDodgeDataViewModel(
                            askDodgeEvent.getPlayerId()
                    ), askDodgeEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(FinishActionEvent.class, event -> {
            FinishActionEvent finishActionEvent = (FinishActionEvent) event;
            return new FinishActionPresenter.FinishActionViewModel(
                    new FinishActionPresenter.FinishActionDataViewModel(finishActionEvent.getPlayerId())
            );
        });

        eventToViewModelMappers.put(RoundStartEvent.class, event -> new RoundStartPresenter.RoundStartViewModel());

        eventToViewModelMappers.put(JudgementEvent.class, event -> new RoundStartPresenter.JudgementViewModel());

        eventToViewModelMappers.put(NotifyDiscardEvent.class, event -> {
            NotifyDiscardEvent notifyEvent = (NotifyDiscardEvent) event;
            FinishActionPresenter.NotifyDiscardDataViewModel dataViewModel = new FinishActionPresenter.NotifyDiscardDataViewModel(
                    notifyEvent.getDiscardCount(), notifyEvent.getDiscardPlayerId());
            return new FinishActionPresenter.NotifyDiscardViewModel(dataViewModel);
        });
        eventToViewModelMappers.put(ContentmentEvent.class, event -> {
            ContentmentEvent contentmentEvent = (ContentmentEvent) event;
            FinishActionPresenter.ContentmentDataViewModel dataViewModel = new FinishActionPresenter.ContentmentDataViewModel(
                    contentmentEvent.getPlayerId(), contentmentEvent.getDrawCardId(), contentmentEvent.isSuccess());
            return new FinishActionPresenter.ContentmentViewModel(dataViewModel, contentmentEvent.getMessage());
        });
        eventToViewModelMappers.put(RoundEndEvent.class, event -> new FinishActionPresenter.RoundEndViewModel());

        eventToViewModelMappers.put(RemoveHorseEvent.class, event -> {
            RemoveHorseEvent removeHorseEvent = (RemoveHorseEvent) event;
            return new ChooseHorsePresenter.RemoveHorseViewModel(
                    new ChooseHorsePresenter.RemoveHorseDataViewModel(
                            removeHorseEvent.getPlayerId(),
                            removeHorseEvent.getMountCardId()
                    )
            );
        });

        eventToViewModelMappers.put(PlayerDyingEvent.class, event -> {
            PlayerDyingEvent playerDyingEvent = (PlayerDyingEvent) event;
            return new PlayCardPresenter.PlayerDyingViewModel(
                    new PlayCardPresenter.PlayerDyingDataViewModel(
                            playerDyingEvent.getPlayerId()
                    ), playerDyingEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(AskPeachEvent.class, event -> {
            AskPeachEvent askPeachEvent = (AskPeachEvent) event;
            return new PlayCardPresenter.AskPeachViewModel(
                    new PlayCardPresenter.AskPeachDataViewModel(
                            askPeachEvent.getPlayerId(), askPeachEvent.getDyingPlayerId()
                    ), askPeachEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(SettlementEvent.class, event -> {
            SettlementEvent settlementEvent = (SettlementEvent) event;
            return new PlayCardPresenter.SettlementViewModel(
                    new PlayCardPresenter.SettlementDataViewModel(
                            settlementEvent.getPlayerId(), settlementEvent.getRole().getRoleName()
                    ), settlementEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(GameOverEvent.class, event -> {
            GameOverEvent gameOverEvent = (GameOverEvent) event;
            return new PlayCardPresenter.GameOverViewModel(
                    new PlayCardPresenter.GameOverDataViewModel(gameOverEvent.getWinners())
            );
        });

        eventToViewModelMappers.put(PeachEvent.class, event -> {
            PeachEvent peachEvent = (PeachEvent) event;
            PlayCardPresenter.PeachDataViewModel dataViewModel = new PlayCardPresenter.PeachDataViewModel(
                    peachEvent.getPlayerId(),
                    peachEvent.getFrom(),
                    peachEvent.getTo()
            );
            return new PlayCardPresenter.PeachViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(BorrowedSwordEvent.class, event -> {
            BorrowedSwordEvent borrowedSwordEvent = (BorrowedSwordEvent) event;
            UseBorrowedSwordEffectPresenter.BorrowedSwordDataViewModel dataViewModel =
                    new UseBorrowedSwordEffectPresenter.BorrowedSwordDataViewModel(
                            borrowedSwordEvent.getCardId(),
                            borrowedSwordEvent.getBorrowedPlayerId(),
                            borrowedSwordEvent.getAttackTargetPlayerId()
                    );
            return new UseBorrowedSwordEffectPresenter.BorrowedSwordViewModel(dataViewModel, borrowedSwordEvent.getMessage());
        });

        eventToViewModelMappers.put(BorrowedSwordTargetEvent.class, event -> {
            BorrowedSwordTargetEvent targetEvent = (BorrowedSwordTargetEvent) event;
            UseBorrowedSwordEffectPresenter.BorrowedSwordTargetDataViewModel dataViewModel =
                    new UseBorrowedSwordEffectPresenter.BorrowedSwordTargetDataViewModel(
                            targetEvent.getCardId(),
                            targetEvent.getPlayerId(),
                            targetEvent.getBorrowedPlayerId(),
                            targetEvent.getAttackTargetPlayerId());
            return new UseBorrowedSwordEffectPresenter.BorrowedSwordTargetViewModel(dataViewModel, targetEvent.getMessage());
        });

        eventToViewModelMappers.put(WeaponUsurpationEvent.class, event -> {
            WeaponUsurpationEvent weaponUsurpationEvent = (WeaponUsurpationEvent) event;
            UseBorrowedSwordEffectPresenter.WeaponUsurpationDataViewModel dataViewModel =
                    new UseBorrowedSwordEffectPresenter.WeaponUsurpationDataViewModel(
                            weaponUsurpationEvent.getGivenWeaponPlayerId(),
                            weaponUsurpationEvent.getTakenWeaponPlayerId(),
                            weaponUsurpationEvent.getWeaponCardId()
                    );
            return new UseBorrowedSwordEffectPresenter.WeaponUsurpationViewModel(dataViewModel, weaponUsurpationEvent.getMessage());
        });

        eventToViewModelMappers.put(DismantleEvent.class, event -> {
            DismantleEvent dismantleEvent = (DismantleEvent) event;
            UseDismantlePresenter.UseDismantleDataViewModel dataViewModel = new UseDismantlePresenter.UseDismantleDataViewModel(
                    dismantleEvent.getPlayerId(),
                    dismantleEvent.getTargetPlayerId(),
                    dismantleEvent.getCardId()
            );
            return new UseDismantlePresenter.UseDismantleViewModel(dataViewModel, dismantleEvent.getMessage());
        });

        eventToViewModelMappers.put(EightDiagramTacticEffectEvent.class, event -> {
            EightDiagramTacticEffectEvent tacticEffectEvent = (EightDiagramTacticEffectEvent) event;
            UseEquipmentEffectPresenter.UseEquipmentEffectDataViewModel dataViewModel = new UseEquipmentEffectPresenter.UseEquipmentEffectDataViewModel(
                    tacticEffectEvent.getDrawCardId(), tacticEffectEvent.isSuccess()
            );
            return new UseEquipmentEffectPresenter.UseEquipmentEffectViewModel(dataViewModel, tacticEffectEvent.getMessage());
        });

        eventToViewModelMappers.put(QilinBowCardEffectEvent.class, event -> {
            QilinBowCardEffectEvent qilinBowEvent = (QilinBowCardEffectEvent) event;
            UseEquipmentEffectPresenter.UseQilinBowCardEffectDataViewModel dataViewModel = new UseEquipmentEffectPresenter.UseQilinBowCardEffectDataViewModel(
                    qilinBowEvent.getMountCardId()
            );
            return new UseEquipmentEffectPresenter.UseQilinBowCardEffectViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(BlackPommelEffectEvent.class, event -> {
            BlackPommelEffectEvent blackPommelEvent = (BlackPommelEffectEvent) event;
            UseEquipmentEffectPresenter.BlackPommelEffectDataViewModel dataViewModel = new UseEquipmentEffectPresenter.BlackPommelEffectDataViewModel(
                    blackPommelEvent.getAttackerPlayerId(),
                    blackPommelEvent.getTargetPlayerId()
            );
            return new UseEquipmentEffectPresenter.BlackPommelEffectViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(AskActivateYinYangSwordsEvent.class, event -> {
            AskActivateYinYangSwordsEvent askEvent = (AskActivateYinYangSwordsEvent) event;
            UseEquipmentEffectPresenter.AskActivateYinYangSwordsDataViewModel dataViewModel = new UseEquipmentEffectPresenter.AskActivateYinYangSwordsDataViewModel(
                    askEvent.getAttackerPlayerId(),
                    askEvent.getTargetPlayerId()
            );
            return new UseEquipmentEffectPresenter.AskActivateYinYangSwordsViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(AskYinYangSwordsEffectEvent.class, event -> {
            AskYinYangSwordsEffectEvent askEvent = (AskYinYangSwordsEffectEvent) event;
            UseEquipmentEffectPresenter.AskYinYangSwordsEffectDataViewModel dataViewModel = new UseEquipmentEffectPresenter.AskYinYangSwordsEffectDataViewModel(
                    askEvent.getAttackerPlayerId(),
                    askEvent.getTargetPlayerId()
            );
            return new UseEquipmentEffectPresenter.AskYinYangSwordsEffectViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(YinYangSwordsEffectEvent.class, event -> {
            YinYangSwordsEffectEvent effectEvent = (YinYangSwordsEffectEvent) event;
            UseEquipmentEffectPresenter.YinYangSwordsEffectDataViewModel dataViewModel = new UseEquipmentEffectPresenter.YinYangSwordsEffectDataViewModel(
                    effectEvent.getAttackerPlayerId(),
                    effectEvent.getTargetPlayerId(),
                    effectEvent.getChoice().name(),
                    effectEvent.getDiscardedCardId()
            );
            return new UseEquipmentEffectPresenter.YinYangSwordsEffectViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(AskGreenDragonCrescentBladeEffectEvent.class, event -> {
            AskGreenDragonCrescentBladeEffectEvent askEvent = (AskGreenDragonCrescentBladeEffectEvent) event;
            UseEquipmentEffectPresenter.AskGreenDragonCrescentBladeEffectDataViewModel dataViewModel = new UseEquipmentEffectPresenter.AskGreenDragonCrescentBladeEffectDataViewModel(
                    askEvent.getAttackerPlayerId(),
                    askEvent.getTargetPlayerId()
            );
            return new UseEquipmentEffectPresenter.AskGreenDragonCrescentBladeEffectViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(GreenDragonCrescentBladeTriggerEvent.class, event -> {
            GreenDragonCrescentBladeTriggerEvent triggerEvent = (GreenDragonCrescentBladeTriggerEvent) event;
            UseEquipmentEffectPresenter.GreenDragonCrescentBladeTriggerDataViewModel dataViewModel = new UseEquipmentEffectPresenter.GreenDragonCrescentBladeTriggerDataViewModel(
                    triggerEvent.getAttackerPlayerId(),
                    triggerEvent.getTargetPlayerId(),
                    triggerEvent.getKillCardId()
            );
            return new UseEquipmentEffectPresenter.GreenDragonCrescentBladeTriggerViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(AskStonePiercingAxeEffectEvent.class, event -> {
            AskStonePiercingAxeEffectEvent askEvent = (AskStonePiercingAxeEffectEvent) event;
            UseEquipmentEffectPresenter.AskStonePiercingAxeEffectDataViewModel dataViewModel = new UseEquipmentEffectPresenter.AskStonePiercingAxeEffectDataViewModel(
                    askEvent.getAttackerPlayerId(),
                    askEvent.getTargetPlayerId()
            );
            return new UseEquipmentEffectPresenter.AskStonePiercingAxeEffectViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(StonePiercingAxeTriggerEvent.class, event -> {
            StonePiercingAxeTriggerEvent triggerEvent = (StonePiercingAxeTriggerEvent) event;
            UseEquipmentEffectPresenter.StonePiercingAxeTriggerDataViewModel dataViewModel = new UseEquipmentEffectPresenter.StonePiercingAxeTriggerDataViewModel(
                    triggerEvent.getAttackerPlayerId(),
                    triggerEvent.getTargetPlayerId(),
                    triggerEvent.getDiscardedCardIds()
            );
            return new UseEquipmentEffectPresenter.StonePiercingAxeTriggerViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(ViperSpearKillTriggerEvent.class, event -> {
            ViperSpearKillTriggerEvent triggerEvent = (ViperSpearKillTriggerEvent) event;
            UseEquipmentEffectPresenter.ViperSpearKillTriggerDataViewModel dataViewModel = new UseEquipmentEffectPresenter.ViperSpearKillTriggerDataViewModel(
                    triggerEvent.getAttackerPlayerId(),
                    triggerEvent.getTargetPlayerId(),
                    triggerEvent.getDiscardedCardIds()
            );
            return new UseEquipmentEffectPresenter.ViperSpearKillTriggerViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(HeavenlyDoubleHalberdKillTriggerEvent.class, event -> {
            HeavenlyDoubleHalberdKillTriggerEvent triggerEvent = (HeavenlyDoubleHalberdKillTriggerEvent) event;
            UseEquipmentEffectPresenter.HeavenlyDoubleHalberdKillTriggerDataViewModel dataViewModel = new UseEquipmentEffectPresenter.HeavenlyDoubleHalberdKillTriggerDataViewModel(
                    triggerEvent.getAttackerPlayerId(),
                    triggerEvent.getCardId(),
                    triggerEvent.getTargetPlayerIds()
            );
            return new UseEquipmentEffectPresenter.HeavenlyDoubleHalberdKillTriggerViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(AskJianXiongEffectEvent.class, event -> {
            AskJianXiongEffectEvent askEvent = (AskJianXiongEffectEvent) event;
            UseJianXiongEffectPresenter.AskJianXiongEffectDataViewModel dataViewModel = new UseJianXiongEffectPresenter.AskJianXiongEffectDataViewModel(
                    askEvent.getPlayerId(),
                    askEvent.getSourceCardIds()
            );
            return new UseJianXiongEffectPresenter.AskJianXiongEffectViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(JianXiongEffectEvent.class, event -> {
            JianXiongEffectEvent jxEvent = (JianXiongEffectEvent) event;
            UseJianXiongEffectPresenter.JianXiongEffectDataViewModel dataViewModel = new UseJianXiongEffectPresenter.JianXiongEffectDataViewModel(
                    jxEvent.getPlayerId(),
                    jxEvent.getSourceCardIds(),
                    jxEvent.isTaken()
            );
            return new UseJianXiongEffectPresenter.JianXiongEffectViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(AskSkillEffectEvent.class, event -> {
            AskSkillEffectEvent askEvent = (AskSkillEffectEvent) event;
            UseSkillEffectPresenter.AskSkillEffectDataViewModel dataViewModel = new UseSkillEffectPresenter.AskSkillEffectDataViewModel(
                    askEvent.getSkillName(), askEvent.getPlayerId(),
                    askEvent.getDataCardIds(), askEvent.getDataPlayerId(), askEvent.getOptions());
            // 帶 domain event 的具體問題（如剛烈第二段問的是棄兩張或受傷，不是要不要發動）
            return new UseSkillEffectPresenter.AskSkillEffectViewModel(dataViewModel, askEvent.getMessage());
        });

        eventToViewModelMappers.put(SkillEffectEvent.class, event -> {
            SkillEffectEvent skillEvent = (SkillEffectEvent) event;
            UseSkillEffectPresenter.SkillEffectDataViewModel dataViewModel = new UseSkillEffectPresenter.SkillEffectDataViewModel(
                    skillEvent.getSkillName(), skillEvent.getPlayerId(), skillEvent.isAccepted(),
                    skillEvent.getDataCardIds(), skillEvent.getDataPlayerId());
            // 帶 domain event 的具體結算訊息（如「剛烈判定紅桃，未生效」，issue #235）
            return new UseSkillEffectPresenter.SkillEffectViewModel(dataViewModel, skillEvent.getMessage());
        });

        eventToViewModelMappers.put(AskHuJiaEffectEvent.class, event -> {
            AskHuJiaEffectEvent askEvent = (AskHuJiaEffectEvent) event;
            UseHuJiaEffectPresenter.AskHuJiaEffectDataViewModel dataViewModel = new UseHuJiaEffectPresenter.AskHuJiaEffectDataViewModel(
                    askEvent.getPlayerId(),
                    askEvent.getCaoCaoPlayerId(),
                    askEvent.getDodgeCardIdsInHand()
            );
            return new UseHuJiaEffectPresenter.AskHuJiaEffectViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(HuJiaEffectEvent.class, event -> {
            HuJiaEffectEvent huJiaEvent = (HuJiaEffectEvent) event;
            UseHuJiaEffectPresenter.HuJiaEffectDataViewModel dataViewModel = new UseHuJiaEffectPresenter.HuJiaEffectDataViewModel(
                    huJiaEvent.getPlayerId(),
                    huJiaEvent.getCaoCaoPlayerId(),
                    huJiaEvent.isAccepted(),
                    huJiaEvent.getDodgeCardId()
            );
            return new UseHuJiaEffectPresenter.HuJiaEffectViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(AskChooseTargetCardEvent.class, event -> {
            AskChooseTargetCardEvent askEvent = (AskChooseTargetCardEvent) event;
            return new PlayCardPresenter.AskChooseTargetCardViewModel(
                    askEvent.getName(),
                    new PlayCardPresenter.AskChooseTargetCardDataViewModel(
                            askEvent.getPlayerId(),
                            askEvent.getTargetPlayerId(),
                            askEvent.getCardId(),
                            askEvent.getHandCardCount(),
                            askEvent.getEquipmentCardIds(),
                            askEvent.getDelayScrollCardIds()
                    ), askEvent.getMessage());
        });

        eventToViewModelMappers.put(AskChooseMountCardEvent.class, event -> {
            AskChooseMountCardEvent askChooseMountEvent = (AskChooseMountCardEvent) event;
            UseEquipmentEffectPresenter.AskChooseMountCardDataViewModel dataViewModel = new UseEquipmentEffectPresenter.AskChooseMountCardDataViewModel(
                    askChooseMountEvent.getChooseMountCardPlayerId(),
                    askChooseMountEvent.getTargetPlayerId(),
                    askChooseMountEvent.getMountsCardIds()
            );
            return new UseEquipmentEffectPresenter.AskChooseMountCardViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(SkipEquipmentEffectEvent.class, event -> {
            SkipEquipmentEffectEvent skipEquipmentEvent = (SkipEquipmentEffectEvent) event;
            UseEquipmentEffectPresenter.SkipEquipmentEffectDataViewModel dataViewModel = new UseEquipmentEffectPresenter.SkipEquipmentEffectDataViewModel(
                    skipEquipmentEvent.getPlayerId(),
                    skipEquipmentEvent.getCardId()
            );
            return new UseEquipmentEffectPresenter.SkipEquipmentEffectViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(AskPlayEquipmentEffectEvent.class, event -> {
            AskPlayEquipmentEffectEvent askPlayEquipmentEvent = (AskPlayEquipmentEffectEvent) event;
            PlayCardPresenter.AskPlayEquipmentEffectDataViewModel dataViewModel = new PlayCardPresenter.AskPlayEquipmentEffectDataViewModel(
                    askPlayEquipmentEvent.getPlayerId(),
                    askPlayEquipmentEvent.getEquipmentCard().getId(),
                    askPlayEquipmentEvent.getEquipmentCard().getName(),
                    askPlayEquipmentEvent.getTargetPlayerIds()
            );
            return new PlayCardPresenter.AskPlayEquipmentEffectViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(PlayEquipmentCardEvent.class, event -> {
            PlayEquipmentCardEvent playEquipmentCardEvent = (PlayEquipmentCardEvent) event;
            PlayCardPresenter.PlayEquipmentCardDataViewModel dataViewModel = new PlayCardPresenter.PlayEquipmentCardDataViewModel(
                    playEquipmentCardEvent.getPlayerId(),
                    playEquipmentCardEvent.getCardId(),
                    playEquipmentCardEvent.getDeprecatedCardId()
            );
            return new PlayCardPresenter.PlayEquipmentCardViewModel(dataViewModel);
        });

        eventToViewModelMappers.put(DiscardEvent.class, event -> {
            DiscardEvent discardEvent = (DiscardEvent) event;
            return new DiscardPresenter.DiscardViewModel(discardEvent);
        });

        eventToViewModelMappers.put(DrawCardEvent.class, event -> {
            DrawCardEvent drawCardEvent = (DrawCardEvent) event;
            RoundStartPresenter.DrawCardDataViewModel drawCardDataViewModel = new RoundStartPresenter.DrawCardDataViewModel(drawCardEvent.getSize(), drawCardEvent.getCardIds(), drawCardEvent.getDrawCardPlayerId());
            RoundStartPresenter.DrawCardViewModel drawCardViewModel = new RoundStartPresenter.DrawCardViewModel();
            drawCardViewModel.setData(drawCardDataViewModel);
            return drawCardViewModel;
        });

        eventToViewModelMappers.put(SomethingForNothingEvent.class, event -> {
            SomethingForNothingEvent somethingForNothingEvent = (SomethingForNothingEvent) event;
            return new PlayCardPresenter.SomethingForNothingViewModel(
                    new PlayCardPresenter.SomethingForNothingDataViewModel(
                            somethingForNothingEvent.getPlayerId()
                    )
            );
        });

        eventToViewModelMappers.put(PeachGardenEvent.class, event -> {
            PeachGardenEvent peachGardenEvent = (PeachGardenEvent) event;
            return new PlayCardPresenter.PeachGardenViewModel(
                    new PlayCardPresenter.PeachGardenDataViewModel(peachGardenEvent.getPlayerId(),
                            peachGardenEvent.getPeachEvents().stream()
                                    .map(peachEvent -> new PlayCardPresenter.PeachDataViewModel(peachEvent.getPlayerId(), peachEvent.getFrom(), peachEvent.getTo())).collect(Collectors.toList())),
                    peachGardenEvent.getMessage());
        });

        eventToViewModelMappers.put(BountifulHarvestEvent.class, event -> {
            BountifulHarvestEvent bountifulHarvestEvent = (BountifulHarvestEvent) event;
            return new ChooseCardFromBountifulHarvestPresenter.BountifulHarvestViewModel(
                    new ChooseCardFromBountifulHarvestPresenter.BountifulHarvestDataViewModel(
                            bountifulHarvestEvent.getNextChoosingPlayerId(),
                            bountifulHarvestEvent.getAssignmentCardIds()
                    ),
                    bountifulHarvestEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(BountifulHarvestChooseCardEvent.class, event -> {
            BountifulHarvestChooseCardEvent bountifulHarvestChooseCardEvent = (BountifulHarvestChooseCardEvent) event;
            return new ChooseCardFromBountifulHarvestPresenter.BountifulHarvestChooseCardViewModel(
                    new ChooseCardFromBountifulHarvestPresenter.BountifulHarvestChooseCardDataViewModel(
                            bountifulHarvestChooseCardEvent.getPlayerId(),
                            bountifulHarvestChooseCardEvent.getCardId()
                    ),
                    bountifulHarvestChooseCardEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(LightningTransferredEvent.class, event -> {
            LightningTransferredEvent lightningTransferredEvent = (LightningTransferredEvent) event;
            return new PlayCardPresenter.LightningTransferredViewModel(
                    new PlayCardPresenter.LightningTransferredDataViewModel(
                            lightningTransferredEvent.getSourcePlayerId(),
                            lightningTransferredEvent.getTargetPlayerId(),
                            lightningTransferredEvent.getCardId()
                    ),
                    lightningTransferredEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(LightningEvent.class, event -> {
            LightningEvent lightningEvent = (LightningEvent) event;
            return new FinishActionPresenter.LightningViewModel(
                    new FinishActionPresenter.LightningDataViewModel(
                            lightningEvent.getPlayerId(),
                            lightningEvent.getDrawCardId(),
                            lightningEvent.isSuccess()
                    ),
                    lightningEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(WaitForWardEvent.class, event -> {
            WaitForWardEvent waitForWardEvent = (WaitForWardEvent) event;
            return new PlayCardPresenter.WaitForWardViewModel(
                    new PlayCardPresenter.WaitForWardDataViewModel(
                            waitForWardEvent.getWardTriggerPlayerId(),
                            waitForWardEvent.getWardTriggerCardId(),
                            waitForWardEvent.getTargetPlayerIds()
                    ),
                    waitForWardEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(WardEvent.class, event -> {
            WardEvent wardEvent = (WardEvent) event;
            return new PlayWardCardPresenter.PlayWardCardViewModel(
                    new PlayWardCardPresenter.PlayWardCardDataViewModel(
                            wardEvent.getPlayerId(),
                            wardEvent.getCardId(),
                            wardEvent.getWardCardId()
                    ),
                    wardEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(SkipWardEvent.class, event -> {
            SkipWardEvent skipWardEvent = (SkipWardEvent) event;
            return new PlayWardCardPresenter.SkipWardCardViewModel(
                    new PlayWardCardPresenter.SkipWardCardDataViewModel(
                            skipWardEvent.getPlayerId(),
                            skipWardEvent.getSkipWardCardId()
                    ),
                    skipWardEvent.getMessage()
            );
        });

        eventToViewModelMappers.put(SnatchEvent.class, event -> {
            SnatchEvent snatchEvent = (SnatchEvent) event;
            return new UseSnatchPresenter.UseSnatchViewModel(
                    new UseSnatchPresenter.UseSnatchDataViewModel(
                            snatchEvent.getPlayerId(),
                            snatchEvent.getTargetPlayerId(),
                            snatchEvent.getCardId()
                    ),
                    snatchEvent.getMessage()
            );
        });

    }

    public List<ViewModel<?>> mapEventsToViewModels(List<DomainEvent> events) {
        return events.stream()
                .map(this::mapEventToViewModel)
                .filter(Objects::nonNull) // 過濾掉無法處理的事件
                .collect(Collectors.toList());
    }

    private ViewModel<?> mapEventToViewModel(DomainEvent event) {
        // 根據事件類型找到對應的轉型器並執行
        Function<DomainEvent, ViewModel<?>> mapper = eventToViewModelMappers.get(event.getClass());
        if (mapper != null) {
            return mapper.apply(event);
        }
        return null; // 沒有對應轉型器的事件將被忽略
    }
}
