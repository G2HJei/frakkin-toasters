package xyz.zlatanov.frakkintoasters.bot;

import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.InterruptFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.MissionFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.ShipFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.AttackCylonShipEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.CharacterActionEvent;
import xyz.zlatanov.frakkintoasters.event.action.MovementAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.SkillCardEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisTargetEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseSuperCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.CloseInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ResolveDestinationCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.CaptainsCabinEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.AirlockEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.SleeperAgentPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.ChooseCharacterForBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ResolveSkillCheckAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ResolveSkillCheckResultEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.TiebreakCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.FactProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.Hidden;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.ScopeLog;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.Shown;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.TimeAddedLog;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.UndoLog;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.WaitRevealedLog;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * What a seat's log told it, folded in order. It is never stored: a restart, an eviction or an undo folds the log
 * again from its start, so it holds only what the seat's {@code LiveUpdateProjection} shows.
 */
@Accessors(fluent = true)
public final class BotMemory {

    // how far up the parents a cause is looked for
    private static final int CAUSE_DEPTH = 20;
    // what "Strategic Planning" adds to a roll
    private static final int STRATEGIC_PLANNING = 2;

    // What follows from these is no longer the doing of whoever played what led there: a check or a crisis resolves,
    // the fleet arrives, a Mutiny Card is drawn, or a card of an interrupt window takes effect.
    private static final Set<Class<? extends Event>> OUT_OF_HIS_HANDS = Set.of(ResolveSkillCheckResultEvent.class,
            ResolveSkillCheckAbilityEvent.class, ResolveCrisisCardEvent.class, ChooseCrisisSectionEvent.class,
            ResolveDestinationCardEvent.class, DrawMutinyCardEvent.class, CloseInterruptWindowEvent.class);

    @Getter
    private final int seat;
    /**
     * The journal entries folded so far: the next log starts there.
     */
    @Getter
    private int sequence;
    @Getter
    private int turn;

    private final Map<Character, Integer>       playerOf      = new EnumMap<>(Character.class);
    private final Map<Integer, ScopeSummary>    scopes        = new HashMap<>();
    private final List<CheckMemory>             checks        = new ArrayList<>();
    private       CheckMemory                   check;
    private final List<Confinement>             confinements  = new ArrayList<>();
    private final List<Accusation>              accusations   = new ArrayList<>();
    // where each character went last, its setup location aside
    private final Map<Character, Location>      movedTo       = new EnumMap<>(Character.class);
    // whether the player about to pick somebody for the "Brig" could have sent nobody
    private       boolean                       maySendNobody;
    private final Map<Integer, List<LoyaltyCard>> seenLoyalty   = new TreeMap<>();
    private final Map<Integer, List<LoyaltyCard>> revealedLoyalty = new TreeMap<>();
    private final Map<Integer, List<LoyaltyCard>> finalFiveShown = new TreeMap<>();
    private final Map<Integer, List<MotiveCard>>  revealedMotives = new TreeMap<>();
    private final TreeSet<Integer>              revealedCylons = new TreeSet<>();
    private final List<Look>                    looks          = new ArrayList<>();
    private final List<Look>                    looksAtMe      = new ArrayList<>();
    private final List<SectionChoice>           sectionChoices = new ArrayList<>();
    private final List<Draw>                    draws          = new ArrayList<>();
    private final List<Deed>                    deeds          = new ArrayList<>();
    // the Mission Card the seat looked at last
    private       MissionCard                   missionSeen;
    /**
     * The Mission Card the seat knows on top of its deck, {@code null} for none.
     */
    @Getter
    private       MissionCard                   missionOnTop;
    /**
     * Who looked at the top Mission Card last and left it there, {@code null} for nobody.
     */
    @Getter
    private       Integer                       missionKeptBy;
    /**
     * How many Mission Cards went under their deck since it was last shuffled.
     */
    @Getter
    private       int                           missionsUnder;
    // what the die roll under way decides
    private       RollFor                       roll;
    private final List<RollCard>                rollCards      = new ArrayList<>();
    // the scope of the latest repair
    private       int                           repairScope    = -1;
    // the space area of each ship around Galactica
    private final Map<Integer, Location>        shipAt         = new HashMap<>();
    // the ships the seat moved from one space area to another in this turn
    private final List<SpaceMove>               spaceMoves     = new ArrayList<>();
    // the Skill Card deck the scope drew from, until a player gains the cards
    private       DeckId                        drawnFrom;
    /**
     * The turn the Sleeper Agent phase began, {@code null} before it.
     */
    @Getter
    private       Integer                       sleeperAgentTurn;
    /**
     * The answer the bot means to give at its next decision, picked with the option that asks it.
     */
    @Getter
    private       Event                         intent;
    /**
     * The seat's last move, {@code null} before it: where it went to act.
     */
    @Getter
    private       Moved                         moved;

