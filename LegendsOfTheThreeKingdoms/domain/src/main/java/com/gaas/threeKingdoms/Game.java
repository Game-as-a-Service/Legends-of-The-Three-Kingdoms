package com.gaas.threeKingdoms;

import com.gaas.threeKingdoms.behavior.Behavior;
import com.gaas.threeKingdoms.behavior.JianXiongCompatibleTopBehavior;
import com.gaas.threeKingdoms.behavior.PlayCardBehaviorHandler;
import com.gaas.threeKingdoms.behavior.behavior.*;
import com.gaas.threeKingdoms.behavior.handler.*;
import com.gaas.threeKingdoms.effect.EightDiagramTacticEquipmentEffectHandler;
import com.gaas.threeKingdoms.effect.EquipmentEffectHandler;
import com.gaas.threeKingdoms.effect.QilinBowEquipmentEffectHandler;
import com.gaas.threeKingdoms.events.*;
import com.gaas.threeKingdoms.gamephase.*;
import com.gaas.threeKingdoms.generalcard.GeneralCard;
import com.gaas.threeKingdoms.generalcard.GeneralCardDeck;
import com.gaas.threeKingdoms.handcard.*;
import com.gaas.threeKingdoms.handcard.basiccard.Kill;
import com.gaas.threeKingdoms.handcard.basiccard.VirtualKill;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.EighteenSpanViperSpearCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.HeavenlyDoubleHalberdCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.RepeatingCrossbowCard;
import com.gaas.threeKingdoms.handcard.equipmentcard.weaponcard.WeaponCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Contentment;
import com.gaas.threeKingdoms.handcard.scrollcard.Lightning;
import com.gaas.threeKingdoms.handcard.scrollcard.ScrollCard;
import com.gaas.threeKingdoms.handcard.scrollcard.Ward;
import com.gaas.threeKingdoms.player.BloodCard;
import com.gaas.threeKingdoms.player.Hand;
import com.gaas.threeKingdoms.player.HealthStatus;
import com.gaas.threeKingdoms.player.Player;
import com.gaas.threeKingdoms.rolecard.Role;
import com.gaas.threeKingdoms.rolecard.RoleCard;
import com.gaas.threeKingdoms.round.Round;
import com.gaas.threeKingdoms.round.RoundPhase;
import com.gaas.threeKingdoms.round.Stage;
import com.gaas.threeKingdoms.skill.context.DamageContext;
import com.gaas.threeKingdoms.skill.registry.SkillEngine;
import com.gaas.threeKingdoms.skill.shu.KongChengSkill;
import com.gaas.threeKingdoms.utils.ShuffleWrapper;
import lombok.AllArgsConstructor;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.gaas.threeKingdoms.handcard.PlayCard.isWardCard;

@AllArgsConstructor
public class Game {

    private String gameId;
    private List<Player> players;
    private GeneralCardDeck generalCardDeck = new GeneralCardDeck();
    private Deck deck = new Deck();
    private Graveyard graveyard = new Graveyard();
    private SeatingChart seatingChart;
    private Round currentRound;
    private GamePhase gamePhase;
    private List<Player> winners;
    private Stack<Behavior> topBehavior = new Stack<>();
    private PlayCardBehaviorHandler playCardHandler;
    private EquipmentEffectHandler equipmentEffectHandler;

    public Game(String gameId, List<Player> players) {
        this();
        setGameId(gameId);
        setPlayers(players);
        enterPhase(new Initial(this));
    }

    public Game() {
        playCardHandler = new DyingAskPeachBehaviorHandler(new PeachBehaviorHandler(new NormalActiveKillBehaviorHandler(new MinusMountsBehaviorHandler(new PlusMountsBehaviorHandler(new EquipWeaponBehaviorHandler(new EquipArmorBehaviorHandler(new BarbarianInvasionBehaviorHandler(new BorrowedSwordBehaviorHandler(new DuelBehaviorHandler(new DismantleBehaviorHandler(new ContentmentBehaviorHandler(new SomethingForNothingHandler(new ArrowBarrageBehaviorHandler(new PeachGardenBehaviorHandler(new BountifulHarvestHandler(new LightningBehaviorHandler(new SnatchBehaviorHandler(null, this), this), this), this), this), this), this), this), this), this), this), this), this), this), this), this), this), this);
        equipmentEffectHandler = new EightDiagramTacticEquipmentEffectHandler(new QilinBowEquipmentEffectHandler(null, this), this);
    }

    public void initDeck() {
        deck.init();
        generalCardDeck.initGeneralCardDeck();
    }

    public String getMonarchPlayerId() {
        return players.stream()
                .filter(p -> Role.MONARCH.equals(p.getRoleCard().getRole()))
                .findFirst()
                .map(Player::getId)
                .orElseThrow(IllegalArgumentException::new);
    }

    public GeneralCardDeck getGeneralCardDeck() {
        return generalCardDeck;
    }

    public void assignRoles() {
        List<RoleCard> roleCards = Arrays.stream(RoleCard.rolesFor(players.size())).collect(Collectors.toList());
        ShuffleWrapper.shuffle(roleCards);
        for (int i = 0; i < roleCards.size(); i++) {
            players.get(i).setRoleCard(roleCards.get(i));
        }
    }

    public GetMonarchGeneralCardsEvent getMonarchCanChooseGeneralCards() {
        GeneralCardDeck generalCardDeck = getGeneralCardDeck();
        List<GeneralCard> generalCards = generalCardDeck.drawMonarchCandidates(5);
        return new GetMonarchGeneralCardsEvent(generalCards);
    }

    public List<DomainEvent> monarchChoosePlayerGeneral(String playerId, String generalId) {
        Player player = getPlayer(playerId);
        if (!player.getRoleCard().getRole().equals(Role.MONARCH)) {
            throw new RuntimeException(String.format("Player Id %s not MONARCH.", playerId));
        }
        checkHasNotChosenGeneral(player);
        GeneralCard generalCard = GeneralCard.generals.get(generalId);
        player.setGeneralCard(generalCard);
        // 主公沒選的候選武將（含另外 2 位主公武將）放回將池，其他玩家才拿得到（先前直接遺失）
        generalCardDeck.returnUnchosenMonarchCandidates(generalId);
        DomainEvent monarchChooseGeneralCardEvent = new MonarchChooseGeneralCardEvent(generalCard, String.format("主公已選擇 %s", generalCard.getGeneralName()), gameId, players.stream().map(Player::getId).collect(Collectors.toList()));

        List<DomainEvent> getGeneralCardEventByOthers = getOtherCanChooseGeneralCards();
        getGeneralCardEventByOthers.add(monarchChooseGeneralCardEvent);
        getGeneralCardEventByOthers.add(buildGeneralSelectionStatusEvent(playerId));

        return getGeneralCardEventByOthers;
    }

    /**
     * 選將進度快照（issue #237）：只帶「誰選完了」，不帶武將 id — 非主公暗選，
     * 武將由 InitialEndEvent 開局揭曉。
     */
    private GeneralSelectionStatusEvent buildGeneralSelectionStatusEvent(String justSelectedPlayerId) {
        List<String> selected = players.stream()
                .filter(p -> p.getGeneralCard() != null).map(Player::getId).toList();
        List<String> pending = players.stream()
                .filter(p -> p.getGeneralCard() == null).map(Player::getId).toList();
        return new GeneralSelectionStatusEvent(gameId,
                players.stream().map(Player::getId).toList(), selected, pending, justSelectedPlayerId);
    }

    /**
     * 每人只能選一次武將。同一個座位開了兩個頁面時，兩邊都看得到選單；
     * 牌局開始後才收到的第二次選擇，會讓所有人重新發牌、體力重設。
     */
    private void checkHasNotChosenGeneral(Player player) {
        if (player.getGeneralCard() != null) {
            throw new IllegalStateException(String.format("玩家 %s 已經選過武將了", player.getId()));
        }
    }

    public List<DomainEvent> othersChoosePlayerGeneral(String playerId, String generalId) {
        Player player = getPlayer(playerId);
        checkHasNotChosenGeneral(player);
        GeneralCard generalCard = GeneralCard.generals.get(generalId);
        player.setGeneralCard(generalCard);

        if (players.stream().anyMatch(currentPlayer -> currentPlayer.getGeneralCard() == null)) {
            // 還有人沒選完：廣播選將進度（先前回空 events → 前端無從得知進度，issue #237）
            return List.of(buildGeneralSelectionStatusEvent(playerId));
        }

        assignHpToPlayers();
        assignHandCardToPlayers();

        currentRound = new Round(
                players.stream()
                        .filter(currentPlayer -> currentPlayer.getRoleCard().getRole().equals(Role.MONARCH))
                        .findFirst()
                        .orElseThrow(() -> new IllegalStateException("還有沒有玩家是主公，請確認主公狀態"))
        );

        this.enterPhase(new Normal(this));

        RoundEvent roundEvent = new RoundEvent(currentRound);

        List<PlayerEvent> playerEvents = players.stream().map(p ->
                new PlayerEvent(p.getId(),
                        p.getGeneralCard().getGeneralId(),
                        p.getRoleCard().getRole().getRoleName(),
                        p.getHP(),
                        p.getHealthStatus(),
                        new HandEvent(p.getHandSize(), p.getHand().getCards().stream().map(handCard -> handCard.getId()).collect(Collectors.toList())),
                        p.getEquipment().getAllEquipmentCardIds(),
                        Collections.emptyList())).toList();

        DomainEvent initialEndEvent = new InitialEndEvent(gameId, playerEvents, roundEvent, this.getGamePhase().getPhaseName());

        List<DomainEvent> domainEvents = playerTakeTurn(getCurrentRoundPlayer());
        // 最後一位選完：進度（allSelected=true）→ InitialEnd 開局（issue #237）
        List<DomainEvent> combineEvents = new ArrayList<>(
                List.of(buildGeneralSelectionStatusEvent(playerId), initialEndEvent));
        combineEvents.addAll(domainEvents);

        return combineEvents;
    }

    public List<DomainEvent> playerTakeTurn(Player currentRoundPlayer) {
        List<DomainEvent> events = new ArrayList<>();
        DomainEvent roundStartEvent = new RoundStartEvent();
        events.add(roundStartEvent);
        currentRound.setRoundPhase(RoundPhase.Judgement);
        events.addAll(playerTakeTurnStartInJudgement(currentRoundPlayer));
        return events;
    }

    public List<DomainEvent> playerTakeTurnStartInJudgement(Player currentRoundPlayer) {
        List<DomainEvent> events = new ArrayList<>();
        if (RoundPhase.Judgement.equals(currentRound.getRoundPhase())) {
            // 觀星：回合開始（準備階段，延遲錦囊判定之前）先詢問諸葛亮排列牌堆頂
            events.addAll(com.gaas.threeKingdoms.skill.shu.GuanXingSkill.askAtTurnStart(this, currentRoundPlayer));
            if (!topBehavior.isEmpty()
                    && topBehavior.peek() instanceof WaitingSkillEffectBehavior) { // 觀星詢問 → 暫停
                return events;
            }
            events.addAll(continueTurnStartAfterGuanXing(currentRoundPlayer));
        }
        return events;
    }

    /**
     * 回合開始流程中觀星之後的部分：洛神詢問 → 延遲錦囊判定 → 裸衣 / 突襲 → 摸牌。
     * 觀星 resolve（ARRANGE / SKIP）後由 {@link com.gaas.threeKingdoms.skill.shu.GuanXingSkill} 接回。
     */
    public List<DomainEvent> continueTurnStartAfterGuanXing(Player currentRoundPlayer) {
        List<DomainEvent> events = new ArrayList<>();
        if (RoundPhase.Judgement.equals(currentRound.getRoundPhase())) {
            // 洛神：回合開始（延遲錦囊判定之前）先詢問甄姬是否發動（issue #227）
            events.addAll(SkillEngine.luoShenAskActivation(this, currentRoundPlayer));
            if (!topBehavior.isEmpty()
                    && topBehavior.peek() instanceof WaitingSkillEffectBehavior) { // 洛神詢問（或鬼才介入）→ 暫停
                return events;
            }
            List<DomainEvent> judgeEvents = judgePlayerShouldDelay();
            events.addAll(judgeEvents);
            boolean contentmentEventSuccess = currentRound.isContentmentSucceededThisTurn()
                    || judgeEvents.stream()
                    .filter(event -> event instanceof ContentmentEvent)
                    .map(event -> (ContentmentEvent) event)
                    .anyMatch(ContentmentEvent::isSuccess);

            if (RoundPhase.Drawing.equals(currentRound.getRoundPhase())) {
                // 裸衣：判定後、摸牌前詢問許褚是否發動（主動觸發）
                List<DomainEvent> luoYiAsk = SkillEngine.luoYiAskActivation(
                        this, currentRoundPlayer, contentmentEventSuccess);
                if (!luoYiAsk.isEmpty()) {
                    events.addAll(luoYiAsk);
                    return events;
                }
                // 突襲：摸牌階段可放棄摸牌，改為獲得至多兩名其他角色的各一張手牌（先問張遼）
                List<DomainEvent> tuXiAsk = SkillEngine.tuXiAskActivation(
                        this, currentRoundPlayer, contentmentEventSuccess);
                if (!tuXiAsk.isEmpty()) {
                    events.addAll(tuXiAsk);
                    return events;
                }
                events.addAll(proceedDrawPhase(currentRoundPlayer, contentmentEventSuccess));
            }
        }
        return events;
    }

    /** 摸牌階段本體：摸牌 →（樂不思蜀生效則直接結束出牌）。裸衣 resolve 後亦由此進入。 */
    public List<DomainEvent> proceedDrawPhase(Player currentRoundPlayer, boolean contentmentSuccess) {
        List<DomainEvent> events = new ArrayList<>();
        // 英姿等鎖定技：摸牌前先廣播技能發動（前端 log 才看得出為什麼多摸）
        events.addAll(SkillEngine.drawPhaseAnnouncements(this, currentRoundPlayer,
                calculatePlayerCanDrawCardSize(currentRoundPlayer)));
        DomainEvent drawCardEvent = drawCardToPlayer(currentRoundPlayer, !contentmentSuccess);
        events.add(drawCardEvent);
        if (contentmentSuccess) {
            events.addAll(finishAction(currentRoundPlayer.getId()));
        } else {
            events.add(getGameStatusEvent(drawCardEvent.getMessage()));
        }
        return events;
    }

    /**
     * 放棄摸牌（突襲）：不摸牌直接結束摸牌階段。樂不思蜀生效 → 跳過出牌階段，否則進入出牌階段。
     */
    public List<DomainEvent> skipDrawPhase(Player currentRoundPlayer, boolean contentmentSuccess, String message) {
        List<DomainEvent> events = new ArrayList<>();
        if (contentmentSuccess) {
            events.addAll(finishAction(currentRoundPlayer.getId()));
        } else {
            currentRound.setRoundPhase(RoundPhase.Action);
            events.add(getGameStatusEvent(message));
        }
        return events;
    }

