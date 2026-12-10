package xyz.zlatanov.frakkintoasters.bot;

import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.DeckFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.loyalty.SleeperAgentPhaseEvent;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.FactProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.Hidden;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.ScopeLog;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.Shown;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.UndoLog;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * What a seat's log told it, folded in order. It is never stored: a restart, an eviction or an undo folds the log
 * again from its start, so it holds only what the seat's {@code LiveUpdateProjection} shows.
 */
@Accessors(fluent = true)
public final class BotMemory {

    // how far up the parents a cause is looked for
    private static final int CAUSE_DEPTH = 12;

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
    private final Map<Integer, List<LoyaltyCard>> seenLoyalty   = new TreeMap<>();
    private final Map<Integer, List<LoyaltyCard>> revealedLoyalty = new TreeMap<>();
    private final Map<Integer, List<LoyaltyCard>> finalFiveShown = new TreeMap<>();
    private final Map<Integer, List<MotiveCard>>  revealedMotives = new TreeMap<>();
    private final TreeSet<Integer>              revealedCylons = new TreeSet<>();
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

    public BotMemory(int seat) {
        this.seat = seat;
    }

    private record ScopeSummary(int parentId, int actor, Class<? extends Event> event) {
    }

    /**
     * Why a character went to the "Brig" or "Sickbay".
     *
     * @param causes the events from the one that moved him up to the input that began it, the nearest first
     * @param actors the actor of each of them
     */
    public record Confinement(int player, Location location, int turn, List<Class<? extends Event>> causes,
                              List<Integer> actors) {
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
        private final Map<Integer, Integer>     playedBefore  = new TreeMap<>();
        private final Map<Integer, List<SkillCard>> revealedBefore = new TreeMap<>();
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
                case LiveUpdateProjection.ChoiceLog ignored -> {
                }
            }
        }
        this.sequence = sequence;
        return true;
    }

    private void fold(ScopeLog scope) {
        scopes.put(scope.scopeId(), new ScopeSummary(scope.parentId(), scope.actor(), scope.event()));
        if (scope.event() == SleeperAgentPhaseEvent.class && sleeperAgentTurn == null) {
            sleeperAgentTurn = turn;
        }
        // where the cards put into the check come from: a player's hand or the Destiny deck
        From source = null;
        for (val fact : scope.facts()) {
            switch (fact) {
                case Shown shown -> source = shown(scope, shown.fact(), source);
                case Hidden hidden -> source = hidden(hidden, source);
            }
        }
    }

    private From shown(ScopeLog scope, Fact fact, From source) {
        switch (fact) {
            case GameFact.TurnStarted f -> turn = f.turn();
            case PlayerFact.CharacterSelected f -> playerOf.put(f.character(), f.playerNumber());
            case PlayerFact.CharacterRemoved f -> playerOf.remove(f.character());
            case PlayerFact.CharacterMoved f when f.to() == Location.BRIG || f.to() == Location.SICKBAY -> confine(scope, f);
            case PlayerFact.LoyaltyCardSeen f when f.playerNumber() == seat ->
                    seenLoyalty.computeIfAbsent(f.targetPlayerNumber(), ignored -> new ArrayList<>()).add(f.card());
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
                return skillCheck(skillCheckFact, source);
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

    private From skillCheck(SkillCheckFact fact, From source) {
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
            }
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
        confinements.add(new Confinement(player, moved.to(), turn, List.copyOf(causes), List.copyOf(actors)));
    }
}