    public BotMemory(int seat) {
        this.seat = seat;
    }

    private record ScopeSummary(int parentId, int actor, Class<? extends Event> event) {
    }

    /**
     * A look at a player's Loyalty Card: one the seat took, or another player's at the seat's own, whose owner knows
     * which card was looked at (FAQ).
     */
    public record Look(int looker, int player, LoyaltyCard card, int turn) {
    }

    /**
     * A section of a Crisis or Super Crisis Card that its chooser picked.
     *
     * @param crisis      {@code null} for a Super Crisis Card
     * @param superCrisis {@code null} for a Crisis Card
     */
    public record SectionChoice(int chooser, CrisisCard crisis, SuperCrisisCard superCrisis, Section section, int turn) {
    }

    /**
     * The Skill Cards a player drew from the deck of a color.
     */
    public record Draw(int player, SkillCardColor color, int count, int turn) {
    }

    /**
     * What a player did for the fleet where everyone sees it.
     */
    public enum DeedType {
        EXECUTIVE_ORDER,
        PREVENTIVE_POLICY,
        MAJOR_VICTORY,
        CHANGE_OF_PLANS,
        CYLON_SHIP, // destroyed one, or a centurion
        RESOURCE,   // played a card or an ability that raised one
        REPAIR,     // repaired a location or fighters
        CABIN       // had everyone draw a card at "Captain's Cabin", no Treachery
    }

    public record Deed(int player, DeedType type, int turn) {
    }

    /**
     * "Strategic Planning" or "Calculations" played on a die roll.
     *
     * @param modifier what it added to the roll
     * @param roll     what the roll decided
     */
    public record RollCard(int player, int modifier, RollFor roll, int turn) {
    }

    /**
     * A move of the seat's character.
     *
     * @param paid whether it discarded a card for it, as a move between ships costs
     */
    public record Moved(int turn, Location to, boolean paid) {
    }

    /**
     * A ship the seat moved from one space area to another: its fighter, or an unmanned viper it activated.
     */
    public record SpaceMove(int turn, int shipId, Location from, Location to) {
    }

    /**
     * Why a character went to the "Brig" or "Sickbay".
     *
     * @param causes the events from the one that moved him up to the input that began it, the nearest first
     * @param actors the actor of each of them
     */
    public record Confinement(int player, Location location, int turn, List<Class<? extends Event>> causes,
                              List<Integer> actors) {

        // The player whose Quorum Card or ability sent him there, null where anything else did: the "Admiral's Quarters"
        // accuses before its check, and a Crisis Card's pick is an event of its own.
        private Integer sender() {
            for (int i = 0; i < causes.size(); i++) {
                val cause = causes.get(i);
                if (QuorumCardEvent.class.isAssignableFrom(cause) || CharacterActionEvent.class.isAssignableFrom(cause)) {
                    return actors.get(i);
                }
                if (OUT_OF_HIS_HANDS.contains(cause)) {
                    return null;
                }
            }
            return null;
        }
    }

    /**
     * A player who chose another one for the "Brig", "Sickbay" or his execution: he called the check of the "Admiral's
     * Quarters" or the "Airlock", whatever its result, played a Quorum Card or an ability on him, or picked him for a
     * Crisis Card.
     *
     * @param others whom he could have picked instead where he had to pick somebody, {@code null} where nothing made
     *               him accuse anyone
     */
    public record Accusation(int accuser, int target, int turn, List<Integer> others) {
    }