    public List<DomainEvent> continueJudgementAndDraw(Player currentRoundPlayer, boolean contentmentSuccess) {
        List<DomainEvent> events = new ArrayList<>();
        // 判定（如閃電劈中）讓回合玩家進入瀕死，或觸發受傷後技能詢問（奸雄／遺計）：
        // 先等求桃／詢問結束，再由 DyingAskPeachBehavior 或 settleIdleTurn 接回剩餘判定與摸牌
        if (isWaitingForDyingOrDamagedSkill()) {
            return events;
        }
        if (RoundPhase.Judgement.equals(currentRound.getRoundPhase())) {
            List<DomainEvent> judgeEvents = judgePlayerShouldDelay();
            events.addAll(judgeEvents);

            if (!topBehavior.isEmpty()) {
                return events;
            }

            // 本次補判的樂不思蜀成功也要跳過出牌階段（洛神 resolve 後才進入延遲錦囊判定的路徑）；
            // 先前判定（經無懈詢問 / 鬼才 / 瀕死救回等跨請求暫停）已生效的樂不思蜀記在 Round 上
            contentmentSuccess = contentmentSuccess || currentRound.isContentmentSucceededThisTurn()
                    || judgeEvents.stream()
                    .filter(event -> event instanceof ContentmentEvent)
                    .map(event -> (ContentmentEvent) event)
                    .anyMatch(ContentmentEvent::isSuccess);

            if (RoundPhase.Drawing.equals(currentRound.getRoundPhase())) {
                // 裸衣：判定後、摸牌前詢問許褚是否發動（主動觸發）
                List<DomainEvent> luoYiAsk = SkillEngine.luoYiAskActivation(
                        this, currentRoundPlayer, contentmentSuccess);
                if (!luoYiAsk.isEmpty()) {
                    events.addAll(luoYiAsk);
                    return events;
                }
                // 突襲：摸牌階段可放棄摸牌，改為獲得至多兩名其他角色的各一張手牌（先問張遼）
                List<DomainEvent> tuXiAsk = SkillEngine.tuXiAskActivation(
                        this, currentRoundPlayer, contentmentSuccess);
                if (!tuXiAsk.isEmpty()) {
                    events.addAll(tuXiAsk);
                    return events;
                }
                events.addAll(proceedDrawPhase(currentRoundPlayer, contentmentSuccess));
            }
        }
        return events;
    }

    /** stack 頂是否為尚未回應的求桃或受傷後技能詢問。 */
    private boolean isWaitingForDyingOrDamagedSkill() {
        if (topBehavior.isEmpty() || topBehavior.peek().isOneRound()) {
            return false;
        }
        Behavior top = topBehavior.peek();
        return top instanceof DyingAskPeachBehavior
                || top instanceof WaitingSkillEffectBehavior
                || top instanceof WaitingJianXiongResponseBehavior;
    }

    /**
     * 一次操作結算完、已經沒有任何人需要回應時，把停在半路的回合接下去：
     * <ul>
     *   <li>回合玩家已死亡（南蠻／萬箭／方天畫戟的使用者中途被剛烈反傷致死，仍要結算到底）→ 換下一位</li>
     *   <li>回合玩家還在判定階段（閃電劈中後先問奸雄／遺計）→ 接回剩餘判定與摸牌</li>
     * </ul>
     * 只看持久化的狀態（stack、回合階段），跨請求 reload 後仍然成立。
     */
    private List<DomainEvent> settleIdleTurn(List<DomainEvent> events) {
        if (events == null || !topBehavior.isEmpty() || !(gamePhase instanceof Normal)) {
            return events;
        }
        Player roundPlayer = currentRound.getCurrentRoundPlayer();
        List<DomainEvent> continued;
        if (roundPlayer.isAlreadyDeath()) {
            continued = goNextRound(roundPlayer);
        } else if (RoundPhase.Judgement.equals(currentRound.getRoundPhase())) {
            currentRound.setStage(Stage.Normal);
            currentRound.setActivePlayer(roundPlayer);
            continued = continueJudgementAndDraw(roundPlayer, false);
        } else {
            return events;
        }
        List<DomainEvent> result = new ArrayList<>(events);
        result.addAll(continued);
        // 各 presenter 有的取第一則、有的取最後一則 GameStatusEvent 當最終狀態：
        // 前面的快照都已過期，只留接續完之後的這一則
        String message = result.stream().filter(GameStatusEvent.class::isInstance)
                .reduce((first, second) -> second).map(DomainEvent::getMessage).orElse("");
        result.removeIf(GameStatusEvent.class::isInstance);
        result.add(getGameStatusEvent(message));
        return result;
    }

    private List<DomainEvent> getOtherCanChooseGeneralCards() {
        int otherPlayerCount = (int) players.stream()
                .filter(p -> !p.getRoleCard().getRole().equals(Role.MONARCH)).count();
        int offerSize = generalCardDeck.offerSizeForOthers(otherPlayerCount);
        return players.stream()
                .filter(p -> !p.getRoleCard().getRole().equals(Role.MONARCH))
                .map(p -> {
                    List<GeneralCard> generalCards = generalCardDeck.drawGeneralCards(offerSize);
                    return new GetGeneralCardByOthersEvent(p.getId(), generalCards);
                }).collect(Collectors.toList());
    }

    public void assignHpToPlayers() {
        players.forEach(p -> {
            int healthPoint = p.getRoleCard().getRole().equals(Role.MONARCH) ? 1 : 0;
            int maxHp = p.getGeneralCard().getHealthPoint() + healthPoint;
            p.setBloodCard(new BloodCard(maxHp));
            p.setHealthStatus(HealthStatus.ALIVE);
        });
    }

    //連 websocket Server 做好狀態推給前端 ?
    public void assignHandCardToPlayers() {
        players.forEach(player -> {
            player.setHand(new Hand());
            player.getHand().setCards(deck.deal(4));
        });
    }

    @Override
    public String toString() {
        return super.toString();
    }

    public DomainEvent drawCardToPlayer(Player player) {
        return drawCardToPlayer(player, true);
    }

    public DomainEvent drawCardToPlayer(Player player, boolean isChangeRoundPhase, int requiredCardNumber) {
        refreshDeckWhenCardsNumLessThen(requiredCardNumber);
        List<HandCard> cards = deck.deal(requiredCardNumber);
        player.getHand().addCardToHand(cards);

        // 樂不思蜀不需要改變回合階段
        if (isChangeRoundPhase) {
            currentRound.setRoundPhase(RoundPhase.Action);
        }
        List<String> cardIds = cards.stream().map(HandCard::getId).collect(Collectors.toList());
        String message = String.format("玩家 %s 抽了 %d 張牌", player.getGeneralName(), requiredCardNumber);

        List<PlayerEvent> playerEvents = players.stream().map(p ->
                new PlayerEvent(p.getId(),
                        p.getGeneralCard().getGeneralId(),
                        p.getRoleCard().getRole().getRoleName(),
                        p.getHP(),
                        p.getHealthStatus(),
                        new HandEvent(p.getHandSize(), p.getHand().getCards().stream().map(HandCard::getId).collect(Collectors.toList())),
                        p.getEquipment().getAllEquipmentCardIds(),
                        // 判定區要帶實際內容（原本寫死空陣列：拿這份 seats 當遊戲狀態的 presenter 會看到判定區被清空）
                        p.getDelayScrollCards().stream().map(DelayScrollEvent::of).toList())).toList();

        RoundEvent roundEvent = new RoundEvent(
                currentRound.getRoundPhase().toString(),
                currentRound.getCurrentRoundPlayer().getId(),
                Optional.ofNullable(currentRound.getActivePlayer()).map(Player::getId).orElse(""),
                Optional.ofNullable(currentRound.getDyingPlayer()).map(Player::getId).orElse(""),
                currentRound.isShowKill()
        );

        return new DrawCardEvent(
                requiredCardNumber,
                cardIds,
                message,
                gameId,
                playerEvents,
                roundEvent,
                gamePhase.getPhaseName(),
                player.getId()
        );
    }

    public DomainEvent drawCardToPlayer(Player player, boolean isChangeRoundPhase) {
        return drawCardToPlayer(player, isChangeRoundPhase, calculatePlayerCanDrawCardSize(player));
    }

    private int calculatePlayerCanDrawCardSize(Player player) {
        // 基礎 2 張 + 技能修正（英姿 +1 / 裸衣 -1），下限 0
        return Math.max(0, 2 + SkillEngine.drawPhaseDelta(this, player));
    }

    /**
     * 觀看牌堆頂 n 張（不移除；遺計用）。牌堆不足 n 張時先把棄牌堆洗回（同摸牌），
     * 洗回後仍不足則回傳現有張數。
     */
    public List<HandCard> peekDeckTop(int n) {
        refreshDeckWhenCardsNumLessThen(n);
        return deck.peekTop(n);
    }

    private void refreshDeckWhenCardsNumLessThen(int requiredCardNumber) {
        if (!isDeckLessThanCardNum(requiredCardNumber)) return;
        // 還在結算中的牌（這張殺、南蠻…）打出時就先放進棄牌堆，但結算完才算真的棄掉，不能跟著洗回牌堆：
        // 否則鐵騎判定、擊殺獎勵等中途摸牌時會把它洗走，曹操就拿不到造成傷害的牌，也可能被別人摸到
        // 洗回的牌接在剩餘牌堆之下：先摸完原本剩下的牌，才摸到洗回的牌
        deck.addToBottom(graveyard.takeAllExcept(cardIdsBeingResolved()));
        // 極端情況：扣掉結算中的牌就不夠摸 → 維持原本行為全部洗回，避免牌局中斷
        if (isDeckLessThanCardNum(requiredCardNumber)) deck.addToBottom(graveyard.getGraveYardCards());
    }

    private Set<String> cardIdsBeingResolved() {
        Set<String> cardIds = new HashSet<>();
        for (Behavior behavior : topBehavior) {
            if (behavior.getCardId() != null) cardIds.add(behavior.getCardId());
            if (behavior.getCard() instanceof VirtualKill virtualKill) cardIds.addAll(virtualKill.getSourceCardIds());
            if (behavior instanceof ViperSpearKillBehavior viperSpear) cardIds.addAll(viperSpear.getDiscardedCardIds());
            if (behavior instanceof WaitingJianXiongResponseBehavior jianXiong) cardIds.addAll(jianXiong.getSourceCardIds());
            if (behavior instanceof DyingAskPeachBehavior dying) {
                if (dying.getPendingSourceCardId() != null) cardIds.add(dying.getPendingSourceCardId());
                if (dying.getPendingViperSpearDiscardCardIds() != null) cardIds.addAll(dying.getPendingViperSpearDiscardCardIds());
            }
        }
        return cardIds;
    }

    private boolean isDeckLessThanCardNum(int requiredCardNum) {
        return deck.isDeckLessThanCardNum(requiredCardNum);
    }

    public void setGraveyard(Graveyard graveyard) {
        this.graveyard = graveyard;
    }

    public void setGeneralCardDeck(GeneralCardDeck generalCardDeck) {
        this.generalCardDeck = generalCardDeck;
    }

    public void setSeatingChart(SeatingChart seatingChart) {this.seatingChart = seatingChart;}

    public List<DomainEvent> playerPlayCard(String playerId, String cardId, String targetPlayerId, String playType) {
        checkGameIsNotOver();
        PlayType.checkPlayTypeIsValid(playType);
        checkIsCurrentRoundValid(playerId);
        Player actingPlayer = getPlayer(playerId);
        int handSizeBefore = actingPlayer.getHandSize();

        if (!topBehavior.isEmpty()) {
            Behavior behavior = topBehavior.peek();
            if (currentRound.getStage() == Stage.Wait_Equipment_Effect) {
                throw new IllegalStateException(String.format("玩家 %s 要先回答是否發動裝備", playerId));
            }
            // 傾國/龍膽：被問閃時直接以 playCard 打出可轉化的非閃牌 → 視為發動轉化技。
            // 原本會落入各 behavior 非閃 else 分支默默回空 events / null → 前端卡住（issue #229）
            if (behavior instanceof com.gaas.threeKingdoms.behavior.HuJiaCompatibleAskDodgeBehavior
                    && behavior.getReactionPlayers().contains(playerId)) {
                HandCard cardInHand = actingPlayer.getHand().getCard(cardId).orElse(null);
                if (cardInHand != null && !(cardInHand instanceof com.gaas.threeKingdoms.handcard.basiccard.Dodge)) {
                    com.gaas.threeKingdoms.skill.trigger.CardConversionSkill conversion =
                            findDodgeConversionSkill(playerId, cardInHand);
                    if (conversion != null) {
                        return settleIdleTurn(applyConversionResponse(playerId, conversion.getSkillName(),
                                com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_DODGE,
                                List.of(cardId), targetPlayerId));
                    }
                }
            }
            requireAskedCard(behavior, actingPlayer, cardId, playType);
            boolean respondingWithKill = actingPlayer.getHand().getCard(cardId)
                    .map(c -> c instanceof Kill).orElse(false);
            List<DomainEvent> acceptedEvent = behavior.responseToPlayerAction(playerId, targetPlayerId, cardId, playType);
            //  確認topBehavior是否有需要pop掉的behavior
            removeCompletedBehaviors();
            // 克己「使用或打出過殺」：回合玩家回應時打出殺（如自己出決鬥後輪流出殺）也要算
            if (respondingWithKill && actingPlayer.getHand().getCard(cardId).isEmpty()) {
                markKillPlayedIfCurrentRoundPlayer(actingPlayer);
            }
            // 連營：response 出牌（出閃/出殺）失去最後一張手牌 → 摸牌
            if (acceptedEvent != null && handSizeBefore > 0 && actingPlayer.getHandSize() == 0
                    && SkillEngine.drawCountAfterLoseLastHandCard(actingPlayer) > 0) {
                acceptedEvent = new ArrayList<>(acceptedEvent);
                appendDrawIfLostLastHandCard(actingPlayer, acceptedEvent);
            }
            return settleIdleTurn(acceptedEvent);
        }
        // 沒有待回應的 behavior → 這是「主動使用」，只能在自己的出牌階段（棄牌階段 stack 也是空的，
        // 沒這道檢查就能在棄牌階段出殺/錦囊/桃/裝備來縮手牌）。回應（閃/殺/桃/無懈）走上面的 stack 分支，不受影響。
        checkIsActionPhase("主動出牌");
        // 集智判定要在 handler 之前取牌型（出牌後牌已離手）；只算非延時錦囊（樂不思蜀、閃電不觸發）
        boolean isScrollPlay = actingPlayer.getHand().getCard(cardId)
                .map(c -> c instanceof ScrollCard scroll && !scroll.isDelayScroll())
                .orElse(false);
        List<String> reActionPlayer = new ArrayList<>();
        reActionPlayer.add(targetPlayerId);
        Behavior behavior = playCardHandler.handle(playerId, cardId, reActionPlayer, playType);
        if (behavior == null) {
            // 閃 / 無懈可擊等只能用來回應的牌沒有主動出牌 handler；原本會 NPE
            throw new IllegalArgumentException(String.format("Card [%s] cannot be played actively (playType=%s)", cardId, playType));
        }
        if (behavior.isTargetPlayerNeedToResponse()) {
            updateTopBehavior(behavior);
        }
        // 集智：「使用」非延時錦囊時摸牌 → 要在錦囊結算／無懈詢問之前摸（摸到的無懈可立即用於這張錦囊；
        // 無中生有等即時錦囊也是先集智、後結算）。也在連營檢查之前摸，補回的牌會讓連營不觸發。
        List<DomainEvent> jiZhiEvents = isScrollPlay
                ? SkillEngine.afterScrollUsedDrawEvents(this, actingPlayer) : List.of();
        List<DomainEvent> events = behavior.playerAction();
        removeCompletedBehaviors();
        if (!jiZhiEvents.isEmpty()) {
            events = insertAfterPlayCardEvent(events, cardId, jiZhiEvents);
        }
        // 連營：出牌用掉最後一張手牌 → 摸牌
        if (handSizeBefore > 0) {
            events = new ArrayList<>(events);
            appendDrawIfLostLastHandCard(actingPlayer, events);
        }
        return events;
    }

    /** 集智事件排在該錦囊的 PlayCardEvent 之後（戰報順序：出牌 → 集智摸牌 → 無懈詢問／結算）；找不到則置前。 */
    private static List<DomainEvent> insertAfterPlayCardEvent(List<DomainEvent> events, String cardId, List<DomainEvent> inserted) {
        List<DomainEvent> result = new ArrayList<>(events);
        int idx = 0;
        for (int i = 0; i < result.size(); i++) {
            if (result.get(i) instanceof PlayCardEvent pce && cardId.equals(pce.getCardId())) {
                idx = i + 1;
                break;
            }
        }
        result.addAll(idx, inserted);
        return result;
    }