    /**
     * A skill check as the seat saw it: who put how many cards in, what showed, the result.
     */
    @Getter
    @Accessors(fluent = true)
    public static final class CheckMemory {
        private final SkillCheckType            type;
        private final int                       turn;
        private       Integer                   target;
        private final Map<Integer, Integer>     cardsIn       = new TreeMap<>();
        private final List<SkillCard>           ownCards      = new ArrayList<>();
        private       int                       destinyCards;
        // the Destiny cards everyone saw going in ("Trust Instincts")
        private final List<SkillCard>           openDestiny   = new ArrayList<>();
        // the abilities that change what a card counts for
        private       boolean                   engineeringDoubled;
        private       boolean                   zerosCount;
        private final Map<Integer, Integer>     playedBefore  = new TreeMap<>();
        private final Map<Integer, List<SkillCard>> revealedBefore = new TreeMap<>();
        // the cards played before it that lost the tiebreak and went back to their hands
        private final List<SkillCard>           returnedBefore = new ArrayList<>();
        private       boolean                   politicsCountPositive;
        private final List<SkillCard>           matching      = new ArrayList<>();
        private final List<SkillCard>           nonMatching   = new ArrayList<>();
        private final Map<Integer, List<SkillCard>> shown     = new TreeMap<>();
        // the cards of a player the seat looked at ("Probation"), by that player
        private final Map<Integer, List<SkillCard>> lookedAt  = new TreeMap<>();
        private       Integer                   strength;
        private       SkillCheckResult          result;
        private       boolean                   ended;

        private CheckMemory(SkillCheckType type, int turn) {
            this.type = type;
            this.turn = turn;
        }

        public int cardsIn(int player) {
            return cardsIn.getOrDefault(player, 0);
        }

        public int totalCards() {
            return cardsIn.values().stream().mapToInt(Integer::intValue).sum() + destinyCards;
        }

        public boolean divided() {
            return !matching.isEmpty() || !nonMatching.isEmpty();
        }

        /**
         * The colors whose cards count for the check: its own, Engineering after "Scientific Research", Treachery after
         * "At Any Cost", Politics for the Chief of Staff (SkillCheckView.countsPositive).
         */
        public List<SkillCardColor> counted() {
            val colors = new ArrayList<>(type.skillCheckColors());
            val standing = new ArrayList<SkillCard>();
            revealedBefore.values().forEach(standing::addAll);
            returnedBefore.forEach(standing::remove);
            if (standing.stream().anyMatch(card -> card.type() == SkillCardType.SCIENTIFIC_RESEARCH)) {
                countAlso(colors, SkillCardColor.ENGINEERING);
            }
            if (standing.stream().anyMatch(card -> card.type() == SkillCardType.AT_ANY_COST)) {
                countAlso(colors, SkillCardColor.TREACHERY);
            }
            if (politicsCountPositive) {
                countAlso(colors, SkillCardColor.POLITICS);
            }
            return colors;
        }

        /**
         * Whether a card put in went against the check as the engine totals it: on the non-matching pile, its color
         * not counting (TotalSkillCheckStrengthEventProcessor).
         */
        public boolean against(SkillCard card) {
            return nonMatching.contains(card) && !counted().contains(card.type().color());
        }

        /**
         * Whether a card put in helped the check as the engine totals it: on the matching pile, or on the other with
         * its color counting.
         */
        public boolean helping(SkillCard card) {
            return matching.contains(card) || nonMatching.contains(card) && counted().contains(card.type().color());
        }

        /**
         * What a card counts for in the check: twice its value for an Engineering Card under "Establish Network", 1 for
         * a 0 under "All Hands on Deck". "Blind Devotion" comes after the cards, so it says nothing of who put them in.
         */
        public int strength(SkillCard card) {
            if (card.value() == 0) {
                return zerosCount ? 1 : 0;
            }
            return engineeringDoubled && card.type().color() == SkillCardColor.ENGINEERING ? 2 * card.value() : card.value();
        }

        private static void countAlso(List<SkillCardColor> colors, SkillCardColor color) {
            if (!colors.contains(color)) {
                colors.add(color);
            }
        }
    }

    public List<CheckMemory> checks() {
        return Collections.unmodifiableList(checks);
    }

    /**
     * The skill check under way, {@code null} between checks.
     */
    public CheckMemory check() {
        return check;
    }

    public List<Confinement> confinements() {
        return Collections.unmodifiableList(confinements);
    }

    public List<Accusation> accusations() {
        return Collections.unmodifiableList(accusations);
    }

    /**
     * The Loyalty Cards the seat looked at, by the player who holds them.
     */
    public Map<Integer, List<LoyaltyCard>> seenLoyaltyCards() {
        return Collections.unmodifiableMap(seenLoyalty);
    }

    public Map<Integer, List<LoyaltyCard>> revealedLoyaltyCards() {
        return Collections.unmodifiableMap(revealedLoyalty);
    }

    public Map<Integer, List<LoyaltyCard>> finalFiveShown() {
        return Collections.unmodifiableMap(finalFiveShown);
    }

    public Map<Integer, List<MotiveCard>> revealedMotiveCards() {
        return Collections.unmodifiableMap(revealedMotives);
    }

    public java.util.SortedSet<Integer> revealedCylons() {
        return Collections.unmodifiableSortedSet(revealedCylons);
    }

    public boolean sleeperAgentPhase() {
        return sleeperAgentTurn != null;
    }

    /**
     * @return the turn of the Sleeper Agent phase, {@code null} before it
     */
    public Integer sleeperAgentTurn() {
        return sleeperAgentTurn;
    }

    /**
     * The seat's own looks at other players' Loyalty Cards, with the turn of each.
     */
    public List<Look> looks() {
        return Collections.unmodifiableList(looks);
    }

    /**
     * The other players' looks at the seat's Loyalty Cards: what they know of it.
     */
    public List<Look> looksAtMe() {
        return Collections.unmodifiableList(looksAtMe);
    }

    public List<SectionChoice> sectionChoices() {
        return Collections.unmodifiableList(sectionChoices);
    }

    public List<Draw> draws() {
        return Collections.unmodifiableList(draws);
    }

    public List<Deed> deeds() {
        return Collections.unmodifiableList(deeds);
    }

    public List<RollCard> rollCards() {
        return Collections.unmodifiableList(rollCards);
    }

    public void intent(Event intent) {
        this.intent = intent;
    }

    /**
     * Folds the seat's log from {@link #sequence()} on.
     *
     * @param sequence the journal's size the log reaches
     * @return {@code false} when the log holds an undo of entries already folded: the memory is then out of step with
     * the journal and has to be folded anew from its start
     */
    public boolean fold(LiveUpdateProjection log, int sequence) {
        val incremental = this.sequence > 0;
        for (val entry : log.entries()) {
            switch (entry) {
                case ScopeLog scope -> fold(scope);
                case UndoLog ignored -> {
                    if (incremental) {
                        return false;
                    }
                }
                case LiveUpdateProjection.ChoiceLog choice -> choice(choice);
                // that he may play a card doesn't say that he holds one
                case WaitRevealedLog ignored -> {
                }
                case TimeAddedLog ignored -> {
                }
            }
        }
        this.sequence = sequence;
        return true;
    }

    private void choice(LiveUpdateProjection.ChoiceLog choice) {
        switch (choice.option()) {
            case Followup.Single(ChooseCrisisSectionEvent event) ->
                    sectionChoices.add(new SectionChoice(choice.chooser(), event.card(), null, event.section(), turn));
            case Followup.Single(ChooseSuperCrisisSectionEvent event) ->
                    sectionChoices.add(new SectionChoice(choice.chooser(), null, event.card(), event.section(), turn));
            case Followup.Single(PlayerDecisionEvent<?> decision) ->
                    maySendNobody = decision.action() == ChooseCharacterForBrigEvent.class;
            case Followup.Single(SendToSickbayEvent event) -> accuse(choice.chooser(), event.targetPlayerNumber(),
                    othersOutOf(Location.SICKBAY, choice.chooser(), event.targetPlayerNumber()));
            // a choice the seat doesn't see
            case null, default -> {
            }
        }
    }

    private void fold(ScopeLog scope) {
        drawnFrom = null;
        scopes.put(scope.scopeId(), new ScopeSummary(scope.parentId(), scope.actor(), scope.event()));
        if (scope.event() == SleeperAgentPhaseEvent.class && sleeperAgentTurn == null) {
            sleeperAgentTurn = turn;
        }
        // where the cards put into the check come from: a player's hand or the Destiny deck
        From source = null;
        val drawn = draws.size();
        for (val fact : scope.facts()) {
            switch (fact) {
                case Shown shown -> {
                    source = shown(scope, shown.fact(), source);
                    revealedBefore(shown);
                }
                case Hidden hidden -> {
                    if (hidden.deck() == DeckId.MISSION) {
                        missionDeck(scope, hidden.fact());
                    }
                    source = hidden(hidden, source);
                }
            }
        }
        if (scope.event() == MoveEvent.class && scope.actor() == seat) {
            moved(scope);
        }
        accused(scope);
        // everyone draws the color named, from the deck everyone sees
        if (scope.event() == CaptainsCabinEvent.class && draws.size() > drawn
                && draws.get(drawn).color() != SkillCardColor.TREACHERY) {
            deeds.add(new Deed(scope.actor(), DeedType.CABIN, turn));
        }
    }