    /** 連營 hook：player 手牌歸零時補摸（量由技能決定，無技能則 no-op）。 */
    private void appendDrawIfLostLastHandCard(Player player, List<DomainEvent> events) {
        List<DomainEvent> drawEvents = SkillEngine.afterLoseHandCard(this, player);
        if (drawEvents.isEmpty()) return;
        events.addAll(drawEvents);
        // 這批事件裡的狀態快照是補摸之前取的；前端的手牌只看快照，要換成補摸後的狀態才看得到新牌
        events.replaceAll(event -> event instanceof GameStatusEvent status ? getGameStatusEvent(status.getMessage()) : event);
    }

    public void removeCompletedBehaviors() {
        while (!topBehavior.isEmpty()) {
            Behavior nextBehavior = topBehavior.peek();
            if (nextBehavior.isOneRound() && !isPollingDeferred(nextBehavior)) {
                topBehavior.pop();
            } else {
                break;
            }
        }
    }

    /**
     * 群體攻擊（南蠻／萬箭／方天畫戟）等受傷後技能問完才要接著問下一位（帶 deferred 標記）：
     * 受傷當下雖已標成 isOneRound，後面的目標還沒問，不能當成已完成移除。
     */
    private static boolean isPollingDeferred(Behavior behavior) {
        return behavior instanceof JianXiongCompatibleTopBehavior compatible
                && compatible.isPollingCaller()
                && behavior.getParam(JianXiongCompatibleTopBehavior.PARAM_DEFERRED_ADVANCE_PLAYER_ID) != null;
    }

    /** 勝負已分（GameOver phase）。 */
    public boolean isGameOver() {
        return gamePhase instanceof GameOver;
    }

    /**
     * 遊戲結束後不再接受任何玩家操作（使用者回報：遊戲結束後還可以繼續出牌）。
     * <p>
     * GameOverEvent 廣播出去之後，回合狀態其實還是活的（activePlayer 停在最後一位回應者、
     * behavior stack 空的），所以出牌 / 結束回合 / 棄牌 / 用裝備全都還吃得下去，牌局會繼續跑。
     * 這個守門加在每一支玩家操作的入口，讓勝負已分之後的請求一律被拒（同「死人不得行動」的做法）。
     */
    private void checkGameIsNotOver() {
        if (isGameOver()) {
            throw new IllegalStateException("遊戲已結束，不接受任何玩家操作");
        }
    }

    private void checkIsCurrentRoundValid(String playerId) {
        Player activePlayer = currentRound.getActivePlayer();
        if (!activePlayer.getId().equals(playerId)) {
            throw new IllegalStateException("ActivePlayer is not " + playerId + " , now ActivePlayer is " + activePlayer.getId());
        }
        // 死人不得行動（殭屍守門）。瀕死中的玩家 healthStatus 仍是 ALIVE（自救出桃合法），
        // 只有 removeDyingPlayer 之後才是 DEATH — 此時任何 action 都是狀態機漏洞造成的。
        if (activePlayer.isAlreadyDeath()) {
            throw new IllegalStateException("Player " + playerId + " is already dead and cannot act");
        }
    }

    /** 只能回答正在問的那件裝備：使用殺的人被問武器（麒麟弓），被殺或被萬箭的人被問防具（八卦陣）。 */
    private void checkIsAskedEquipment(String playerId, String cardId) {
        WeaponCard weapon = getPlayer(playerId).getEquipmentWeaponCard();
        boolean answersWithWeapon = weapon != null && weapon.getId().equals(cardId);
        if (topBehavior.isEmpty()
                || topBehavior.peek().getBehaviorPlayer().getId().equals(playerId) != answersWithWeapon) {
            throw new IllegalStateException(String.format("現在沒有詢問 %s 是否發動 %s", playerId, cardId));
        }
    }

    private void checkIsPlayerHasThisEquipment(String playerId, String cardId) {
        Player player = getPlayer(playerId);
        if (!player.hasThisEquipment(cardId)) {
            throw new IllegalStateException(player.getId() + " has no this equipment " + cardId);
        }
    }

    public List<DomainEvent> playerUseEquipment(String playerId, String cardId, String targetPlayerId, EquipmentPlayType playType) {
        checkGameIsNotOver();
        checkIsCurrentRoundValid(playerId);
        checkIsPlayerHasThisEquipment(playerId, cardId);
        checkIsAskedEquipment(playerId, cardId);
        List<DomainEvent> events = Optional.ofNullable(equipmentEffectHandler.handle(playerId, cardId, targetPlayerId, playType)).orElse(new ArrayList<>());
        removeCompletedBehaviors();
        return settleIdleTurn(events);
    }

    public List<DomainEvent> playerChooseHorseForQilinBow(String playerId, String cardId) {
        checkGameIsNotOver();
        if (topBehavior.isEmpty() || !(topBehavior.peek() instanceof WaitingQilinBowResponseBehavior asked)
                || !asked.getBehaviorPlayer().getId().equals(playerId)) {
            throw new IllegalStateException(String.format("現在沒有詢問 %s 選擇要棄置的坐騎", playerId));
        }
        Player damagedPlayer = getPlayer(topBehavior.get(topBehavior.size() - 2).getReactionPlayers().get(0));
        if (Stream.of(damagedPlayer.getEquipment().getPlusOne(), damagedPlayer.getEquipment().getMinusOne())
                .noneMatch(mount -> mount != null && mount.getId().equals(cardId))) {
            throw new IllegalArgumentException(String.format("%s 不是 %s 的坐騎", cardId, damagedPlayer.getGeneralName()));
        }
        Behavior waitingQilinBowResponsebehavior = topBehavior.pop(); //  麒麟弓 behavior
        Behavior nomralKillbehavior = topBehavior.peek(); //  NormalKill
        List<DomainEvent> qilingBowEvents = waitingQilinBowResponsebehavior.responseToPlayerAction(playerId, nomralKillbehavior.getReactionPlayers().get(0), cardId, EquipmentPlayType.ACTIVE.getPlayType());

        List<DomainEvent> normalKillEvents = nomralKillbehavior.responseToPlayerAction(nomralKillbehavior.getReactionPlayers().get(0), waitingQilinBowResponsebehavior.getCurrentReactionPlayer().getId(), cardId, PlayType.SYSTEM_INTERNAL.getPlayType());

        removeCompletedBehaviors();
        return Stream.of(qilingBowEvents, normalKillEvents).flatMap(Collection::stream).collect(Collectors.toList());
    }

    public void setGamePhase(GamePhase gamePhase) {
        this.gamePhase = gamePhase;
    }

    public void judgementHealthStatus(Player targetPlayer) {
        if (targetPlayer.getHP() <= 0) {
            targetPlayer.setHealthStatus(HealthStatus.DYING);
            currentRound.setActivePlayer(DyingAskPeachBehavior.firstPeachAskPlayer(this, targetPlayer));
            currentRound.setDyingPlayer(targetPlayer);
            this.enterPhase(new GeneralDying(this));
            askActivePlayerPlayPeachCard();
        }
    }

    /**
     * 目標必須是存活角色：陣亡玩家已移出座位表但 getPlayer 仍查得到。
     * 所有「指定目標」的入口（出牌、轉化技、武器、主動技）在改任何狀態之前呼叫。
     */
    public void requireAliveTarget(Player target) {
        if (target == null) {
            throw new IllegalArgumentException("目標不存在");
        }
        if (target.isAlreadyDeath() || !seatingChart.isSeated(target)) {
            throw new IllegalArgumentException(String.format("%s 已陣亡，不能成為目標", target.getGeneralName()));
        }
    }