    // Who chose whom, by the events that name him.
    private void accused(ScopeLog scope) {
        switch (scope.details()) {
            case AdmiralsQuartersEvent event -> accuse(event.playerNumber(), event.targetPlayer(), null);
            case AirlockEvent event -> accuse(event.playerNumber(), event.targetPlayer(), null);
            case ChooseCharacterForBrigEvent event -> {
                val target = event.targetPlayerNumber();
                accuse(event.playerNumber(), target, maySendNobody ? null
                        : othersOutOf(Location.BRIG, event.playerNumber(), target));
                maySendNobody = false;
            }
            case ChooseCrisisTargetEvent event when event.card() == CrisisCard.INTERROGATION
                    && event.targetPlayerNumber() != null -> accuse(event.playerNumber(), event.targetPlayerNumber(),
                    othersOutOf(Location.SICKBAY, event.playerNumber(), event.targetPlayerNumber()));
            case null, default -> {
            }
        }
    }

    private void accuse(int accuser, int target, List<Integer> others) {
        if (accuser != target) {
            accusations.add(new Accusation(accuser, target, turn, others));
        }
    }

    // Who else could be sent there: nobody who is there already, and no revealed Cylon (rules 9.2.3 and 9.3.2).
    private List<Integer> othersOutOf(Location location, int chooser, int target) {
        return playerOf.entrySet().stream()
                .filter(entry -> entry.getValue() != chooser && entry.getValue() != target
                        && !revealedCylons.contains(entry.getValue()) && movedTo.get(entry.getKey()) != location)
                .map(Map.Entry::getValue)
                .sorted()
                .toList();
    }

    // The seat's move: where its character went (a move moves the actor's own), and whether a card of its hand paid
    // for it.
    private void moved(ScopeLog scope) {
        Location to = null;
        var paid = false;
        for (val fact : scope.facts()) {
            switch (fact) {
                case Shown(PlayerFact.CharacterMoved f, var ignored) -> to = f.to();
                case Shown(PlayerFact.CardsLost f, var ignored) when f.playerNumber() == seat
                        && f.pile() == PlayerPile.SKILL -> paid = true;
                case Hidden hidden when hidden.fact() == PlayerFact.CardsLost.class
                        && Objects.equals(hidden.playerNumber(), seat) && hidden.pile() == PlayerPile.SKILL -> paid = true;
                default -> {
                }
            }
        }
        if (to != null) {
            moved = new Moved(turn, to, paid);
        }
    }

    // Where each ship around Galactica is, and the seat's own moves of one from an area to another: a move of a fighter
    // is a ShipMoved within Galactica's space, the pilot's character moves with it unrecorded.
    private void shipMoved(ScopeLog scope, ShipFact.ShipMoved moved) {
        val from = shipAt.get(moved.shipId());
        if (moved.from() == ShipZone.GALACTICA_SPACE && moved.to() == ShipZone.GALACTICA_SPACE && scope.actor() == seat
                && from != null && from != moved.location()) {
            spaceMoves.add(new SpaceMove(turn, moved.shipId(), from, moved.location()));
        }
        if (moved.to() == ShipZone.GALACTICA_SPACE && moved.location() != null) {
            shipAt.put(moved.shipId(), moved.location());
        } else {
            shipAt.remove(moved.shipId());
        }
    }

    /**
     * Whether the seat moved the ship out of the space area in this turn: it doesn't move it straight back.
     */
    public boolean leftThisTurn(int shipId, Location area) {
        return spaceMoves.stream().anyMatch(move -> move.turn() == turn && move.shipId() == shipId
                && move.from() == area);
    }

    /**
     * @return who played the card, used the ability or the location or attacked, as the scope came of it; {@code null}
     * for what nobody chose to do
     */
    private Integer doer(ScopeLog scope) {
        var summary = scopes.get(scope.scopeId());
        for (int depth = 0; summary != null && depth < CAUSE_DEPTH; depth++) {
            val event = summary.event();
            if (event != null && OUT_OF_HIS_HANDS.contains(event)) {
                return null;
            }
            if (event == AttackCylonShipEvent.class || event != null && (ActionEvent.class.isAssignableFrom(event)
                    || SkillCardEvent.class.isAssignableFrom(event) || MovementAbilityEvent.class.isAssignableFrom(event))) {
                return summary.actor();
            }
            summary = scopes.get(summary.parentId());
        }
        return null;
    }

    private void deed(ScopeLog scope, DeedType type) {
        val doer = doer(scope);
        if (doer != null) {
            deeds.add(new Deed(doer, type, turn));
        }
    }

    // one repair, however many fighters it brings back
    private void repaired(ScopeLog scope) {
        if (repairScope != scope.scopeId()) {
            repairScope = scope.scopeId();
            deed(scope, DeedType.REPAIR);
        }
    }

    private void shipDeed(ScopeLog scope, ShipFact.ShipMoved moved) {
        if (moved.to() == ShipZone.CYLON_SUPPLY || moved.to() == ShipZone.CENTURION_SUPPLY) {
            deed(scope, DeedType.CYLON_SHIP);
        } else if (moved.to() == ShipZone.RESERVES && (moved.from() == ShipZone.DAMAGED || moved.from() == ShipZone.REMOVED)) {
            repaired(scope);
        }
    }

    private void skillCardPlayed(GameFact.SkillCardPlayed played) {
        val type = switch (played.card().type()) {
            case EXECUTIVE_ORDER -> DeedType.EXECUTIVE_ORDER;
            case PREVENTIVE_POLICY -> DeedType.PREVENTIVE_POLICY;
            default -> null;
        };
        if (type != null) {
            deeds.add(new Deed(played.playerNumber(), type, turn));
        }
    }

    private void interruptCardResolved(PlayedInterruptCard played) {
        switch (played.card().type()) {
            case MAJOR_VICTORY -> deeds.add(new Deed(played.playerNumber(), DeedType.MAJOR_VICTORY, turn));
            case CHANGE_OF_PLANS -> deeds.add(new Deed(played.playerNumber(), DeedType.CHANGE_OF_PLANS, turn));
            case STRATEGIC_PLANNING -> rollCard(played.playerNumber(), STRATEGIC_PLANNING);
            case CALCULATIONS -> rollCard(played.playerNumber(), played.calculationsModifier());
            default -> {
            }
        }
    }

    private void rollCard(int player, Integer modifier) {
        if (roll != null && modifier != null) {
            rollCards.add(new RollCard(player, modifier, roll, turn));
        }
    }

    // The cards each player played before the check, shown to everyone once all have chosen.
    private void revealedBefore(Shown shown) {
        if (check == null || !(shown.fact() instanceof SkillCheckFact.PlayedBeforeRevealed)
                || shown.revealed() == null) {
            return;
        }
        for (val played : shown.revealed()) {
            check.revealedBefore.put(played.player(), new ArrayList<>(played.cards()));
        }
    }

    private void missionDeck(ScopeLog scope, Class<? extends Fact> fact) {
        if (fact == DeckFact.CardsAddedToBottom.class) {
            missionsUnder++;
            return;
        }
        val shuffled = fact == DeckFact.DeckShuffled.class || fact == MissionFact.ShuffledBack.class;
        val kept = fact == DeckFact.CardsAddedOnTop.class;
        if (shuffled) {
            missionsUnder = 0;
        }
        if (shuffled || kept || fact == DeckFact.CardsDrawn.class) {
            missionKeptBy = kept ? scope.actor() : null;
            missionOnTop = kept && scope.actor() == seat ? missionSeen : null;
        }
    }