    public Player requireAliveTarget(String targetPlayerId) {
        Player target = players.stream().filter(p -> p.getId().equals(targetPlayerId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("目標不存在: " + targetPlayerId));
        requireAliveTarget(target);
        return target;
    }

    public boolean isInAttackRange(Player player, Player targetPlayer) {
        // 陣亡玩家不在座位表上 → 一律不在攻擊範圍
        if (!seatingChart.isSeated(player) || !seatingChart.isSeated(targetPlayer)) {
            return false;
        }
        // 攻擊距離 >= 基礎距離(座位表) + 逃走距離 + 技能距離修正（馬術 -1；下限 1）
        int dist = seatingChart.calculateDistance(player, targetPlayer);
        int escapeDist = targetPlayer.judgeEscapeDistance();
        int attackDist = player.judgeAttackDistance();
        int effectiveDist = Math.max(1, dist + escapeDist + SkillEngine.distanceDeltaToOthers(player));
        return attackDist >= effectiveDist;
    }

    public boolean isInSnatchEffectRange(Player player, Player targetPlayer) {
        if (!seatingChart.isSeated(player) || !seatingChart.isSeated(targetPlayer)) {
            return false;
        }
        // 攻擊距離 不用考慮
        // 基礎距離(座位表) + 使用 順手牽羊 玩家的 -1 馬  + 被使用 順手牽羊 玩家的 +1 馬 + 技能修正（馬術 -1） <= 1
        int dist = seatingChart.calculateDistance(player, targetPlayer);
        int attackDist = player.getMinusOneDistance();
        int escapeDist = targetPlayer.judgeEscapeDistance();
        return Math.max(1, dist - attackDist + escapeDist + SkillEngine.distanceDeltaToOthers(player)) <= 1;
    }

    /**
     * 有人被詢問時，只接受「放棄」或「自己手上、這次要的那種牌」。
     * 沒擋的話，別人的牌、牌堆裡的牌也會被當成打出，或是存了檔卻沒有任何人收到通知。
     */
    private void requireAskedCard(Behavior behavior, Player actingPlayer, String cardId, String playType) {
        Class<? extends HandCard> asked;
        if (behavior instanceof com.gaas.threeKingdoms.behavior.HuJiaCompatibleAskDodgeBehavior) {
            asked = com.gaas.threeKingdoms.handcard.basiccard.Dodge.class;
        } else if (behavior instanceof BarbarianInvasionBehavior || behavior instanceof DuelBehavior
                || behavior instanceof BorrowedSwordBehavior) {
            asked = Kill.class;
        } else if (behavior instanceof DyingAskPeachBehavior) {
            asked = com.gaas.threeKingdoms.handcard.basiccard.Peach.class;
        } else {
            throw new IllegalStateException(String.format("玩家 %s 要先回應目前的詢問，不能出牌", actingPlayer.getId()));
        }
        if (PlayType.SKIP.getPlayType().equals(playType)) return;
        if (actingPlayer.getHand().getCard(cardId).filter(asked::isInstance).isEmpty()) {
            throw new IllegalArgumentException(
                    String.format("玩家 %s 不能用 [%s] 回應，要出自己手上的 %s", actingPlayer.getId(), cardId, asked.getSimpleName()));
        }
    }

    public List<DomainEvent> finishAction(String playerId) {
        checkGameIsNotOver();
        List<DomainEvent> domainEvents = new ArrayList<>();
        Player currentRoundPlayer = currentRound.getCurrentRoundPlayer();

        if (currentRoundPlayer == null || !playerId.equals(currentRoundPlayer.getId()) || !playerId.equals(currentRound.getActivePlayer().getId())) {
            throw new IllegalStateException(String.format("currentRound is null or current player not %s", playerId));
        }

        // 棄牌階段再按一次「結束回合」：已經在等他棄牌了，不要重複通知
        if (currentRound.getRoundPhase() == RoundPhase.Discard) {
            throw new IllegalStateException(String.format("玩家 %s 已經結束出牌，請先棄牌", playerId));
        }

        if (!topBehavior.isEmpty()) {
            topBehavior.forEach(behavior -> System.out.println("current topBehavior: " + behavior.getClass().getName()));
            throw new IllegalStateException(String.format("current topBehavior is not null size[%s]", topBehavior.size()));
        }

        currentRound.setRoundPhase(RoundPhase.Discard);

        FinishActionEvent finishActionEvent = new FinishActionEvent(playerId);
        int currentRoundPlayerDiscardCount = getCurrentRoundPlayerDiscardCount();
        String notifyMessage = String.format("玩家 %s 需要棄 %d 張牌", currentRoundPlayer.getGeneralName(), currentRoundPlayerDiscardCount);
        NotifyDiscardEvent notifyDiscardEvent = new NotifyDiscardEvent(notifyMessage, currentRoundPlayerDiscardCount, playerId);
        domainEvents.add(finishActionEvent);
        // 克己：真的讓玩家少棄了牌才廣播（手牌本來就沒超過上限時，有沒有克己都一樣）
        int discardWithoutSkill = Math.max(0, currentRoundPlayer.getHandSize() - SkillEngine.handCardLimit(currentRoundPlayer));
        if (currentRoundPlayerDiscardCount == 0 && discardWithoutSkill > 0
                && SkillEngine.canSkipDiscardPhase(this, currentRoundPlayer)) {
            domainEvents.add(new SkillEffectEvent(
                    com.gaas.threeKingdoms.skill.wu.KeJiSkill.SKILL_NAME, currentRoundPlayer, true, List.of(), null,
                    String.format("克己：%s 本回合沒有使用或打出過【殺】，跳過棄牌階段（不用棄 %d 張）",
                            currentRoundPlayer.getGeneralName(), discardWithoutSkill)));
        }
        domainEvents.add(notifyDiscardEvent);

        if (currentRoundPlayerDiscardCount == 0) {
            domainEvents.add(new RoundEndEvent());
            List<DomainEvent> nextRoundDomainEvents = goNextRound(currentRoundPlayer);
            notifyMessage = nextRoundDomainEvents.stream()
                    .filter(event -> event instanceof DrawCardEvent)
                    .map(DomainEvent::getMessage)
                    .findFirst()
                    .orElse(null);
            domainEvents.addAll(nextRoundDomainEvents);
        }

        domainEvents.add(getGameStatusEvent(notifyMessage));
        return domainEvents;
    }

    private void resetActivePlayer() {
        currentRound.setActivePlayer(null);
    }

    public RoundPhase getCurrentRoundPhase() {
        return currentRound.getRoundPhase();
    }

    public Player getCurrentRoundPlayer() {
        return currentRound.getCurrentRoundPlayer();
    }

    private List<DomainEvent> judgePlayerShouldDelay() {
        Player player = currentRound.getCurrentRoundPlayer();
        List<DomainEvent> judgementEvents = new ArrayList<>();
        DelayScrollTrace.judgementStart(gameId, player);
        if (player.hasAnyDelayScrollCard()) {
            Stack<ScrollCard> delayCards = player.getDelayScrollCards();
            while (!delayCards.isEmpty()) {
                ScrollCard card = delayCards.pop();
                DelayScrollTrace.judging(gameId, player, card);
                currentRound.setCurrentCard(card);
                if (card instanceof Contentment) {
                    // 樂不思蜀不論判定結果（含無懈抵銷、鬼才改判）都在這裡離開判定區 → 進棄牌堆
                    graveyard.add(card);
                    if (doesAnyPlayerHaveWard(null)) {
                        ContentmentJudgementBehavior cjb = new ContentmentJudgementBehavior(
                                this, player, List.of(player.getId()), null,
                                card.getId(), PlayType.INACTIVE.getPlayType(), card
                        );
                        topBehavior.push(cjb);
                        judgementEvents.addAll(cjb.playerAction());
                    } else {
                        // 判定（含鬼才暫停點與天妒等判定後技能）
                        judgementEvents.addAll(handleContentmentJudgement(player));
                    }
                } else if (card instanceof Lightning) {
                    if (doesAnyPlayerHaveWard(null)) {
                        LightningJudgementBehavior ljb = new LightningJudgementBehavior(
                                this, player, List.of(player.getId()), null,
                                card.getId(), PlayType.INACTIVE.getPlayType(), card
                        );
                        topBehavior.push(ljb);
                        judgementEvents.addAll(ljb.playerAction());
                    } else {
                        List<DomainEvent> lightningEvents = handleLightningJudgement(card, player);
                        judgementEvents.addAll(lightningEvents);
                    }
                }

                if (!topBehavior.isEmpty()) { // something happened
                    return judgementEvents;
                }
            }
        }

        judgementEvents.add(new JudgementEvent());
        currentRound.setRoundPhase(RoundPhase.Drawing);
        return judgementEvents;
    }

    public List<DomainEvent> handleLightningJudgement(ScrollCard card, Player player) {
        // 抽一張卡判定
        List<HandCard> cards = drawCardForCardEffect(1);
        HandCard drawnCard = cards.get(0);

        // 鬼才：判定牌生效前，場上存活且有手牌的司馬懿可打手牌替換
        Optional<List<DomainEvent>> paused = com.gaas.threeKingdoms.skill.wei.GuiCaiSkill.tryPause(
                this, player, drawnCard,
                com.gaas.threeKingdoms.skill.wei.GuiCaiSkill.TYPE_LIGHTNING, "閃電",
                Map.of(com.gaas.threeKingdoms.skill.wei.GuiCaiSkill.PARAM_LIGHTNING_CARD_ID, card.getId()));
        if (paused.isPresent()) {
            return paused.get();
        }
        return resolveLightningJudgement(card, player, drawnCard);
    }

    /** 以指定判定牌結算閃電（鬼才替換後 / 無鬼才直接）。 */
    public List<DomainEvent> resolveLightningJudgement(ScrollCard card, Player player, HandCard drawnCard) {
        // 判定牌是否為黑桃2~9
        boolean isLightningSuccess = Suit.SPADE == drawnCard.getSuit() &&
                drawnCard.getRank().getValue() >= Rank.TWO.getValue() &&
                drawnCard.getRank().getValue() <= Rank.NINE.getValue();

        List<DomainEvent> domainEvents = new ArrayList<>();
        domainEvents.add(new LightningEvent(isLightningSuccess, player.getId(), drawnCard));
        // 天妒等：判定牌生效後技能
        domainEvents.addAll(SkillEngine.afterJudgement(this, player, drawnCard));

        if (isLightningSuccess) {
            // 閃電劈中 → 離開判定區進棄牌堆（沒劈中則轉移給下家，留在判定區流轉）。
            // 在傷害結算前放入，與原本「出閃電時就已在棄牌堆」對奸雄等取牌技能的行為一致。
            graveyard.add(card);
            List<DomainEvent> damageEvents = getDamagedEvent(
                    player.getId(),
                    player.getId(),
                    card.getId(),
                    card,
                    PlayType.SYSTEM_INTERNAL.getPlayType(),
                    player.getHP(),
                    player,
                    currentRound,
                    Optional.empty()
            );
            domainEvents.addAll(damageEvents);
        } else {
            // 目標免疫技（TargetImmunitySkill）：跳過不能成為閃電目標的玩家
            // （標準版謙遜不含閃電，目前無技能命中；保留通用守門，最壞情況繞回原判定者自己）
            Player nextPlayer = seatingChart.getNextPlayer(player);
            int hops = seatingChart.getPlayers().size();
            while (hops-- > 0 && !nextPlayer.equals(player)
                    && SkillEngine.isImmuneToCard(nextPlayer, card)) {
                nextPlayer = seatingChart.getNextPlayer(nextPlayer);
            }
            domainEvents.add(new LightningTransferredEvent(
                    player.getId(),
                    nextPlayer.getId(),
                    card.getId(),
                    String.format("閃電從 %s 轉移至 %s", player.getGeneralName(), nextPlayer.getGeneralName())
            ));
            // 轉移閃電到下一位
            nextPlayer.addDelayScrollCard(card);
        }

        return domainEvents;
    }

    public List<DomainEvent> handleContentmentJudgement(Player player) {
        // 抽一張卡判定
        List<HandCard> cards = drawCardForCardEffect(1);
        HandCard drawnCard = cards.get(0);

        // 鬼才：判定牌生效前，場上存活且有手牌的司馬懿可打手牌替換
        Optional<List<DomainEvent>> paused = com.gaas.threeKingdoms.skill.wei.GuiCaiSkill.tryPause(
                this, player, drawnCard,
                com.gaas.threeKingdoms.skill.wei.GuiCaiSkill.TYPE_CONTENTMENT, "樂不思蜀", Map.of());
        if (paused.isPresent()) {
            return paused.get();
        }
        return resolveContentmentJudgement(player, drawnCard);
    }

    /** 以指定判定牌結算樂不思蜀（鬼才替換後 / 無鬼才直接）；含天妒等判定後技能。 */
    public List<DomainEvent> resolveContentmentJudgement(Player player, HandCard drawnCard) {
        // 判定牌的花色（非紅桃 = 生效 → 跳過出牌階段）
        boolean contentmentSuccess = Suit.HEART != drawnCard.getSuit();
        if (contentmentSuccess && currentRound.getCurrentRoundPlayer() != null
                && player.getId().equals(currentRound.getCurrentRoundPlayer().getId())) {
            currentRound.setContentmentSucceededThisTurn(true);
        }

        List<DomainEvent> events = new ArrayList<>();
        events.add(new ContentmentEvent(contentmentSuccess, player.getId(), drawnCard));
        // 天妒等：判定牌生效後技能
        events.addAll(SkillEngine.afterJudgement(this, player, drawnCard));
        return events;
    }

    public int getCurrentRoundPlayerDiscardCount() {
        Player player = currentRound.getCurrentRoundPlayer();
        if (!currentRound.getRoundPhase().equals(RoundPhase.Discard)) {
            throw new IllegalStateException(
                    "棄牌數查詢僅能在棄牌階段呼叫（目前階段：" + currentRound.getRoundPhase() + "）");
        }
        // 克己：本回合未使用過殺 → 略過棄牌階段
        if (SkillEngine.canSkipDiscardPhase(this, player)) {
            return 0;
        }
        // 手牌上限預設 = 當前 HP；HandLimitSkill 可覆寫（目前沒有武將使用）
        return Math.max(0, player.getHandSize() - SkillEngine.handCardLimit(player));
    }

    /**
     * 棄牌階段棄牌。所有檢查都在修改狀態之前完成，任何一項不符即拒絕（400）：
     * 遊戲未結束、目前為棄牌階段、呼叫者是回合玩家、沒有進行中的結算、張數剛好等於需棄張數、每張都是該玩家手牌且不重複。
     *
     * @param playerId 呼叫者玩家 ID；為 null 時略過「呼叫者是回合玩家」檢查（相容尚未傳 playerId 的舊前端）
     */
    public List<DomainEvent> playerDiscardCard(String playerId, List<String> cardIds) {
        checkGameIsNotOver();
        if (!RoundPhase.Discard.equals(currentRound.getRoundPhase())) {
            throw new IllegalStateException(
                    String.format("目前不是棄牌階段（目前階段：%s），不能棄牌", currentRound.getRoundPhase()));
        }
        Player player = currentRound.getCurrentRoundPlayer();
        if (playerId != null && !playerId.equals(player.getId())) {
            throw new IllegalStateException(
                    String.format("玩家 %s 不是目前回合玩家（%s），不能棄牌", playerId, player.getId()));
        }
        if (!topBehavior.isEmpty()) {
            throw new IllegalStateException(
                    String.format("尚有結算進行中（topBehavior size[%s]），不能棄牌", topBehavior.size()));
        }
        if (cardIds == null) {
            throw new IllegalArgumentException("cardIds 不可為空");
        }
        int needToDiscardSize = getCurrentRoundPlayerDiscardCount();
        if (needToDiscardSize <= 0) {
            throw new IllegalStateException(
                    String.format("玩家 %s 目前不需要棄牌", player.getGeneralName()));
        }
        if (cardIds.size() != needToDiscardSize) {
            throw new IllegalArgumentException(
                    String.format("需棄 %d 張，卻給了 %d 張", needToDiscardSize, cardIds.size()));
        }
        if (new HashSet<>(cardIds).size() != cardIds.size()) {
            throw new IllegalArgumentException("棄牌不可重複：" + cardIds);
        }
        for (String cardId : cardIds) {
            if (player.getHand().getCard(cardId).isEmpty()) {
                throw new IllegalArgumentException(
                        String.format("玩家 %s 手牌中沒有 %s", player.getId(), cardId));
            }
        }
        List<HandCard> discardCards = player.discardCards(cardIds);
        graveyard.add(discardCards);
        String message = String.format("玩家 %s 棄牌", player.getGeneralName());
        DomainEvent discardEvent = new DiscardEvent(discardCards, message, player.getId());
        List<DomainEvent> nextRoundEvent = new ArrayList<>();
        nextRoundEvent.add(discardEvent);
        // 連營：棄牌階段棄光最後手牌 → 摸牌
        appendDrawIfLostLastHandCard(player, nextRoundEvent);
        nextRoundEvent.add(new RoundEndEvent());
        nextRoundEvent.addAll(goNextRound(player));
        String drawCardMessage = String.format("玩家 %s 抽了 %d 張牌", currentRound.getCurrentRoundPlayer().getGeneralName(), calculatePlayerCanDrawCardSize(currentRound.getCurrentRoundPlayer()));
        nextRoundEvent.add(getGameStatusEvent(drawCardMessage));
        return nextRoundEvent;
    }

    public List<DomainEvent> goNextRound(Player player) {
        // 不可用 seatingChart.getNextPlayer：回合玩家自己死亡時已被移出座位表，
        // indexOf = -1 會誤跳到 0 號位（issue #231）。改以原始座位順序找下一位存活玩家。
        Player nextPlayer = findNextAlivePlayer(player);
        currentRound = new Round(nextPlayer);
        return playerTakeTurn(nextPlayer);
    }

    private Player findNextAlivePlayer(Player player) {
        // 存活判準沿用座位表成員資格（死亡結算即移出座位表），不用 healthStatus：
        // 測試 fixture 未必有設定 healthStatus
        List<Player> seatedPlayers = seatingChart.getPlayers();
        int seat = players.indexOf(player);
        for (int i = 1; i <= players.size(); i++) {
            Player candidate = players.get((seat + i) % players.size());
            if (seatedPlayers.contains(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("No alive player found after " + player.getId());
    }

    public void askActivePlayerPlayPeachCard() {
        // TODO 通知玩家要出桃
    }

    public void updateRoundInformation(Player targetPlayer, HandCard card) {
        currentRound.setActivePlayer(targetPlayer);
        currentRound.setCurrentCard(card);
    }

    /**
     * 主公死亡的結算訊息。死者由呼叫端（瀕死求桃結算）直接傳入：
     * HP 沒有下限（閃電 3 點、裸衣殺 2 點可把 1 HP 打到 -2 / -1），
     * 不能用 HP == 0 反查死者——會找不到（NoSuchElementException，遊戲卡死），
     * 或撈到更早死、剛好停在 0 HP 的其他玩家而產生錯誤訊息。
     */
    public String createGameOverMessage(Player deadPlayer) {
        String gameOverMessage = "";
        if (deadPlayer.getRoleCard().getRole() == Role.MONARCH) {
            for (Player player : players) {
                gameOverMessage += player.getId() + " " + player.getRoleCard().getRole().getRoleName() + "\n";
            }
            gameOverMessage += "反賊獲勝";
        }
        return gameOverMessage;
    }

    // TODO : 看這些參數可不可以抽到 behavior就好，這樣只需要傳behavior就可以
    public List<DomainEvent> getDamagedEvent(String damagedPlayerId,
                                             String attackerPlayerId,
                                             String cardId,
                                             HandCard card,
                                             String playType,
                                             int originalHp,
                                             Player damagedPlayer,
                                             Round currentRound,
                                             Optional<Behavior> behavior) {
        card.effect(damagedPlayer);
        // 裸衣等傷害加成：attacker 在自己回合用殺/決鬥造成傷害時 +N
        Player boostAttacker = (attackerPlayerId == null || attackerPlayerId.isEmpty())
                ? null
                : players.stream().filter(p -> attackerPlayerId.equals(p.getId())).findFirst().orElse(null);
        int extraDamage = SkillEngine.extraDamage(this, boostAttacker, card);
        if (extraDamage > 0) {
            damagedPlayer.damage(extraDamage);
        }
        PlayerDamagedEvent playerDamagedEvent = createPlayerDamagedEvent(originalHp, damagedPlayer);
        List<DomainEvent> events = new ArrayList<>();
        if (damagedPlayer.isHPGreaterThanZero()) {
            currentRound.setActivePlayer(currentRound.getCurrentRoundPlayer());
            // 判斷要不要產 PlayCardEvent，如果是 playType 是 "qilinBow" 就不產
            if (!PlayType.SYSTEM_INTERNAL.getPlayType().equals(playType)) {
                PlayCardEvent playCardEvent = new PlayCardEvent("不出牌", damagedPlayerId, attackerPlayerId, cardId, playType);
                events.add(playCardEvent);
            }
            behavior.ifPresent(b -> b.setIsOneRound(true));
            events.add(playerDamagedEvent);

            // 武將技：受傷後觸發
            Player attackerPlayer = (attackerPlayerId == null || attackerPlayerId.isEmpty())
                    ? null
                    : players.stream().filter(p -> attackerPlayerId.equals(p.getId())).findFirst().orElse(null);
            int damagePoints = originalHp - damagedPlayer.getHP();
            DamageContext damageContext = new DamageContext(damagedPlayer, attackerPlayer, card, damagePoints);
            events.addAll(SkillEngine.onDamaged(this, damageContext));

            return events;
        } else {
            PlayerDyingEvent playerDyingEvent = createPlayerDyingEvent(damagedPlayer);
            Player firstPeachAskPlayer = DyingAskPeachBehavior.firstPeachAskPlayer(this, damagedPlayer);
            AskPeachEvent askPeachEvent = createAskPeachEvent(firstPeachAskPlayer, damagedPlayer);
            this.enterPhase(new GeneralDying(this));
            currentRound.setDyingPlayer(damagedPlayer);
            currentRound.setActivePlayer(firstPeachAskPlayer);
            // 判斷要不要產 PlayCardEvent，如果是 playType 是 "qilinBow" 就不產
            if (!PlayType.SYSTEM_INTERNAL.getPlayType().equals(playType)) {
                PlayCardEvent playCardEvent = new PlayCardEvent("不出牌", damagedPlayerId, attackerPlayerId, cardId, playType);
                events.add(playCardEvent);
            }
            behavior.ifPresent(b -> b.setIsOneRound(false));

            if (getGamePhase() instanceof GeneralDying) {
                // 為救回後的 SkillEngine replay 帶 pending context（FAQ：曹操救回後可發動奸雄）
                // VirtualKill (e.g. ViperSpear) 不在 PlayCard factory：用 pendingViperSpearDiscardCardIds 帶兩張棄牌
                String pendingSourceCardId;
                List<String> pendingViperSpearDiscardCardIds = null;
                if (card instanceof VirtualKill) {
                    pendingSourceCardId = null;
                    Behavior topAtDamage = behavior.orElse(null);
                    if (topAtDamage instanceof ViperSpearKillBehavior viper) {
                        pendingViperSpearDiscardCardIds = viper.getDiscardedCardIds();
                    } else if (!((VirtualKill) card).getSourceCardIds().isEmpty()) {
                        // 轉化殺（武聖 / 龍膽）：沿用同一欄位帶真實來源牌，救回後奸雄取這些牌
                        pendingViperSpearDiscardCardIds = ((VirtualKill) card).getSourceCardIds();
                    }
                } else {
                    pendingSourceCardId = card.getId();
                }
                DyingAskPeachBehavior dying = new DyingAskPeachBehavior(this, damagedPlayer, getPlayers().stream().map(Player::getId).toList(),
                        damagedPlayer, cardId, playType, null,
                        pendingSourceCardId, attackerPlayerId, pendingViperSpearDiscardCardIds);
                dying.setPendingDamagePoints(originalHp - damagedPlayer.getHP());
                updateTopBehavior(dying);
            }
            events.addAll(List.of(playerDamagedEvent, playerDyingEvent, askPeachEvent));
            return events;
        }
    }

    /**
     * 失去體力（不是傷害）使 HP ≤ 0 → 進入瀕死求桃。
     * 失去體力沒有傷害來源，也不觸發任何受傷後技能（奸雄／反饋／剛烈…）。
     *
     * @param drawOnRevival 被救回後補摸的牌數（苦肉 = 2；死了就不摸）
     */
    public List<DomainEvent> enterDyingByHpLoss(Player player, int originalHp, int drawOnRevival) {
        List<DomainEvent> events = new ArrayList<>();
        events.add(createPlayerDamagedEvent(originalHp, player));
        this.enterPhase(new GeneralDying(this));
        currentRound.setDyingPlayer(player);
        Player firstPeachAskPlayer = DyingAskPeachBehavior.firstPeachAskPlayer(this, player);
        currentRound.setActivePlayer(firstPeachAskPlayer);
        DyingAskPeachBehavior dying = new DyingAskPeachBehavior(this, player,
                getPlayers().stream().map(Player::getId).toList(), player,
                null, PlayType.SYSTEM_INTERNAL.getPlayType(), null);
        dying.setPendingDrawOnRevival(drawOnRevival);
        updateTopBehavior(dying);
        events.add(createPlayerDyingEvent(player));
        events.add(createAskPeachEvent(firstPeachAskPlayer, player));
        return events;
    }

    /**
     * 武將技造成的傷害（反間等）：有傷害來源、沒有造成傷害的牌。
     * <ul>
     *   <li>目標存活 → 觸發受傷後技能（反饋 / 剛烈 / 遺計…；奸雄因沒有牌不觸發）</li>
     *   <li>HP ≤ 0 → 進入瀕死求桃，並記下傷害來源（擊殺獎勵／懲罰用）</li>
     * </ul>
     * 呼叫前，caller 要先移除自己已完成的等待 behavior：受傷後技能只在 top 為空或相容 behavior 時觸發。
     * 已知限制：被救回後不會補觸發受傷後技能（DyingAskPeachBehavior 的 replay 需要來源牌）。
     */
    public List<DomainEvent> dealSkillDamage(Player source, Player target, int amount) {
        int originalHp = target.getHP();
        target.damage(amount);
        List<DomainEvent> events = new ArrayList<>();
        events.add(createPlayerDamagedEvent(originalHp, target));
        if (target.isHPGreaterThanZero()) {
            events.addAll(SkillEngine.onDamaged(this,
                    new com.gaas.threeKingdoms.skill.context.DamageContext(target, source, null, originalHp - target.getHP())));
            return events;
        }
        this.enterPhase(new GeneralDying(this));
        currentRound.setDyingPlayer(target);
        Player firstPeachAskPlayer = DyingAskPeachBehavior.firstPeachAskPlayer(this, target);
        currentRound.setActivePlayer(firstPeachAskPlayer);
        DyingAskPeachBehavior dying = new DyingAskPeachBehavior(this, target, getPlayers().stream().map(Player::getId).toList(),
                target, null, PlayType.SYSTEM_INTERNAL.getPlayType(), null,
                null, source == null ? null : source.getId(), null);
        dying.setPendingDamagePoints(originalHp - target.getHP());
        updateTopBehavior(dying);
        events.add(createPlayerDyingEvent(target));
        events.add(createAskPeachEvent(firstPeachAskPlayer, target));
        return events;
    }

    private PlayerDyingEvent createPlayerDyingEvent(Player player) {
        return new PlayerDyingEvent(player);
    }

    private AskPeachEvent createAskPeachEvent(Player player, Player dyingPlayer) {
        return new AskPeachEvent(player, dyingPlayer);
    }

    private PlayerDamagedEvent createPlayerDamagedEvent(int originalHp, Player damagedPlayer) {
        return new PlayerDamagedEvent(damagedPlayer, originalHp, damagedPlayer.getHP());
    }

    public Stack<Behavior> getTopBehavior() {
        return topBehavior;
    }

    public void setTopBehavior(Stack<Behavior> topBehavior) {
        this.topBehavior = topBehavior;
    }

    public SeatingChart getSeatingChart() {
        return seatingChart;
    }

    public List<Player> getWinners() {
        return winners;
    }

    public void setWinners(List<Player> winners) {
        this.winners = winners;
    }

    public GamePhase getGamePhase() {
        return gamePhase;
    }

    public String getGameId() {
        return gameId;
    }

    public void setGameId(String gameId) {
        this.gameId = gameId;
    }

    public List<Player> getPlayers() {
        return players;
    }

    public Graveyard getGraveyard() {
        return graveyard;
    }

    public Round getCurrentRound() {
        return currentRound;
    }

    public void setCurrentRound(Round currentRound) {
        this.currentRound = currentRound;
    }

    public void setPlayers(List<Player> players) {
        this.players = players;
        seatingChart = new SeatingChart(new ArrayList<>(players));
    }

    /** 克己「本回合使用或打出過殺」：只記錄回合玩家自己的殺（其他人打出的殺與本回合無關）。 */
    private void markKillPlayedIfCurrentRoundPlayer(Player player) {
        if (currentRound.getCurrentRoundPlayer() != null
                && currentRound.getCurrentRoundPlayer().getId().equals(player.getId())) {
            currentRound.setKillPlayedThisTurn(true);
        }
    }

    public void removeDyingPlayer(Player player) {
        seatingChart.getPlayers().remove(player);
        player.setHealthStatus(HealthStatus.DEATH);
        discardAllCardsOfDeadPlayer(player);
    }

    /**
     * 死亡：手牌、裝備區、判定區的牌全部進棄牌堆。
     * 原本只把玩家移出座位表，牌留在死者身上 → 從牌堆循環中永久消失，牌越玩越少。
     * 直接移除、不經一般「失去裝備」流程：死者不觸發梟姬等失去牌的技能。
     */
    private void discardAllCardsOfDeadPlayer(Player player) {
        graveyard.add(player.discardAllCards());
        graveyard.add(new ArrayList<HandCard>(player.discardAllEquipment()));
        List<HandCard> delayScrolls = new ArrayList<>(player.getDelayScrollCards());
        player.getDelayScrollCards().clear();
        graveyard.add(delayScrolls);
    }

    public void setDeck(Deck deck) {
        this.deck = deck;
    }

    public Deck getDeck() {
        return deck;
    }

    public Player getPlayer(String playerId) {
        return players.stream().filter(p -> p.getId().equals(playerId)).findFirst().orElseThrow();
    }

    public Player getActivePlayer() {
        return currentRound.getActivePlayer();
    }

    public Player getPrePlayer(Player player) {
        return seatingChart.getPrePlayer(player);
    }

    public Player getNextPlayer(Player player) {
        return seatingChart.getNextPlayer(player);
    }

    public void enterPhase(GamePhase gamePhase) {
        this.gamePhase = gamePhase;
    }

    public Behavior peekTopBehavior() {
        return topBehavior.peek();
    }

    public Optional<Behavior> peekTopBehaviorSecondElement() {
        return topBehavior.size() >= 2 ? Optional.ofNullable(topBehavior.get(topBehavior.size() - 2)) : Optional.empty();
    }

    public void removeTopBehavior() {
        topBehavior.pop();
    }

    public void updateTopBehavior(Behavior behavior) {
        if (behavior != null)
            topBehavior.add(behavior);
    }

    public boolean isTopBehaviorEmpty() {
        return topBehavior.empty();
    }

    public List<HandCard> drawCardForCardEffect(int needCount) {
        refreshDeckWhenCardsNumLessThen(needCount);
        List<HandCard> cards = deck.deal(needCount);
        graveyard.add(cards);
        return cards;
    }

    /**
     * 從牌堆亮出牌到處理區（如五穀豐登）：不進棄牌堆，由呼叫端負責結算後的去向
     * （被選走進手牌，剩餘的置入棄牌堆）。與 drawCardForCardEffect 不同，後者用於判定牌、會直接入棄牌堆。
     */
    public List<HandCard> revealCardsFromDeck(int needCount) {
        refreshDeckWhenCardsNumLessThen(needCount);
        return deck.deal(needCount);
    }

    public GameStatusEvent getGameStatusEvent(String message) {
        List<PlayerEvent> playerEvents = getPlayers().stream().map(PlayerEvent::new).toList();
        RoundEvent roundEvent = new RoundEvent(currentRound);
        return new GameStatusEvent(gameId, playerEvents, roundEvent, gamePhase.getPhaseName(), message);
    }

    public List<DomainEvent> getGameStatusEventInList(String message) {
        return List.of(getGameStatusEvent(message));
    }

    public List<DomainEvent> playerActivateYinYangSwords(String playerId, AskActivateYinYangSwordsEvent.Choice choice) {
        checkGameIsNotOver();
        if (topBehavior.isEmpty()) {
            throw new IllegalStateException("No active behavior waiting for YinYangSwords activation");
        }
        Behavior behavior = topBehavior.peek();
        if (!(behavior instanceof WaitingYinYangSwordsActivationBehavior)) {
            throw new IllegalStateException("Current behavior is not WaitingYinYangSwordsActivationBehavior");
        }
        WaitingYinYangSwordsActivationBehavior activationBehavior = (WaitingYinYangSwordsActivationBehavior) behavior;
        List<DomainEvent> events = activationBehavior.resolveChoice(playerId, choice);
        removeCompletedBehaviors();
        return events;
    }

    public List<DomainEvent> playerUseYinYangSwordsEffect(String playerId, YinYangSwordsEffectEvent.Choice choice, String cardId) {
        checkGameIsNotOver();
        if (topBehavior.isEmpty()) {
            throw new IllegalStateException("No active behavior waiting for YinYangSwords effect response");
        }
        Behavior behavior = topBehavior.peek();
        if (!(behavior instanceof WaitingYinYangSwordsResponseBehavior)) {
            throw new IllegalStateException("Current behavior is not WaitingYinYangSwordsResponseBehavior");
        }
        WaitingYinYangSwordsResponseBehavior yinYangBehavior = (WaitingYinYangSwordsResponseBehavior) behavior;
        List<DomainEvent> events = yinYangBehavior.resolveChoice(playerId, choice, cardId);
        removeCompletedBehaviors();
        return events;
    }

    public List<DomainEvent> playerUseGreenDragonCrescentBladeEffect(String playerId, AskGreenDragonCrescentBladeEffectEvent.Choice choice, String killCardId) {
        checkGameIsNotOver();
        if (topBehavior.isEmpty()) {
            throw new IllegalStateException("No active behavior waiting for GreenDragonCrescentBlade effect response");
        }
        Behavior behavior = topBehavior.peek();
        if (!(behavior instanceof WaitingGreenDragonCrescentBladeResponseBehavior)) {
            throw new IllegalStateException("Current behavior is not WaitingGreenDragonCrescentBladeResponseBehavior");
        }
        WaitingGreenDragonCrescentBladeResponseBehavior gdcbBehavior = (WaitingGreenDragonCrescentBladeResponseBehavior) behavior;
        List<DomainEvent> events = gdcbBehavior.resolveChoice(playerId, choice, killCardId);
        removeCompletedBehaviors();
        return events;
    }

    public List<DomainEvent> playerUseJianXiongEffect(String playerId, AskJianXiongEffectEvent.Choice choice) {
        checkGameIsNotOver();
        if (topBehavior.isEmpty()) {
            throw new IllegalStateException("No active behavior waiting for JianXiong effect response");
        }
        Behavior behavior = topBehavior.peek();
        if (!(behavior instanceof WaitingJianXiongResponseBehavior)) {
            throw new IllegalStateException("Current behavior is not WaitingJianXiongResponseBehavior");
        }
        WaitingJianXiongResponseBehavior jxBehavior = (WaitingJianXiongResponseBehavior) behavior;
        List<DomainEvent> events = jxBehavior.resolveChoice(playerId, choice);
        removeCompletedBehaviors();
        return settleIdleTurn(events);
    }

    public List<DomainEvent> playerUseSkillEffect(String playerId, String skillName, String choice,
                                                  List<String> cardIds, String targetPlayerId) {
        return playerUseSkillEffect(playerId, skillName, choice, cardIds, targetPlayerId, null);
    }

    /**
     * @param targetPlayerIds 選填：與 cardIds 逐張對應的接收者（出牌階段主動技如仁德一次分給多人；
     *                        WaitingSkillEffect 詢問交給 ChoiceResolvableSkill 決定，如遺計分牌）；
     *                        其他分支帶了會被拒絕
     */
    public List<DomainEvent> playerUseSkillEffect(String playerId, String skillName, String choice,
                                                  List<String> cardIds, String targetPlayerId,
                                                  List<String> targetPlayerIds) {
        checkGameIsNotOver();
        boolean hasPerCardTargets = targetPlayerIds != null && !targetPlayerIds.isEmpty();
        if (topBehavior.isEmpty()) {
            // proactive 分支：出牌階段主動發動（轉化技 / 制衡 / 苦肉 / 仁德...）
            if (findConversionSkill(playerId, skillName) != null) {
                rejectPerCardTargets(hasPerCardTargets, skillName);
                return applyConversionActive(playerId, skillName, choice, cardIds, targetPlayerId);
            }
            return activatePhaseSkill(playerId, skillName, choice, cardIds, targetPlayerId, targetPlayerIds);
        }
        Behavior behavior = topBehavior.peek();
        if (!(behavior instanceof com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior)) {
            // 逐張接收者只開放給出牌階段主動技與 ChoiceResolvableSkill（遺計分牌）；其餘回應分支一律拒絕
            rejectPerCardTargets(hasPerCardTargets, skillName);
        }
        if (behavior instanceof com.gaas.threeKingdoms.behavior.behavior.WaitingJiJiangResponseBehavior jiJiang) {
            List<DomainEvent> events = jiJiang.resolveChoice(playerId, choice, cardIds);
            removeCompletedBehaviors();
            return settleIdleTurn(events);
        }
        if (behavior instanceof BorrowedSwordBehavior borrowedSword
                && com.gaas.threeKingdoms.skill.shu.JiJiangSkill.SKILL_NAME.equals(skillName)) {
            // 激將：劉備被借刀殺人要求出殺 → 由蜀將代出
            Player self = getPlayer(playerId);
            com.gaas.threeKingdoms.skill.shu.JiJiangSkill jiJiang =
                    com.gaas.threeKingdoms.skill.registry.SkillRegistry.of(self.getGeneralCard().getGeneralId()).stream()
                            .filter(sk -> sk instanceof com.gaas.threeKingdoms.skill.shu.JiJiangSkill)
                            .map(sk -> (com.gaas.threeKingdoms.skill.shu.JiJiangSkill) sk)
                            .findFirst()
                            .orElseThrow(() -> new IllegalStateException(playerId + " has no skill 激將"));
            List<DomainEvent> events = jiJiang.activateForBorrowedSword(this, self, choice, borrowedSword);
            removeCompletedBehaviors();
            return events;
        }
        if (!(behavior instanceof com.gaas.threeKingdoms.behavior.behavior.WaitingSkillEffectBehavior waiting)) {
            // 轉化技 response 分支：被殺問閃時當閃打出 / 南蠻決鬥需殺時當殺打出
            if (findConversionSkill(playerId, skillName) != null) {
                return settleIdleTurn(applyConversionResponse(playerId, skillName, choice, cardIds, targetPlayerId));
            }
            throw new IllegalStateException("Current behavior is not WaitingSkillEffectBehavior");
        }
        if (!waiting.getSkillName().equals(skillName)) {
            throw new IllegalStateException(String.format(
                    "Waiting skill is %s, not %s", waiting.getSkillName(), skillName));
        }
        List<DomainEvent> events = waiting.resolveChoice(playerId, choice, cardIds, targetPlayerId, targetPlayerIds);
        removeCompletedBehaviors();
        return settleIdleTurn(events);
    }

    /**
     * 護駕代閃：把 player 的一張手牌當閃打出並放進棄牌堆（閃，或甄姬以傾國轉化的黑色手牌）。
     * 不合法 → IllegalArgumentException，牌不會移動。
     */
    public List<DomainEvent> discardAsDodge(Player player, String cardId) {
        HandCard card = player.getHand().getCard(cardId)
                .orElseThrow(() -> new IllegalArgumentException("Card not in hand: " + cardId));
        List<DomainEvent> events = new ArrayList<>();
        if (!PlayCard.isDodgeCard(cardId)) {
            com.gaas.threeKingdoms.skill.trigger.CardConversionSkill conversion =
                    findDodgeConversionSkill(player.getId(), card);
            if (conversion == null) {
                throw new IllegalArgumentException("Card is not a Dodge and cannot be converted to one: " + cardId);
            }
            events.add(new SkillEffectEvent(conversion.getSkillName(), player, true, List.of(cardId), null,
                    conversionMessage(player, conversion.getSkillName(), card,
                            com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_DODGE, null)));
        }
        graveyard.add(player.playCard(cardId));
        return events;
    }

    /** 玩家是否有可把指定牌當閃打出的轉化技（傾國：黑色手牌 / 龍膽：殺）。 */
    private com.gaas.threeKingdoms.skill.trigger.CardConversionSkill findDodgeConversionSkill(String playerId, HandCard source) {
        Player self = getPlayer(playerId);
        return com.gaas.threeKingdoms.skill.registry.SkillRegistry.of(self.getGeneralCard().getGeneralId()).stream()
                .filter(sk -> sk instanceof com.gaas.threeKingdoms.skill.trigger.CardConversionSkill)
                .map(sk -> (com.gaas.threeKingdoms.skill.trigger.CardConversionSkill) sk)
                .filter(sk -> sk.canConvert(source, com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_DODGE))
                .findFirst().orElse(null);
    }

    /** player 能否以武聖／龍膽把 cardId（手牌；技能允許時含裝備區）當殺；不能時回 null。 */
    private com.gaas.threeKingdoms.skill.trigger.CardConversionSkill findKillConversion(Player player, String cardId) {
        for (com.gaas.threeKingdoms.skill.Skill skill : com.gaas.threeKingdoms.skill.registry.SkillRegistry.of(player.getGeneralCard().getGeneralId())) {
            if (skill instanceof com.gaas.threeKingdoms.skill.trigger.CardConversionSkill conversion) {
                HandCard source = player.getHand().getCard(cardId)
                        .orElseGet(() -> findEquipmentConversionSource(player, conversion, cardId));
                if (source != null && conversion.canConvert(source, com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_KILL)) {
                    return conversion;
                }
            }
        }
        return null;
    }

    /** player 能否把 cardId 當殺打出：手上的殺，或能以武聖／龍膽轉化的牌。 */
    public boolean canUseAsKill(Player player, String cardId) {
        return player.getHand().getCard(cardId).filter(card -> card instanceof Kill).isPresent()
                || findKillConversion(player, cardId) != null;
    }

    /**
     * 把 player 的一張牌當殺打出並放進棄牌堆：手牌的殺直接用；否則以武聖／龍膽轉化
     * （加上技能事件，回傳帶來源牌 id 的 VirtualKill）。都不行 → IllegalArgumentException，牌不會移動。
     */
    public HandCard discardAsKill(Player player, String cardId, Player target, List<DomainEvent> events) {
        HandCard inHand = player.getHand().getCard(cardId).orElse(null);
        if (inHand instanceof Kill) {
            graveyard.add(player.playCard(cardId));
            return inHand;
        }
        com.gaas.threeKingdoms.skill.trigger.CardConversionSkill conversion = findKillConversion(player, cardId);
        if (conversion == null) {
            throw new IllegalArgumentException("Card is not a Kill and cannot be converted to one: " + cardId);
        }
        com.gaas.threeKingdoms.handcard.equipmentcard.EquipmentCard equipmentSource =
                findEquipmentConversionSource(player, conversion, cardId);
        HandCard source = equipmentSource != null ? equipmentSource : inHand;
        events.add(new SkillEffectEvent(conversion.getSkillName(), player, true, List.of(cardId),
                target == null ? null : target.getId(),
                conversionMessage(player, conversion.getSkillName(), source,
                        com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_KILL, target)));
        events.addAll(discardConversionSource(player, cardId, equipmentSource));
        return new VirtualKill(List.of(cardId));
    }

    private com.gaas.threeKingdoms.skill.trigger.CardConversionSkill findConversionSkill(String playerId, String skillName) {
        Player self = getPlayer(playerId);
        return com.gaas.threeKingdoms.skill.registry.SkillRegistry.of(self.getGeneralCard().getGeneralId()).stream()
                .filter(sk -> sk instanceof com.gaas.threeKingdoms.skill.trigger.CardConversionSkill
                        && sk.getSkillName().equals(skillName))
                .map(sk -> (com.gaas.threeKingdoms.skill.trigger.CardConversionSkill) sk)
                .findFirst().orElse(null);
    }

    /** 轉化技主動使用（KILL / DISMANTLE / CONTENTMENT）— choice = 轉化目標型別。 */
    private List<DomainEvent> applyConversionActive(String playerId, String skillName, String as,
                                                    List<String> cardIds, String targetPlayerId) {
        checkIsCurrentRoundValid(playerId);
        checkIsActionPhase(skillName);
        Player self = getPlayer(playerId);
        com.gaas.threeKingdoms.skill.trigger.CardConversionSkill skill = findConversionSkill(playerId, skillName);
        if (cardIds == null || cardIds.size() != 1) {
            throw new IllegalArgumentException("Conversion requires exactly 1 source card");
        }
        String sourceId = cardIds.get(0);
        com.gaas.threeKingdoms.handcard.equipmentcard.EquipmentCard equipmentSource =
                findEquipmentConversionSource(self, skill, sourceId);
        HandCard source = equipmentSource != null ? equipmentSource : self.getHand().getCard(sourceId)
                .orElseThrow(() -> new IllegalArgumentException(sourceNotFoundMessage(skill, sourceId)));
        if (!skill.canConvert(source, as)) {
            throw new IllegalArgumentException(String.format("%s 不能把 %s 當 %s", skillName, sourceId, as));
        }
        if (targetPlayerId == null) {
            throw new IllegalArgumentException("Conversion active play requires targetPlayerId");
        }
        Player target = requireAliveTarget(targetPlayerId);

        // 裝備區來源：先離開裝備區再驗證（攻擊距離、諸葛連弩等以失去該裝備後計算），驗證失敗就裝回去
        com.gaas.threeKingdoms.player.Equipment equipmentBefore = null;
        if (equipmentSource != null) {
            com.gaas.threeKingdoms.player.Equipment eq = self.getEquipment();
            equipmentBefore = new com.gaas.threeKingdoms.player.Equipment(
                    eq.getPlusOne(), eq.getMinusOne(), eq.getArmor(), eq.getWeapon());
            eq.removeEquipment(sourceId);
        }
        try {
            validateActiveConversionTarget(self, target, as, sourceId);
        } catch (RuntimeException e) {
            if (equipmentBefore != null) {
                com.gaas.threeKingdoms.player.Equipment eq = self.getEquipment();
                eq.setPlusOne(equipmentBefore.getPlusOne());
                eq.setMinusOne(equipmentBefore.getMinusOne());
                eq.setArmor(equipmentBefore.getArmor());
                eq.setWeapon(equipmentBefore.getWeapon());
            }
            throw e;
        }

        List<DomainEvent> events = new ArrayList<>();
        events.add(new com.gaas.threeKingdoms.events.SkillEffectEvent(
                skillName, playerId, true, List.of(sourceId), targetPlayerId,
                conversionMessage(self, skillName, source, as, target)));
        if (equipmentSource != null) {
            // 各 behavior 的 playerAction 都從手牌取出 cardId（→ 棄牌堆 / 判定區），
            // 已離開裝備區的來源牌先放進手牌，交給 behavior 照原流程取走
            self.getHand().addCardToHand(equipmentSource);
            // 失去裝備 hook（梟姬）：失去當下即摸，須在 behavior 的 getGameStatusEvent 快照之前
            events.addAll(SkillEngine.afterLoseEquipment(this, self, 1));
        }

        Behavior behavior = switch (as) {
            case com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_KILL -> {
                currentRound.setShowKill(true);
                currentRound.setKillPlayedThisTurn(true);
                // card = VirtualKill（傷害結算用，帶來源牌 id 供奸雄取牌），cardId = 來源牌（事件顯示真實牌、來源牌→墓地）
                yield new NormalActiveKillBehavior(
                        this, self, new ArrayList<>(List.of(targetPlayerId)), self,
                        sourceId, PlayType.ACTIVE.getPlayType(), new VirtualKill(List.of(sourceId)));
            }
            case com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_DISMANTLE -> {
                List<String> reaction = new ArrayList<>(List.of(playerId, targetPlayerId));
                HandCard converted = new com.gaas.threeKingdoms.handcard.scrollcard.Dismantle(PlayCard.valueOf(sourceId));
                yield new com.gaas.threeKingdoms.behavior.behavior.DismantleBehavior(
                        this, self, reaction, target, sourceId, PlayType.ACTIVE.getPlayType(), converted);
            }
            case com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_CONTENTMENT -> {
                HandCard converted = new Contentment(PlayCard.valueOf(sourceId));
                yield new com.gaas.threeKingdoms.behavior.behavior.ContentmentBehavior(
                        this, self, new ArrayList<>(List.of(targetPlayerId)), target,
                        sourceId, PlayType.ACTIVE.getPlayType(), converted);
            }
            default -> throw new IllegalStateException("Unsupported active conversion: " + as);
        };
        updateTopBehavior(behavior);
        events.addAll(behavior.playerAction());
        removeCompletedBehaviors();
        return events;
    }

    /**
     * 轉化技 SkillEffectEvent 的訊息：寫出武將名、來源牌與轉化後的牌，
     * 例「趙雲 發動龍膽，將 紅心2 閃 當 殺 對 甘寧 使用」/「甄姬 發動傾國，將 黑桃5 殺 當 閃 打出」。
     * （原本是預設的「龍膽：playerId 發動」，看不出把哪張牌當成什麼）
     */
    private String conversionMessage(Player self, String skillName, HandCard source, String as, Player target) {
        String convertedName = switch (as) {
            case com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_KILL -> "殺";
            case com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_DODGE -> "閃";
            case com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_DISMANTLE -> "過河拆橋";
            case com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_CONTENTMENT -> "樂不思蜀";
            default -> as;
        };
        String usage = target == null ? "打出" : String.format("對 %s 使用", target.getGeneralName());
        return String.format("%s 發動%s，將 %s 當 %s %s",
                self.getGeneralName(), skillName, source.judgementDescription(), convertedName, usage);
    }

    /** 主動轉化的目標合法性（裝備區來源此時已離開裝備區）。 */
    private void validateActiveConversionTarget(Player self, Player target, String as, String sourceId) {
        switch (as) {
            case com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_KILL -> {
                if (self.getId().equals(target.getId())) {
                    throw new IllegalArgumentException("Cannot target self");
                }
                if (!isInAttackRange(self, target)) {
                    throw new IllegalStateException("target is not in attack range");
                }
                if (SkillEngine.isImmuneToCard(target, new VirtualKill())) {
                    throw new IllegalStateException("target cannot be targeted by Kill (immunity skill)");
                }
                if (currentRound.isShowKill() && !(self.getEquipmentWeaponCard() instanceof RepeatingCrossbowCard)
                        && !SkillEngine.isKillCountUnlimited(self)) {
                    throw new IllegalStateException("Player already played Kill Card");
                }
            }
            case com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_DISMANTLE -> {
                if (self.getId().equals(target.getId())) {
                    throw new IllegalArgumentException("不可以對自己出過河拆橋");
                }
                if (target.getHandSize() == 0 && !target.getEquipment().hasAnyEquipment()
                        && !target.hasAnyDelayScrollCard()) {
                    throw new IllegalArgumentException("對象沒手牌、裝備或者判定區的牌");
                }
            }
            case com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_CONTENTMENT -> {
                if (self.getId().equals(target.getId())) {
                    throw new IllegalArgumentException("不可以對自己出樂不思蜀");
                }
                if (SkillEngine.isImmuneToCard(target, new Contentment(PlayCard.valueOf(sourceId)))) {
                    throw new IllegalStateException("target cannot be targeted by Contentment (immunity skill)");
                }
                if (target.hasAnyContentmentCard()) {
                    throw new IllegalArgumentException(target.getId() + " 已經有樂不思蜀");
                }
            }
            default -> throw new IllegalArgumentException("Unsupported active conversion: " + as);
        }
    }

    /**
     * 轉化來源牌在裝備區時回傳該裝備（技能須 allowsEquipmentSource）；在手牌或不允許裝備區時回 null。
     * 手牌優先（同一張牌不會同時在兩處）。
     */
    private com.gaas.threeKingdoms.handcard.equipmentcard.EquipmentCard findEquipmentConversionSource(
            Player self, com.gaas.threeKingdoms.skill.trigger.CardConversionSkill skill, String sourceId) {
        if (!skill.allowsEquipmentSource() || self.getHand().getCard(sourceId).isPresent()) {
            return null;
        }
        return self.getEquipment().getAllEquipmentCards().stream()
                .filter(c -> c.getId().equals(sourceId))
                .findFirst().orElse(null);
    }

    private String sourceNotFoundMessage(com.gaas.threeKingdoms.skill.trigger.CardConversionSkill skill, String sourceId) {
        return (skill.allowsEquipmentSource() ? "Source card not in hand or equipment: " : "Source card not in hand: ")
                + sourceId;
    }

    /** 轉化技 response 使用（DODGE 回應問閃 / KILL 回應南蠻、決鬥）。 */
    private List<DomainEvent> applyConversionResponse(String playerId, String skillName, String as,
                                                      List<String> cardIds, String targetPlayerId) {
        Player self = getPlayer(playerId);
        com.gaas.threeKingdoms.skill.trigger.CardConversionSkill skill = findConversionSkill(playerId, skillName);
        if (cardIds == null || cardIds.size() != 1) {
            throw new IllegalArgumentException("Conversion requires exactly 1 source card");
        }
        String sourceId = cardIds.get(0);
        com.gaas.threeKingdoms.handcard.equipmentcard.EquipmentCard equipmentSource =
                findEquipmentConversionSource(self, skill, sourceId);
        HandCard source = equipmentSource != null ? equipmentSource : self.getHand().getCard(sourceId)
                .orElseThrow(() -> new IllegalArgumentException(sourceNotFoundMessage(skill, sourceId)));
        if (!skill.canConvert(source, as)) {
            throw new IllegalArgumentException(String.format("%s 不能把 %s 當 %s", skillName, sourceId, as));
        }
        Behavior top = topBehavior.peek();

        switch (as) {
            case com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_DODGE -> {
                if (!(top instanceof com.gaas.threeKingdoms.behavior.HuJiaCompatibleAskDodgeBehavior dodgeHost)) {
                    throw new IllegalStateException("Current behavior does not accept dodge response: "
                            + top.getClass().getSimpleName());
                }
                if (!top.getReactionPlayers().contains(playerId)) {
                    throw new IllegalStateException(playerId + " is not asked to dodge");
                }
                // 來源牌棄到墓地，視為打出閃（與護駕代閃同一個 host hook）
                List<DomainEvent> events = new ArrayList<>();
                events.add(new com.gaas.threeKingdoms.events.SkillEffectEvent(
                        skillName, playerId, true, List.of(sourceId), null,
                        conversionMessage(self, skillName, source, as, null)));
                events.addAll(discardConversionSource(self, sourceId, equipmentSource));
                events.addAll(dodgeHost.acceptDodgeFromHuJia(playerId, playerId, sourceId));
                removeCompletedBehaviors();
                return events;
            }
            case com.gaas.threeKingdoms.skill.trigger.CardConversionSkill.AS_KILL -> {
                // 南蠻入侵 / 決鬥 / 借刀殺人需要殺 — 走 virtual kill response 通道（事件為來源牌的 PlayCardEvent）
                // 棄牌前先確認目標（借刀殺人只能殺 C；請求空白時補上 C）
                String killTargetId = top.resolveVirtualKillTarget(playerId, targetPlayerId);
                // 空城等免疫：目標在 B 回應前可能已失去最後一張手牌
                top.validateBeforeVirtualKillResponse(playerId, killTargetId);
                List<DomainEvent> events = new ArrayList<>();
                // 借刀殺人帶攻擊目標 → 「對 X 使用」；南蠻 / 決鬥沒有目標 → 「打出」
                Player killTarget = killTargetId == null ? null : players.stream()
                        .filter(p -> p.getId().equals(killTargetId)).findFirst().orElse(null);
                events.add(new com.gaas.threeKingdoms.events.SkillEffectEvent(
                        skillName, playerId, true, List.of(sourceId), null,
                        conversionMessage(self, skillName, source, as, killTarget)));
                events.addAll(discardConversionSource(self, sourceId, equipmentSource));
                // 轉化殺打出也算「打出過殺」（克己）
                markKillPlayedIfCurrentRoundPlayer(self);
                events.addAll(top.acceptVirtualKillResponse(playerId, killTargetId, new VirtualKill(), List.of(sourceId),
                        com.gaas.threeKingdoms.behavior.VirtualKillResponseSource.conversion(skillName)));
                removeCompletedBehaviors();
                return events;
            }
            default -> throw new IllegalArgumentException("Unsupported response conversion: " + as);
        }
    }

    /**
     * 轉化來源牌進棄牌堆：手牌直接打出；裝備區的牌離開裝備區並觸發失去裝備 hook（梟姬，
     * 失去當下即摸 → 須在後續 getGameStatusEvent 快照之前）。
     */
    private List<DomainEvent> discardConversionSource(Player self, String sourceId,
                                                      com.gaas.threeKingdoms.handcard.equipmentcard.EquipmentCard equipmentSource) {
        if (equipmentSource == null) {
            graveyard.add(self.playCard(sourceId));
            return List.of();
        }
        self.getEquipment().removeEquipment(sourceId);
        graveyard.add(equipmentSource);
        return SkillEngine.afterLoseEquipment(this, self, 1);
    }

    /**
     * 出牌階段主動技（制衡 / 苦肉 / 反間 / 結姻 / 仁德 / 激將）與主動轉化（武聖 / 奇襲 / 國色...）只能在
     * 自己的出牌階段發動。棄牌階段 topBehavior 也是空的，沒有這道檢查就能在棄牌階段制衡、苦肉。
     */
    private void checkIsActionPhase(String skillName) {
        if (!RoundPhase.Action.equals(currentRound.getRoundPhase())) {
            throw new IllegalStateException(String.format("%s 只能在出牌階段發動（目前階段：%s）",
                    skillName, currentRound.getRoundPhase()));
        }
    }

    private static void rejectPerCardTargets(boolean hasPerCardTargets, String skillName) {
        if (hasPerCardTargets) {
            throw new IllegalArgumentException(skillName + " 不支援 targetPlayerIds（逐張指定接收者）");
        }
    }

    private List<DomainEvent> activatePhaseSkill(String playerId, String skillName, String choice,
                                                 List<String> cardIds, String targetPlayerId,
                                                 List<String> targetPlayerIds) {
        checkIsCurrentRoundValid(playerId);
        checkIsActionPhase(skillName);
        Player self = getPlayer(playerId);
        com.gaas.threeKingdoms.skill.trigger.ActivePhaseSkill skill =
                com.gaas.threeKingdoms.skill.registry.SkillRegistry.of(self.getGeneralCard().getGeneralId()).stream()
                        .filter(sk -> sk instanceof com.gaas.threeKingdoms.skill.trigger.ActivePhaseSkill
                                && sk.getSkillName().equals(skillName))
                        .map(sk -> (com.gaas.threeKingdoms.skill.trigger.ActivePhaseSkill) sk)
                        .findFirst()
                        .orElseThrow(() -> new IllegalStateException(
                                String.format("%s has no active skill named %s", playerId, skillName)));
        List<DomainEvent> events = skill.activate(this, self, choice, cardIds, targetPlayerId, targetPlayerIds);
        removeCompletedBehaviors();
        return events;
    }

    public List<DomainEvent> playerUseHuJiaEffect(String playerId,
                                                  com.gaas.threeKingdoms.events.AskHuJiaEffectEvent.Choice choice,
                                                  String cardId) {
        checkGameIsNotOver();
        if (topBehavior.isEmpty()) {
            throw new IllegalStateException("No active behavior waiting for HuJia effect response");
        }
        Behavior behavior = topBehavior.peek();
        if (!(behavior instanceof com.gaas.threeKingdoms.behavior.behavior.WaitingHuJiaResponseBehavior huJia)) {
            throw new IllegalStateException("Current behavior is not WaitingHuJiaResponseBehavior");
        }
        List<DomainEvent> events = huJia.resolveChoice(playerId, choice, cardId);
        removeCompletedBehaviors();
        return settleIdleTurn(events);
    }

    public List<DomainEvent> playerUseStonePiercingAxeEffect(String playerId, AskStonePiercingAxeEffectEvent.Choice choice, List<String> discardCardIds) {
        checkGameIsNotOver();
        if (topBehavior.isEmpty()) {
            throw new IllegalStateException("No active behavior waiting for StonePiercingAxe effect response");
        }
        Behavior behavior = topBehavior.peek();
        if (!(behavior instanceof WaitingStonePiercingAxeResponseBehavior)) {
            throw new IllegalStateException("Current behavior is not WaitingStonePiercingAxeResponseBehavior");
        }
        WaitingStonePiercingAxeResponseBehavior spaBehavior = (WaitingStonePiercingAxeResponseBehavior) behavior;
        List<DomainEvent> events = spaBehavior.resolveChoice(playerId, choice, discardCardIds);
        removeCompletedBehaviors();
        return events;
    }

    public List<DomainEvent> playerUseViperSpearKill(String playerId, String targetPlayerId, List<String> discardCardIds) {
        checkGameIsNotOver();
        Player attacker = getPlayer(playerId);

        // 驗證：玩家是當前 activePlayer（active = 自己回合; passive = 被詢問者）
        checkIsCurrentRoundValid(playerId);

        // 驗證：裝備丈八蛇矛
        if (!(attacker.getEquipmentWeaponCard() instanceof EighteenSpanViperSpearCard)) {
            throw new IllegalStateException("Player is not equipped with EighteenSpanViperSpear");
        }

        validateViperSpearDiscardCardIds(attacker, discardCardIds);

        // 分流：top behavior 決定是 active 還是 passive
        if (topBehavior.isEmpty()) {
            checkIsActionPhase("丈八蛇矛主動出殺");
            return playerUseViperSpearKillActive(attacker, targetPlayerId, discardCardIds);
        }
        Behavior top = topBehavior.peek();
        if (top instanceof BarbarianInvasionBehavior
                || top instanceof DuelBehavior
                || top instanceof BorrowedSwordBehavior) {
            return settleIdleTurn(playerUseViperSpearKillPassive(attacker, targetPlayerId, discardCardIds, top));
        }
        throw new IllegalStateException(
                "Cannot use ViperSpear kill while behavior=" + top.getClass().getSimpleName() + " is pending");
    }

    private void validateViperSpearDiscardCardIds(Player attacker, List<String> discardCardIds) {
        if (discardCardIds == null || discardCardIds.size() != 2) {
            throw new IllegalArgumentException("ViperSpear kill requires exactly 2 discard cardIds");
        }
        for (String discardCardId : discardCardIds) {
            if (attacker.getHand().getCards().stream().noneMatch(c -> c.getId().equals(discardCardId))) {
                throw new IllegalArgumentException("Attacker does not have card in hand: " + discardCardId);
            }
        }
        if (discardCardIds.get(0).equals(discardCardIds.get(1))) {
            throw new IllegalArgumentException("Cannot discard the same card twice");
        }
    }

    private List<DomainEvent> playerUseViperSpearKillActive(Player attacker, String targetPlayerId, List<String> discardCardIds) {
        Player target = requireAliveTarget(targetPlayerId);

        // 驗證：殺的目標為「其他角色」
        if (attacker.getId().equals(target.getId())) {
            throw new IllegalArgumentException("Cannot target self");
        }

        // 驗證：目標在攻擊範圍
        if (!isInAttackRange(attacker, target)) {
            throw new IllegalStateException(String.format("%s is not in attack range", targetPlayerId));
        }

        // 驗證：目標免疫（空城等）——必須在棄牌前，避免被拒時已棄掉兩張手牌
        if (SkillEngine.isImmuneToCard(target, new VirtualKill())) {
            throw new IllegalStateException(
                    String.format("%s cannot be targeted by Kill (target immunity skill)", targetPlayerId));
        }

        // 驗證：殺次數限制（無諸葛連弩時一回合一次）
        // 丈八蛇矛的殺視為一般殺，計入回合限制
        if (currentRound.isShowKill() && !(attacker.getEquipmentWeaponCard() instanceof RepeatingCrossbowCard)
                && !SkillEngine.isKillCountUnlimited(attacker)) {
            throw new IllegalStateException("Player already played Kill Card");
        }

        // 棄兩張手牌到墓地
        for (String discardCardId : discardCardIds) {
            HandCard discardedCard = attacker.playCard(discardCardId);
            graveyard.add(discardedCard);
        }

        // 標記本回合已出殺
        currentRound.setShowKill(true);
        currentRound.setKillPlayedThisTurn(true);

        // 建立虛擬殺，push ViperSpearKillBehavior 到 stack
        VirtualKill virtualKill = new VirtualKill();
        List<String> reactionPlayers = new ArrayList<>();
        reactionPlayers.add(targetPlayerId);
        ViperSpearKillBehavior behavior = new ViperSpearKillBehavior(
                this, attacker, reactionPlayers, target, virtualKill, discardCardIds);
        updateTopBehavior(behavior);

        List<DomainEvent> events = new ArrayList<>(behavior.playerAction());
        removeCompletedBehaviors();
        // 連營：丈八蛇矛棄掉最後兩張手牌 → 摸牌（同一般出殺，排在殺的事件之後）
        appendDrawIfLostLastHandCard(attacker, events);
        return events;
    }

    private List<DomainEvent> playerUseViperSpearKillPassive(Player attacker, String targetPlayerId, List<String> discardCardIds, Behavior top) {
        // 場景特定 pre-validation（必須在 discard 前，避免 invalid input 留下手牌已棄的部分狀態）
        top.validateBeforeVirtualKillResponse(attacker.getId(), targetPlayerId);

        // 棄兩張手牌到墓地（被動使用不計入殺次數限制 — 這不是出牌階段的殺）
        for (String discardCardId : discardCardIds) {
            HandCard discardedCard = attacker.playCard(discardCardId);
            graveyard.add(discardedCard);
        }

        // 交給對應 behavior 處理：advance reaction state / push ViperSpearKillBehavior（BorrowedSword）
        VirtualKill virtualKill = new VirtualKill();
        List<DomainEvent> events = new ArrayList<>(
                top.acceptVirtualKillResponse(attacker.getId(), targetPlayerId, virtualKill, discardCardIds,
                        com.gaas.threeKingdoms.behavior.VirtualKillResponseSource.VIPER_SPEAR));
        removeCompletedBehaviors();
        // 連營：被動丈八蛇矛棄掉最後兩張手牌 → 摸牌
        appendDrawIfLostLastHandCard(attacker, events);
        return events;
    }

    public List<DomainEvent> playerUseHeavenlyDoubleHalberdKill(String playerId,
                                                                 String cardId,
                                                                 List<String> targetPlayerIds) {
        checkGameIsNotOver();
        Player attacker = getPlayer(playerId);

        // 1. activePlayer 驗證
        checkIsCurrentRoundValid(playerId);

        // 2. 不得有 pending behavior
        if (!topBehavior.isEmpty()) {
            throw new IllegalStateException("Cannot use halberd kill while another behavior is pending");
        }
        checkIsActionPhase("方天畫戟出殺");

        // 3. 裝備方天畫戟
        if (!(attacker.getEquipmentWeaponCard() instanceof HeavenlyDoubleHalberdCard)) {
            throw new IllegalStateException("Player is not equipped with HeavenlyDoubleHalberd");
        }

        // 4. 卡牌在手牌且為 Kill
        HandCard handCard = attacker.getHand().getCard(cardId)
                .orElseThrow(() -> new IllegalArgumentException("Card not in hand: " + cardId));
        if (!(handCard instanceof Kill)) {
            throw new IllegalArgumentException("Card is not a Kill: " + cardId);
        }

        // 5. 此殺必須是最後一張手牌
        if (attacker.getHandSize() != 1) {
            throw new IllegalStateException("Halberd effect only usable when the Kill is the last hand card");
        }

        // 6. 目標列表驗證：null / size 1~3 / 不重複 / 不含自己
        if (targetPlayerIds == null) {
            throw new IllegalArgumentException("targetPlayerIds is required");
        }
        if (targetPlayerIds.isEmpty() || targetPlayerIds.size() > 3) {
            throw new IllegalArgumentException("targetPlayerIds size must be 1~3, got " + targetPlayerIds.size());
        }
        if (new HashSet<>(targetPlayerIds).size() != targetPlayerIds.size()) {
            throw new IllegalArgumentException("Duplicate targets");
        }
        if (targetPlayerIds.contains(playerId)) {
            throw new IllegalArgumentException("Cannot target self");
        }

        // 7. 攻擊範圍 + 目標免疫（空城等）驗證（兩條路徑都套用，避免 short-circuit 隱式依賴下游 handler）
        for (String targetId : targetPlayerIds) {
            Player hdhTarget = requireAliveTarget(targetId);
            if (!isInAttackRange(attacker, hdhTarget)) {
                throw new IllegalStateException(String.format("%s is not in attack range", targetId));
            }
            if (SkillEngine.isImmuneToCard(hdhTarget, handCard)) {
                throw new IllegalStateException(
                        String.format("%s cannot be targeted by Kill (target immunity skill)", targetId));
            }
        }

        // 8. 短路：只有 1 個目標 → 行為等同普通殺，走正常 playCard 路徑
        if (targetPlayerIds.size() == 1) {
            return playerPlayCard(playerId, cardId, targetPlayerIds.get(0), PlayType.ACTIVE.getPlayType());
        }

        // 9. 多目標 — 結算依座位（行動）順序而非 request 傳入順序（issue #202）
        List<String> seatingOrderedTargets = sortBySeatingOrderFrom(attacker, targetPlayerIds);
        Player primaryTarget = getPlayer(seatingOrderedTargets.get(0));

        // 10. 回合出殺次數限制（考慮諸葛連弩——實際上不會同時裝兩把武器，但保留邏輯對稱性）
        if (currentRound.isShowKill() && !(attacker.getEquipmentWeaponCard() instanceof RepeatingCrossbowCard)
                && !SkillEngine.isKillCountUnlimited(attacker)) {
            throw new IllegalStateException("Player already played Kill Card");
        }

        // 11. 棄殺到墓地，標記本回合已出殺
        HandCard killCard = attacker.playCard(cardId);
        graveyard.add(killCard);
        currentRound.setShowKill(true);
        currentRound.setKillPlayedThisTurn(true);

        // 12. push HeavenlyDoubleHalberdKillBehavior
        HeavenlyDoubleHalberdKillBehavior behavior = new HeavenlyDoubleHalberdKillBehavior(
                this, attacker, seatingOrderedTargets, primaryTarget, cardId, killCard);
        updateTopBehavior(behavior);

        List<DomainEvent> events = new ArrayList<>(behavior.playerAction());
        removeCompletedBehaviors();
        // 連營：方天畫戟的殺必為最後一張手牌 → 摸牌（單目標走 playerPlayCard，已在那裡處理）
        appendDrawIfLostLastHandCard(attacker, events);
        return events;
    }

    /**
     * 把 targetIds 重排為座位（行動）順序：以 anchor 的下家為起點沿座位鏈走，
     * 依序收集出現在 targetIds 中的玩家。
     */
    private List<String> sortBySeatingOrderFrom(Player anchor, List<String> targetIds) {
        List<String> ordered = new ArrayList<>();
        Set<String> remaining = new HashSet<>(targetIds);
        Player cursor = anchor;
        int total = seatingChart.getPlayers().size();
        for (int i = 0; i < total && !remaining.isEmpty(); i++) {
            cursor = getNextPlayer(cursor);
            if (remaining.remove(cursor.getId())) {
                ordered.add(cursor.getId());
            }
        }
        return ordered;
    }

    /**
     * 借刀殺人的合法殺目標 C：存活、不是 B 本人、在 B 的攻擊範圍內、不能免疫殺（如空城）。
     * 使用者 A 本人也可以是 C（標準版 FAQ：借刀殺人的使用者可以指定自己為殺的目標）。
     */
    public List<Player> getBorrowedSwordAttackTargets(Player borrowedPlayer) {
        return seatingChart.getPlayers().stream()
                .filter(p -> !p.getId().equals(borrowedPlayer.getId()))
                .filter(p -> isInAttackRange(borrowedPlayer, p))
                .filter(p -> !SkillEngine.isImmuneToCard(p, new VirtualKill()))
                .collect(Collectors.toList());
    }

    /**
     * 出借刀殺人（尚未消耗手牌）前檢查 B：必須是存活的其他角色、裝備區有武器、
     * 且攻擊範圍內至少有一名合法的殺目標；否則借刀殺人沒有合法目標，不能使用。
     */
    public void validateBorrowedSwordTarget(Player user, String borrowedPlayerId) {
        if (borrowedPlayerId == null || borrowedPlayerId.isEmpty()) {
            throw new IllegalArgumentException("借刀殺人必須指定一名裝備區裡有武器的其他角色");
        }
        Player borrowedPlayer = getPlayer(borrowedPlayerId);
        if (borrowedPlayer.getId().equals(user.getId())) {
            throw new IllegalArgumentException("借刀殺人只能對其他角色使用");
        }
        requireAliveTarget(borrowedPlayer);
        if (borrowedPlayer.getEquipmentWeaponCard() == null) {
            throw new IllegalArgumentException(String.format("%s 裝備區裡沒有武器，不能成為借刀殺人的目標", borrowedPlayer.getGeneralName()));
        }
        // 殺的目標在借刀殺人打出之後才指定：它是最後一張手牌時，使用者諸葛亮已經空城，不能算進去
        boolean userWillBeKongCheng = user.getHandSize() == 1
                && KongChengSkill.GENERAL_ID.equals(user.getGeneralCard().getGeneralId());
        if (getBorrowedSwordAttackTargets(borrowedPlayer).stream()
                .allMatch(target -> userWillBeKongCheng && target.equals(user))) {
            throw new IllegalArgumentException(String.format("%s 攻擊範圍內沒有可以被殺的角色，不能成為借刀殺人的目標", borrowedPlayer.getGeneralName()));
        }
    }

    public List<DomainEvent> useBorrowedSwordEffect(String currentPlayerId, String borrowedPlayerId, String attackTargetPlayerId) {
        checkGameIsNotOver();
        Behavior behavior = topBehavior.peek();
        Player borrowedPlayer = getPlayer(borrowedPlayerId);
        if (behavior instanceof BorrowedSwordBehavior &&
            currentRound.getActivePlayer().getId().equals(currentPlayerId) &&
            isPlayerHasWeapon(borrowedPlayerId)
        ) {
            // C 必須是 B 攻擊範圍內、存活、不是 B 本人、不免疫殺（空城等）的角色；A 本人可以是 C
            boolean legalAttackTarget = getBorrowedSwordAttackTargets(borrowedPlayer).stream()
                    .anyMatch(p -> p.getId().equals(attackTargetPlayerId));
            if (!legalAttackTarget) {
                boolean immune = seatingChart.getPlayers().stream()
                        .anyMatch(p -> p.getId().equals(attackTargetPlayerId)
                                && SkillEngine.isImmuneToCard(p, new VirtualKill()));
                if (immune) {
                    throw new IllegalStateException(
                            String.format("%s cannot be targeted by Kill (target immunity skill)", attackTargetPlayerId));
                }
                throw new IllegalStateException(String.format("%s 不在攻擊範圍", attackTargetPlayerId));
            }

            // Store params for doBehaviorAction (Ward resolution)
            behavior.putParam(UserCommand.BORROWED_SWORD_PLAYER_ID.name(), currentPlayerId);
            behavior.putParam(UserCommand.BORROWED_SWORD_BORROWED_PLAYER_ID.name(), borrowedPlayerId);
            behavior.putParam(UserCommand.BORROWED_SWORD_ATTACK_TARGET_PLAYER_ID.name(), attackTargetPlayerId);

            // 先廣播 A 令 B 對 C 出殺，讓決定是否出無懈可擊的玩家知道殺的目標
            DomainEvent targetEvent = new BorrowedSwordTargetEvent(behavior.getCardId(), getPlayer(currentPlayerId), borrowedPlayer, getPlayer(attackTargetPlayerId));

            // Check if any player (excluding the card player) has Ward
            if (doesAnyPlayerHaveWard(currentPlayerId)) {
                currentRound.setStage(Stage.Wait_Accept_Ward_Effect);
                behavior.setIsOneRound(false);

                Behavior wardBehavior = new WardBehavior(
                        this,
                        null,
                        whichPlayersHaveWard(currentPlayerId).stream().map(Player::getId).collect(Collectors.toList()),
                        null,
                        behavior.getCardId(),
                        PlayType.INACTIVE.getPlayType(),
                        behavior.getCard(),
                        true
                );
                wardBehavior.putParam(WardBehavior.WARD_TRIGGER_PLAYER_ID, currentPlayerId);
                wardBehavior.putParam(WardBehavior.WARD_TARGET_PLAYER_IDS, List.of(borrowedPlayerId));
                updateTopBehavior(wardBehavior);

                List<DomainEvent> events = new ArrayList<>();
                events.add(targetEvent);
                events.addAll(wardBehavior.playerAction());
                events.add(getGameStatusEvent("發動借刀殺人"));
                return events;
            }

            //判斷B能不能出殺（殺／丈八蛇矛／激將／龍膽、武聖等轉化技）；都不能 → 玩家A取得玩家B當前的武器
            if (!SkillEngine.canProduceKill(this, borrowedPlayer)) {
                List<DomainEvent> acceptedEvent = new ArrayList<>();
                acceptedEvent.add(targetEvent);
                acceptedEvent.addAll(behavior.responseToPlayerAction(borrowedPlayerId, currentPlayerId, "",  PlayType.SKIP.getPlayType()));
                removeCompletedBehaviors();
                return acceptedEvent;
            }

            currentRound.setActivePlayer(borrowedPlayer);
            return List.of(targetEvent, new BorrowedSwordEvent(behavior.getCardId(), borrowedPlayer, getPlayer(attackTargetPlayerId)), getGameStatusEvent(String.format("要求 %s 出殺", borrowedPlayer.getGeneralName())));
        }
        throw new IllegalStateException("UseBorrowedSwordEffect error.");
    }

    public List<DomainEvent> useDismantleEffect(String currentPlayerId, String targetPlayerId, String cardId, Integer targetCardIndex) {
        return useTargetAreaCardScrollEffect(DismantleBehavior.class, "UseDismantleEffect",
                currentPlayerId, targetPlayerId, cardId, targetCardIndex);
    }

    public List<DomainEvent> playWardCard(String playerId, String cardId, String playType) {
        checkGameIsNotOver();
        if (!currentRound.getStage().equals(Stage.Wait_Accept_Ward_Effect)) {
            throw new IllegalStateException(String.format("CurrentRound stage not Wait_Accept_Ward_Effect but [%s]", currentRound.getStage()));
        }
        Player player = getPlayer(playerId);
        if (PlayType.ACTIVE.getPlayType().equals(playType) && !player.hasCardOfTypeWithIdInHand(cardId, Ward.class)) {
            throw new IllegalArgumentException(String.format("Current player play card[%s] is not Ward", cardId));
        }

        Behavior behavior = topBehavior.peek();
        List<DomainEvent> domainEvents = new ArrayList<>();
        if (behavior instanceof WardBehavior
                && behavior.getReactionPlayers().contains(playerId)
                && (isWardCard(cardId) || PlayType.SKIP.getPlayType().equals(playType))
        ) {
            domainEvents.addAll(behavior.responseToPlayerAction(playerId, "", cardId, playType));
        }

        domainEvents.add(getGameStatusEvent("出無懈可擊"));
        return settleIdleTurn(domainEvents);

    }

    public List<DomainEvent> playerChooseCardFromBountifulHarvest(String currentPlayerId, String cardId) {
        checkGameIsNotOver();
        if (topBehavior.isEmpty()) {
            throw new IllegalStateException("目前沒有人在選五穀豐登的牌");
        }
        Behavior behavior = topBehavior.peek();
        if (behavior instanceof BountifulHarvestBehavior) {
            // 牌一律給輪到的人；別人代選會幫他拿牌，最後一位代選還會讓後面的人都沒得選
            if (!behavior.getCurrentReactionPlayer().getId().equals(currentPlayerId)) {
                throw new IllegalStateException(String.format("還沒輪到玩家 %s 選牌", currentPlayerId));
            }
            Optional.ofNullable(behavior.getParam(BountifulHarvestBehavior.BOUNTIFUL_HARVEST_CARDS))
                    .filter(List.class::isInstance)
                    .map(List.class::cast)
                    .filter(cardIds -> cardIds.get(0) instanceof String)
                    .map(list -> (List<String>) list)
                    .filter(stringCardIds -> stringCardIds.contains(cardId))
                    .orElseThrow(() -> new IllegalStateException("CardId is not in BOUNTIFUL_HARVEST_CARDS"));
            List<DomainEvent> acceptedEvent = behavior.responseToPlayerAction(currentPlayerId, "", cardId, PlayType.ACTIVE.getPlayType());
            removeCompletedBehaviors();
            return acceptedEvent;
        }
        throw new IllegalStateException("playerChooseCardFromBountifulHarvest error.");
    }

    private boolean isPlayerHasWeapon(String playerId) {
        return getPlayer(playerId).getEquipmentWeaponCard() != null;
    }

    public Player getLastAttacker() {
        // 找出造成傷害者前 萬箭、殺、南蠻入侵、決鬥、借刀殺人 => 找出最近造成傷害的 behavior 的 player
        // 取得最後一個造成傷害的玩家，從 topBehavior 中找到最後一個造成傷害的玩家
        for (int i = topBehavior.size() - 1; i >= 0; i--) {
            Behavior behavior = topBehavior.get(i);
            if (behavior instanceof NormalActiveKillBehavior ||
                behavior instanceof ArrowBarrageBehavior ||
                behavior instanceof BarbarianInvasionBehavior) {
                return behavior.getBehaviorPlayer();
            } else if (behavior instanceof DuelBehavior) {
                String duelBehaviorCurrentReactionPlayerId  = behavior.getCurrentReactionPlayer().getId();
                String killedPlayerId = behavior.getReactionPlayers().stream().filter(id -> !id.equals(duelBehaviorCurrentReactionPlayerId)).findFirst().get();
                return getPlayer(killedPlayerId);
            } else if (behavior instanceof BorrowedSwordBehavior) {
                return getPlayer(behavior.getReactionPlayers().get(0));
            }
        }
        return null;
    }

    public boolean doesAnyPlayerHaveWard() {
        return doesAnyPlayerHaveWard(null);
    }

    public boolean doesAnyPlayerHaveWard(String expectPlayerId) {
        Stream<Player> stream = players.stream();
        if (expectPlayerId != null) {
            stream = stream.filter(player -> !player.getId().equals(expectPlayerId));
        }
        return stream
                .anyMatch(player -> player.getHand().getCards().stream().anyMatch(card -> card instanceof Ward));
    }

    public List<Player> whichPlayersHaveWard() {
        return whichPlayersHaveWard(null);
    }

    public List<Player> whichPlayersHaveWard(String playerId) {
        Stream<Player> stream = players.stream();
        if (playerId != null) {
            stream = stream.filter(player -> !player.getId().equals(playerId));
        }
        return stream.filter(player -> player.getHand().getCards().stream().anyMatch(card -> card instanceof Ward))
                .toList();
    }

    public List<DomainEvent> useSnatchEffect(String currentPlayerId, String targetPlayerId, String cardId, Integer targetCardIndex) {
        return useTargetAreaCardScrollEffect(SnatchBehavior.class, "useSnatchEffect",
                currentPlayerId, targetPlayerId, cardId, targetCardIndex);
    }

    /**
     * 順手牽羊／過河拆橋選牌（標準版：先問無懈，生效後才選）。
     * 錦囊已生效、behavior 在頂端 → 以目標當下的區域結算。
     * 無懈詢問中（頂端是 WardBehavior）→ 舊版前端相容：暫存選擇，生效時再對當下狀態結算。
     */
    private List<DomainEvent> useTargetAreaCardScrollEffect(Class<? extends TargetAreaCardScrollBehavior> type, String apiName,
                                                           String currentPlayerId, String targetPlayerId,
                                                           String cardId, Integer targetCardIndex) {
        checkGameIsNotOver();
        if (topBehavior.isEmpty()) {
            throw new IllegalStateException(apiName + " error.");
        }
        Behavior behavior = topBehavior.peek();
        if (type.isInstance(behavior)) {
            if (!currentRound.getActivePlayer().getId().equals(currentPlayerId)) {
                throw new IllegalStateException(apiName + " error: active player is not " + currentPlayerId);
            }
            List<DomainEvent> events = type.cast(behavior).chooseTargetCard(currentPlayerId, targetPlayerId, cardId, targetCardIndex);
            removeCompletedBehaviors();
            return events;
        }
        if (behavior instanceof WardBehavior) {
            Behavior wardedBehavior = null;
            for (int i = topBehavior.size() - 1; i >= 0; i--) {
                if (!(topBehavior.get(i) instanceof WardBehavior)) {
                    wardedBehavior = topBehavior.get(i);
                    break;
                }
            }
            if (type.isInstance(wardedBehavior)) {
                return type.cast(wardedBehavior).preselectTargetCard(currentPlayerId, targetPlayerId, cardId, targetCardIndex);
            }
        }
        throw new IllegalStateException(apiName + " error.");
    }
}