    private From shown(ScopeLog scope, Fact fact, From source) {
        switch (fact) {
            case PlayerFact.CardsSeen f when f.playerNumber() == seat && f.deck() == DeckId.MISSION ->
                    missionSeen = (MissionCard) f.cards().getFirst();
            case DeckFact.CardsDrawn f when f.deck() == DeckId.MISSION -> missionDeck(scope, DeckFact.CardsDrawn.class);
            case MissionFact.ShuffledBack ignored -> missionDeck(scope, MissionFact.ShuffledBack.class);
            case GameFact.TurnStarted f -> {
                turn = f.turn();
                spaceMoves.clear();
            }
            case ShipFact.ShipMoved f -> {
                shipMoved(scope, f);
                shipDeed(scope, f);
            }
            case BoardFact.LocationRepaired ignored -> repaired(scope);
            case BoardFact.ResourceIncreased ignored -> deed(scope, DeedType.RESOURCE);
            case GameFact.SkillCardPlayed f -> skillCardPlayed(f);
            case GameFact.DieRollStarted f -> roll = f.rollFor();
            case InterruptFact.InterruptCardResolved f -> interruptCardResolved(f.card());
            case PlayerFact.CharacterSelected f -> playerOf.put(f.character(), f.playerNumber());
            case PlayerFact.CharacterRemoved f -> playerOf.remove(f.character());
            case PlayerFact.CharacterMoved f -> {
                movedTo.put(f.character(), f.to());
                if (f.to() == Location.BRIG || f.to() == Location.SICKBAY) {
                    confine(scope, f);
                }
            }
            case PlayerFact.LoyaltyCardSeen f when f.playerNumber() == seat -> {
                seenLoyalty.computeIfAbsent(f.targetPlayerNumber(), ignored -> new ArrayList<>()).add(f.card());
                looks.add(new Look(seat, f.targetPlayerNumber(), f.card(), turn));
            }
            case PlayerFact.LoyaltyCardSeen f when f.targetPlayerNumber() == seat ->
                    looksAtMe.add(new Look(f.playerNumber(), seat, f.card(), turn));
            case DeckFact.CardsDrawn f when color(f.deck()) != null -> drawnFrom = f.deck();
            case PlayerFact.CardsGained f when f.pile() == PlayerPile.SKILL && drawnFrom != null -> {
                draws.add(new Draw(f.playerNumber(), color(drawnFrom), f.cards().size(), turn));
                drawnFrom = null;
            }
            case PlayerFact.LoyaltyCardRevealed f -> {
                revealedLoyalty.computeIfAbsent(f.playerNumber(), ignored -> new ArrayList<>()).add(f.card());
                if (f.card().isCylon()) {
                    revealedCylons.add(f.playerNumber());
                }
            }
            case PlayerFact.FinalFiveCardShown f ->
                    finalFiveShown.computeIfAbsent(f.playerNumber(), ignored -> new ArrayList<>()).add(f.card());
            case PlayerFact.MotiveCardRevealed f ->
                    revealedMotives.computeIfAbsent(f.playerNumber(), ignored -> new ArrayList<>()).add(f.card());
            case PlayerFact.CardsLost f when f.pile() == PlayerPile.SKILL -> {
                return new From(f.playerNumber(), f.cards().stream().map(SkillCard.class::cast).toList());
            }
            case DeckFact.CardsDrawn f when f.deck() == DeckId.DESTINY -> {
                return From.DESTINY;
            }
            case SkillCheckFact skillCheckFact -> {
                return skillCheck(scope, skillCheckFact, source);
            }
            default -> {
            }
        }
        return source;
    }

    private From hidden(Hidden hidden, From source) {
        if (hidden.fact() == PlayerFact.CardsLost.class && hidden.pile() == PlayerPile.SKILL) {
            return new From(hidden.playerNumber(), List.of());
        }
        if (hidden.fact() == DeckFact.CardsDrawn.class && color(hidden.deck()) != null) {
            drawnFrom = hidden.deck();
            return source;
        }
        if (hidden.fact() == PlayerFact.CardsGained.class && hidden.pile() == PlayerPile.SKILL && drawnFrom != null
                && hidden.playerNumber() != null) {
            draws.add(new Draw(hidden.playerNumber(), color(drawnFrom), hidden.count(), turn));
            drawnFrom = null;
            return source;
        }
        if (hidden.fact() == DeckFact.CardsDrawn.class && hidden.deck() == DeckId.DESTINY) {
            return From.DESTINY;
        }
        if (check == null) {
            return source;
        }
        if (hidden.fact() == SkillCheckFact.CardsPlaced.class && hidden.skillCheckPile() == SkillCheckPile.CARDS) {
            return putIn(source, hidden.count(), List.of());
        } else if (hidden.fact() == SkillCheckFact.CardsPlayedBefore.class && hidden.playerNumber() != null) {
            check.playedBefore.merge(hidden.playerNumber(), hidden.count(), Integer::sum);
        }
        return source;
    }

    private From skillCheck(ScopeLog scope, SkillCheckFact fact, From source) {
        if (fact instanceof SkillCheckFact.SkillCheckStarted f) {
            check = new CheckMemory(f.type(), turn);
            checks.add(check);
            return null;
        }
        if (check == null) {
            return source;
        }
        switch (fact) {
            case SkillCheckFact.TargetChosen f -> check.target = f.playerNumber();
            case SkillCheckFact.CardsPlaced f when f.pile() == SkillCheckPile.CARDS -> {
                return putIn(source, f.cards().size(), f.cards());
            }
            case SkillCheckFact.CardsPlaced f -> {
                (f.pile() == SkillCheckPile.MATCHING ? check.matching : check.nonMatching).addAll(f.cards());
                // a card from a hand straight into a divided pile ("Force Their Hand") is put into the check too
                if (source != null && source.player() > 0) {
                    return putIn(source, f.cards().size(), f.cards());
                }
                if (source != null) {
                    check.openDestiny.addAll(f.cards());
                }
            }
            case SkillCheckFact.CardsPlayedBefore f -> {
                check.playedBefore.merge(f.playerNumber(), f.cards().size(), Integer::sum);
                check.revealedBefore.computeIfAbsent(f.playerNumber(), ignored -> new ArrayList<>()).addAll(f.cards());
            }
            case SkillCheckFact.CardsShown f -> check.shown.computeIfAbsent(f.playerNumber(), ignored -> new ArrayList<>())
                    .addAll(f.cards());
            case SkillCheckFact.CardsLookedAt f when f.playerNumber() == seat ->
                    check.lookedAt.computeIfAbsent(f.targetPlayerNumber(), ignored -> new ArrayList<>()).addAll(f.cards());
            case SkillCheckFact.CardRemoved f -> {
                check.matching.remove(f.card());
                check.nonMatching.remove(f.card());
                if (scope.event() == TiebreakCardsBeforeSkillCheckEvent.class) {
                    check.returnedBefore.add(f.card());
                }
            }
            case SkillCheckFact.PoliticsCountPositive ignored -> check.politicsCountPositive = true;
            case SkillCheckFact.AbilityResolved f when f.type() == SkillCardType.ESTABLISH_NETWORK ->
                    check.engineeringDoubled = true;
            case SkillCheckFact.AbilityResolved f when f.type() == SkillCardType.ALL_HANDS_ON_DECK ->
                    check.zerosCount = true;
            case SkillCheckFact.TotalStrengthDetermined f -> check.strength = f.totalStrength();
            case SkillCheckFact.ResultDetermined f -> check.result = f.result();
            case SkillCheckFact.SkillCheckEnded ignored -> {
                check.ended = true;
                check = null;
            }
            default -> {
            }
        }
        return source;
    }

    // The cards placed are the ones that came from the source, so the source is used up.
    private From putIn(From source, int count, List<SkillCard> cards) {
        if (source == null) {
            return null;
        }
        if (source.player() == From.DESTINY.player()) {
            check.destinyCards += count;
            return null;
        }
        check.cardsIn.merge(source.player(), count, Integer::sum);
        if (source.player() == seat) {
            // the seat's own cards put in face down are hidden in its log too, but its hand showed them leaving
            check.ownCards.addAll(cards.isEmpty() ? source.cards() : cards);
        }
        return null;
    }

    // the color of a Skill Card deck, null for any other deck
    private static SkillCardColor color(DeckId deck) {
        return switch (deck) {
            case POLITICS -> SkillCardColor.POLITICS;
            case LEADERSHIP -> SkillCardColor.LEADERSHIP;
            case TACTICS -> SkillCardColor.TACTICS;
            case PILOTING -> SkillCardColor.PILOTING;
            case ENGINEERING -> SkillCardColor.ENGINEERING;
            case TREACHERY -> SkillCardColor.TREACHERY;
            case null, default -> null;
        };
    }

    /**
     * @param player 0 for the Destiny deck
     * @param cards  the cards, where the seat sees them
     */
    private record From(int player, List<SkillCard> cards) {
        static final From DESTINY = new From(0, List.of());
    }

    private void confine(ScopeLog scope, PlayerFact.CharacterMoved moved) {
        val player = playerOf.get(moved.character());
        if (player == null) {
            return;
        }
        val causes = new ArrayList<Class<? extends Event>>();
        val actors = new ArrayList<Integer>();
        var summary = new ScopeSummary(scope.parentId(), scope.actor(), scope.event());
        for (int depth = 0; summary != null && depth < CAUSE_DEPTH; depth++) {
            if (summary.event() != null) {
                causes.add(summary.event());
                actors.add(summary.actor());
            }
            summary = scopes.get(summary.parentId());
        }
        val confinement = new Confinement(player, moved.to(), turn, List.copyOf(causes), List.copyOf(actors));
        confinements.add(confinement);
        val sender = confinement.sender();
        if (sender != null) {
            accuse(sender, player, null);
        }
    }
}
