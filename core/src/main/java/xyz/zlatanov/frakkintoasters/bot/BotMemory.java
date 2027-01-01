package xyz.zlatanov.frakkintoasters.bot;

import lombok.Getter;
import lombok.experimental.Accessors;
import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.eval.DeckStats;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.LineText;
import xyz.zlatanov.frakkintoasters.bot.talk.Said;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.*;
import xyz.zlatanov.frakkintoasters.event.*;
import xyz.zlatanov.frakkintoasters.event.action.*;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.LaunchNukeEvent;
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
import xyz.zlatanov.frakkintoasters.event.location.pegasus.MainBatteriesEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.SleeperAgentPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.ChooseCharacterForBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ResolveSkillCheckAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ResolveSkillCheckResultEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.TiebreakCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection.*;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.ship.ShipZone;
import xyz.zlatanov.frakkintoasters.state.skill.*;

import java.util.*;
import java.util.function.IntPredicate;
import java.util.stream.Stream;

/**
 * What a seat's log and the lines of the chat told it, folded in order. It is never stored: a restart, an eviction or an
 * undo folds them again from the start, so it holds only what the seat's {@code LiveUpdateProjection} and the chat show.
 */
@Accessors(fluent = true)
public final class BotMemory {

    // how far up the parents a cause is looked for
    private static final int CAUSE_DEPTH            = 20;
    // what "Strategic Planning" adds to a roll
    private static final int STRATEGIC_PLANNING     = 2;
    // how much easier "Jury Rigged" makes a check, and a target in the "Brig" the check of the "Airlock"
    private static final int JURY_RIGGED_REDUCTION  = 4;
    private static final int AIRLOCK_BRIG_REDUCTION = 4;
    // two strong cards: more than most players add to a check
    private static final int TWO_STRONG_CARDS       = 10;
    // an "Executive Order" is a movement and an action, or two actions
    private static final int ORDER_GRANTS           = 2;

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
    private       int sequence;
    // the entries of the seat's own log folded so far, by which the lines have their place
    private       int place;
    @Getter
    private       int turn;
    // whose turn it is
    private       int current;

    private final Map<Character, Integer>         playerOf        = new EnumMap<>(Character.class);
    private final Map<Integer, ScopeSummary>      scopes          = new HashMap<>();
    private final List<CheckMemory>               checks          = new ArrayList<>();
    private       CheckMemory                     check;
    private final List<Confinement>               confinements    = new ArrayList<>();
    private final List<Accusation>                accusations     = new ArrayList<>();
    // where each character went last, its setup location aside
    private final Map<Character, Location>        movedTo         = new EnumMap<>(Character.class);
    // whether the player about to pick somebody for the "Brig" could have sent nobody
    private       boolean                         maySendNobody;
    private final Map<Integer, List<LoyaltyCard>> seenLoyalty     = new TreeMap<>();
    private final Map<Integer, List<LoyaltyCard>> revealedLoyalty = new TreeMap<>();
    private final Map<Integer, List<LoyaltyCard>> finalFiveShown  = new TreeMap<>();
    private final Map<Integer, List<MotiveCard>>  revealedMotives = new TreeMap<>();
    private final TreeSet<Integer>                revealedCylons  = new TreeSet<>();
    private final Set<Integer>                    infiltrating    = new HashSet<>();
    private final List<Look>                      looks           = new ArrayList<>();
    private final List<Look>                      looksAtMe       = new ArrayList<>();
    private final List<Glance>                    glances         = new ArrayList<>();
    private final List<ClaimMemory>               claims          = new ArrayList<>();
    // the Loyalty Cards each player holds, revealed or not
    private final Map<Integer, Integer>           loyaltyCards    = new HashMap<>();
    private final List<SectionChoice>             sectionChoices  = new ArrayList<>();
    private final List<Draw>                      draws           = new ArrayList<>();
    private final List<Deed>                      deeds           = new ArrayList<>();
    private final List<OrderMemory>               orders          = new ArrayList<>();
    /**
     * How many actions the players took.
     */
    @Getter
    private       int                             actions;
    /**
     * The latest ask for "Strategic Planning", {@code null} without one this turn.
     */
    @Getter
    private       RollAsk                         rollAsk;
    // the scope of the last look at Loyalty Cards
    private       int                             lookScope       = -1;
    // the Mission Card the seat looked at last
    private       MissionCard                     missionSeen;
    /**
     * The Mission Card the seat knows on top of its deck, {@code null} for none.
     */
    @Getter
    private       MissionCard                     missionOnTop;
    /**
     * Who looked at the top Mission Card last and left it there, {@code null} for nobody.
     */
    @Getter
    private       Integer                         missionKeptBy;
    /**
     * How many Mission Cards went under their deck since it was last shuffled.
     */
    @Getter
    private       int                             missionsUnder;
    // the lines heard that aren't about a check
    private final List<Heard>                     lines           = new ArrayList<>();
    // each person's ask for an "Executive Order" that no current player who could give one has taken his action since
    private final Map<Integer, Heard>             openRequests    = new TreeMap<>();
    // those about the check the Crisis Card may bring: they count from its draw on
    private final List<Heard>                     early           = new ArrayList<>();
    private       boolean                         crisisDrawn;
    /**
     * How many lines people said, whatever they were about.
     */
    @Getter
    private       int                             linesOfPeople;
    // what the die roll under way decides
    private       RollFor                         roll;
    private final List<RollCard>                  rollCards       = new ArrayList<>();
    // the scope of the latest repair
    private       int                             repairScope     = -1;
    // the space area of each ship around Galactica
    private final Map<Integer, Location>          shipAt          = new HashMap<>();
    private final Set<Integer>                    civilianShips   = new HashSet<>();
    private final Set<Integer>                    cylonShips      = new HashSet<>();
    // the ships the seat moved from one space area to another in this turn
    private final List<SpaceMove>                 spaceMoves      = new ArrayList<>();
    // the Skill Card deck the scope drew from, until a player gains the cards
    private       DeckId                          drawnFrom;
    /**
     * The turn the Sleeper Agent phase began, {@code null} before it.
     */
    private       Integer                         sleeperAgentTurn;
    /**
     * The answer the bot means to give at its next decision, picked with the option that asks it.
     */
    @Getter
    private       Event                           intent;
    /**
     * The seat's last move, {@code null} before it: where it went to act.
     */
    @Getter
    private       Moved                           moved;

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
     * A look at a player's Loyalty Cards as everyone saw it, who learned nothing of them.
     *
     * @param cards how many he looked at
     */
    public record Glance(int looker, int player, int cards, int turn) {
    }

    /**
     * What a player said that another one is. What he says later of the same one takes its place.
     */
    @Getter
    @Accessors(fluent = true)
    public static final class ClaimMemory {
        private final int     speaker;
        private final int     named;
        private final boolean cylon;
        // how many Loyalty Cards of the one named he had looked at, of how many; none for a guess
        private final int     seen;
        private final int     held;
        // the speaker's own cards then
        private final int     own;
        private final boolean beforeSleeperAgents;
        // whether the one named answered that he is human
        private       boolean denied;

        private ClaimMemory(int speaker, int named, boolean cylon, int seen, int held, int own,
                            boolean beforeSleeperAgents) {
            this.speaker = speaker;
            this.named = named;
            this.cylon = cylon;
            this.seen = seen;
            this.held = held;
            this.own = own;
            this.beforeSleeperAgents = beforeSleeperAgents;
        }
    }

    /**
     * A line of another player or of the seat itself, in the turn it was said. A person's ask for an "Executive Order" is
     * heard again in the next turn where it came too late for the current player, or he couldn't give one.
     *
     * @param person whether a person said it and not a bot
     * @param asked  how many players had had their turn to put cards into the check by then
     */
    public record Heard(int player, boolean person, Line line, int turn, int asked) {
    }

    /**
     * A section of a Crisis or Super Crisis Card that its chooser picked.
     *
     * @param crisis      {@code null} for a Super Crisis Card
     * @param superCrisis {@code null} for a Crisis Card
     */
    public record SectionChoice(int chooser, CrisisCard crisis, SuperCrisisCard superCrisis, Section section,
                                int turn) {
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
        private final SkillCheckType                type;
        private final int                           turn;
        // whom everyone knew for a Cylon as it began
        private final Set<Integer>                  openCylons;
        // how many players there are to put cards in
        private final int                           players;
        private       Integer                       target;
        private final Map<Integer, Integer>         cardsIn        = new TreeMap<>();
        // who had his turn to put cards in, in order
        private final List<Integer>                 asked          = new ArrayList<>();
        private final List<SkillCard>               ownCards       = new ArrayList<>();
        private       int                           destinyCards;
        // the Destiny cards everyone saw going in ("Trust Instincts")
        private final List<SkillCard>               openDestiny    = new ArrayList<>();
        // the abilities that change what a card counts for
        private       boolean                       engineeringDoubled;
        private       boolean                       zerosCount;
        private final Map<Integer, Integer>         playedBefore   = new TreeMap<>();
        private final Map<Integer, List<SkillCard>> revealedBefore = new TreeMap<>();
        // the cards played before it that lost the tiebreak and went back to their hands
        private final List<SkillCard>               returnedBefore = new ArrayList<>();
        private       boolean                       politicsCountPositive;
        // the piles as everyone saw them: a card thrown out or taken since ("Red Tape") was in it all the same
        private final List<SkillCard>               matching       = new ArrayList<>();
        private final List<SkillCard>               nonMatching    = new ArrayList<>();
        private final Map<Integer, List<SkillCard>> shown          = new TreeMap<>();
        // the cards of a player the seat looked at ("Probation"), by that player
        private final Map<Integer, List<SkillCard>> lookedAt       = new TreeMap<>();
        // what the players said about it, in order
        private final List<Heard>                   lines          = new ArrayList<>();
        // whether somebody who had said something about it left his seat to another one
        private       boolean                       handedOver;
        // how much harder than printed it is, but for "Jury Rigged"
        private       int                           adjusted;
        private       Integer                       strength;
        private       SkillCheckResult              result;
        private       boolean                       ended;

        private CheckMemory(SkillCheckType type, int turn, Set<Integer> openCylons, int players) {
            this.type = type;
            this.turn = turn;
            this.openCylons = openCylons;
            this.players = players;
        }

        /**
         * Whether everyone knew the player for a Cylon as it began, a Cylon Leader who isn't Infiltrating among them: he
         * puts in one card at most (rule 6.1.2.3).
         */
        public boolean openCylon(int player) {
            return openCylons.contains(player);
        }

        public int cardsIn(int player) {
            return cardsIn.getOrDefault(player, 0);
        }

        /**
         * What the players said about it, in order.
         */
        public List<Heard> lines() {
            return Collections.unmodifiableList(lines);
        }

        /**
         * Who said that he passes it alone, in the order their word counts: a person's before a bot's, then the first.
         * What a player says of it later replaces what he said before.
         */
        public List<Heard> solos() {
            val solos = new LinkedHashMap<Integer, Heard>();
            for (val heard : lines) {
                if (heard.line() instanceof Line.Solo) {
                    solos.put(heard.player(), heard);
                }
            }
            return solos.values().stream().sorted(Comparator.comparing((Heard heard) -> !heard.person())).toList();
        }

        /**
         * What the player last said that he adds to it, {@code null} for nothing.
         */
        public Line.Pledge pledge(int player) {
            return pledge(player, ignored -> false);
        }

        /**
         * What the player said that he adds to it and is still held to: not once somebody said that the cards are better
         * saved, before his went in, nor where everyone saw it lost by then.
         *
         * @param believed whose advice frees him
         */
        public Line.Pledge pledge(int player, IntPredicate believed) {
            Line.Pledge last = null;
            for (val heard : lines) {
                if (heard.line() instanceof Line.Save && believed.test(heard.player()) && !hadPlayed(player, heard)) {
                    last = null;
                } else if (heard.player() == player && heard.line() instanceof Line.Pledge pledge) {
                    last = pledge;
                } else if (heard.player() == player && heard.line() instanceof Line.Playing(var cards)
                        && !asHePlayed(heard)) {
                    last = cards;
                }
            }
            return last == null || lost(player, last) ? null : last;
        }

        // Whether the open cards ("Investigative Committee") told everyone as the player's turn came that what he promised
        // changes nothing: with it, and two strong cards from each one after him, a strong card and more is missing.
        private boolean lost(int player, Line.Pledge promised) {
            if (!playedBefore(SkillCardType.INVESTIGATIVE_COMMITTEE)) {
                return false;
            }
            val turn = asked.indexOf(player);
            val before = turn < 0 ? asked : asked.subList(0, turn);
            val colors = counted();
            val in = before.stream().flatMap(other -> shown.getOrDefault(other, List.of()).stream())
                    .mapToInt(card -> colors.contains(card.type().color()) ? card.value() : -card.value()).sum();
            val lowest = type.partialPass() == null ? difficulty() : Math.min(type.partialPass(), difficulty());
            return in + DeckStats.most(promised) + (players - before.size() - 1) * TWO_STRONG_CARDS
                    + DeckStats.STRONGEST < lowest;
        }

        /**
         * The cards the player named as he put his in, {@code null} where he named none: nothing came between that would
         * excuse him, so he is held to them whatever he had promised. Said before his turn they are a promise.
         */
        public Line.Pledge playing(int player) {
            Line.Pledge last = null;
            for (val heard : lines) {
                if (heard.player() == player && heard.line() instanceof Line.Playing(var cards) && asHePlayed(heard)) {
                    last = cards;
                } else if (heard.player() != player && heard.line() instanceof Line.Save && !hadPlayed(player, heard)) {
                    last = null;
                }
            }
            return last;
        }

        // whether he was the next to put cards in
        private boolean asHePlayed(Heard heard) {
            return heard.asked() < asked.size() && asked.get(heard.asked()) == heard.player();
        }

        // whether the player's turn to put cards in was over when it was said
        private boolean hadPlayed(int player, Heard heard) {
            return asked.subList(0, heard.asked()).contains(player);
        }

        /**
         * The cards the player said are his: as he put them in, or else as he promised them.
         *
         * @param believed whose advice frees him of a promise
         */
        public Line.Pledge cards(int player, IntPredicate believed) {
            val playing = playing(player);
            return playing != null ? playing : pledge(player, believed);
        }

        /**
         * Whether the player said beforehand what he adds.
         */
        public boolean promised(int player) {
            return lines.stream().anyMatch(heard -> heard.player() == player && heard.line() instanceof Line.Pledge);
        }

        /**
         * Whether those believed say that the cards are better saved: the last of them who spoke of it does.
         */
        public boolean saved(IntPredicate believed) {
            return lines.stream().filter(heard -> believed.test(heard.player()))
                    .map(Heard::line)
                    .filter(line -> line instanceof Line.Save || line instanceof Line.CanPass)
                    .reduce((first, last) -> last)
                    .filter(Line.Save.class::isInstance).isPresent();
        }

        /**
         * Whether the player said that he adds nothing, or nothing more.
         */
        public boolean refused(int player) {
            return said(player, new Line.Refusal(Line.Refusal.Asked.ADD));
        }

        /**
         * Who asked for a card before it, everyone or somebody by name, in order.
         */
        public List<Heard> cardsAskedFor() {
            return lines.stream()
                    .filter(heard -> heard.line() instanceof Line.Question question && question.card() != null).toList();
        }

        /**
         * The strength that passes it, with what lowered it so far.
         */
        public int difficulty() {
            return type.difficulty() + adjusted - (playedBefore(SkillCardType.JURY_RIGGED) ? JURY_RIGGED_REDUCTION : 0);
        }

        /**
         * Whether the player kept his cards because of what another one had said by then: that the cards are better saved,
         * or that he passes it alone, and he got the card he asked for. Where one of them left his seat nobody is asked
         * what he kept them for.
         */
        public boolean toldToKeepOut(int player) {
            return handedOver || lines.stream().anyMatch(heard -> heard.player() != player && !hadPlayed(player, heard)
                    && (heard.line() instanceof Line.Save
                    || heard.line() instanceof Line.Solo(var card) && (card == null || playedBefore(card))));
        }

        /**
         * Who said that he plays such a card before it.
         */
        public List<Integer> offers(SkillCardType card) {
            return lines.stream().filter(heard -> heard.line().equals(new Line.Offer(card))).map(Heard::player).toList();
        }

        /**
         * Whether the player said this about it.
         */
        public boolean said(int player, Line line) {
            return lines.stream().anyMatch(heard -> heard.player() == player && heard.line().equals(line));
        }

        /**
         * Whether a card of the type was played before it and stayed.
         */
        public boolean playedBefore(SkillCardType card) {
            return standing().stream().anyMatch(played -> played.type() == card);
        }

        // the cards played before it but those that lost the tiebreak
        private List<SkillCard> standing() {
            val standing = new ArrayList<SkillCard>();
            revealedBefore.values().forEach(standing::addAll);
            returnedBefore.forEach(standing::remove);
            return standing;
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
            if (playedBefore(SkillCardType.SCIENTIFIC_RESEARCH)) {
                countAlso(colors, SkillCardColor.ENGINEERING);
            }
            if (playedBefore(SkillCardType.AT_ANY_COST)) {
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

    /**
     * An ask for "Strategic Planning" on the asker's next roll.
     */
    @Getter
    @Accessors(fluent = true)
    public static final class RollAsk {
        private final int           player;
        // who said that they play one
        private final List<Integer> offered = new ArrayList<>();
        // whether the die rolls now or did
        private       boolean       rolled;

        private RollAsk(int player) {
            this.player = player;
        }
    }

    /**
     * An "Executive Order" as everyone saw it: what its target had said he would do with it, and whether he did.
     */
    @Getter
    @Accessors(fluent = true)
    public static final class OrderMemory {
        private final int          giver;
        private final int          target;
        private final int          turn;
        // null where he asked for none this turn or didn't say
        private       Line.Promise promise;
        // whether there was anything on the table to keep it with
        private final boolean      possible;
        private       boolean      kept;
        // the grants begun: a movement or an action, and the last action
        private       int          grants;
        private       boolean      over;

        private OrderMemory(int giver, int target, int turn, Line.Promise promise, boolean possible) {
            this.giver = giver;
            this.target = target;
            this.turn = turn;
            this.promise = promise;
            this.possible = possible;
        }

        /**
         * Whether the action he takes now is the order's last.
         */
        public boolean lastAction() {
            return grants >= ORDER_GRANTS;
        }
    }

    public List<CheckMemory> checks() {
        return Collections.unmodifiableList(checks);
    }

    public List<OrderMemory> orders() {
        return Collections.unmodifiableList(orders);
    }

    /**
     * The "Executive Order" whose target acts now, {@code null} for none.
     */
    public OrderMemory order() {
        return orders.isEmpty() || orders.getLast().over ? null : orders.getLast();
    }

    /**
     * Whether the players of this table name their cards as they put them into a check: who doesn't stands out.
     */
    public boolean cardsNamed() {
        return checks.stream().flatMap(each -> each.lines.stream()).anyMatch(heard -> heard.line() instanceof Line.Playing);
    }

    /**
     * What the player asked an "Executive Order" for this turn, or too late for the one before, {@code null} where he asked
     * for none.
     */
    public Line.OrderRequest request(int player) {
        return lines.stream().filter(heard -> requestOf(player, heard))
                .map(heard -> (Line.OrderRequest) heard.line())
                .reduce((first, last) -> last).orElse(null);
    }

    private boolean requestOf(int player, Heard heard) {
        return heard.player() == player && heard.turn() == turn && heard.line() instanceof Line.OrderRequest;
    }

    /**
     * What people asked everyone or the seat, and it hasn't answered: about the check under way, or this turn. An
     * "Executive Order" asked for is among it, whosever turn it is.
     */
    public List<Heard> questions() {
        val open = new ArrayList<Heard>();
        Stream.concat(check == null ? Stream.<Heard>empty() : check.lines.stream(),
                lines.stream().filter(heard -> heard.turn() == turn)).forEach(heard -> {
            if (heard.player() == seat) {
                open.removeIf(question -> answers(heard.line(), question.line()));
            } else if (heard.person() && (heard.line() instanceof Line.OrderRequest
                    || heard.line() instanceof Line.Question question && asks(question))) {
                open.add(heard);
            }
        });
        return open;
    }

    /**
     * Whether the question is put to the seat, by name or with everyone else.
     */
    public boolean asks(Line.Question question) {
        return question.to() == null || Objects.equals(playerOf.get(question.to()), seat);
    }

    private static boolean answers(Line line, Line question) {
        return switch (question) {
            case Line.OrderRequest ignored -> line instanceof Line.GiveOrder
                    || line.equals(new Line.Refusal(Line.Refusal.Asked.ORDER));
            case Line.Question(var about, var card, var ignored) -> switch (about) {
                case ADD -> line instanceof Line.Pledge || line instanceof Line.Playing || line instanceof Line.Solo
                        || line instanceof Line.Save || line.equals(new Line.Refusal(Line.Refusal.Asked.ADD));
                case SAVE -> line instanceof Line.Save || line instanceof Line.CanPass || line instanceof Line.Solo;
                case SUSPECT -> line instanceof Line.Suspect;
                case PLAY -> line.equals(new Line.Offer(card))
                        || line.equals(new Line.Refusal(Line.Refusal.Asked.PLAY, card));
            };
            default -> false;
        };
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
     * Who looked at whose Loyalty Cards, the seat's own looks among them.
     */
    public List<Glance> glances() {
        return Collections.unmodifiableList(glances);
    }

    /**
     * What the players say that others are, the last word of each on each.
     */
    public List<ClaimMemory> claims() {
        return Collections.unmodifiableList(claims);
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

    /**
     * The lines heard that aren't about a skill check, in order; those are in its {@link CheckMemory}.
     */
    public List<Heard> lines() {
        return Collections.unmodifiableList(lines);
    }

    public void intent(Event intent) {
        this.intent = intent;
    }

    public boolean fold(LiveUpdateProjection log, int sequence) {
        return fold(log, sequence, List.of());
    }

    /**
     * Folds the seat's log from {@link #sequence()} on, and hears what was said since where it was said.
     *
     * @param sequence the journal's size the log reaches
     * @param said     by its place
     * @return {@code false} when the log holds an undo of entries already folded: the memory is then out of step with
     * the journal and has to be folded anew from its start
     */
    public boolean fold(LiveUpdateProjection log, int sequence, List<Said> said) {
        val incremental = this.sequence > 0;
        var next = 0;
        for (val entry : log.entries()) {
            while (next < said.size() && said.get(next).place() <= place) {
                hear(said.get(next++));
            }
            place++;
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
        said.subList(next, said.size()).forEach(this::hear);
        this.sequence = sequence;
        return true;
    }

    /**
     * Hears a message said now, at the end of the log folded so far.
     */
    public void hear(int player, boolean person, String text) {
        hear(new Said(place, player, person, text));
    }

    // Nobody listens to a revealed Cylon, nor to a player without a character: an eliminated one. The lines are read with
    // the characters of that moment, so a memory folded anew after an execution reads them as it did.
    private void hear(Said said) {
        if (said.text() == null) {
            handedOver(said.seat());
        } else if (!revealedCylons.contains(said.seat()) && playerOf.containsValue(said.seat())) {
            LineText.read(said.text(), playerOf.keySet()).forEach(line -> hear(line, said.seat(), said.person()));
        }
    }

    private void hear(Line line, int player, boolean person) {
        if (person) {
            linesOfPeople++;
        }
        val heard = new Heard(player, person, line, turn, check == null ? 0 : check.asked.size());
        val aboutCheck = switch (line) {
            case Line.Pledge ignored -> true;
            case Line.Playing ignored -> true;
            case Line.Solo ignored -> true;
            case Line.Save ignored -> true;
            case Line.Offer(var card) -> card.playableBeforeSkillCheck();
            case Line.OrderRequest ignored -> false;
            case Line.RollRequest ignored -> false;
            case Line.Claim ignored -> false;
            case Line.Denial ignored -> false;
            case Line.Question(var about, var ignored, var to) -> about != Line.Question.About.SUSPECT;
            case Line.CanPass ignored -> true;
            case Line.Suspect ignored -> false;
            case Line.GiveOrder ignored -> false;
            case Line.Refusal(var asked, var ignored) -> asked != Line.Refusal.Asked.ORDER;
        };
        if (line instanceof Line.RollRequest) {
            rollAsk = new RollAsk(player);
        } else if (line instanceof Line.Offer(
                var card
        ) && card == SkillCardType.STRATEGIC_PLANNING && rollAsk != null) {
            rollAsk.offered.add(player);
        } else if (line instanceof Line.Claim claim) {
            claimed(player, claim);
        } else if (line instanceof Line.Denial) {
            claims.stream().filter(claim -> claim.named == player && claim.cylon).forEach(claim -> claim.denied = true);
        }
        // a bot asks again where it still wants one
        if (person && line instanceof Line.OrderRequest) {
            openRequests.put(player, heard);
        }
        if (!aboutCheck) {
            lines.add(heard);
        } else if (check != null) {
            check.lines.add(heard);
        } else if (crisisDrawn) {
            early.add(heard);
        }
    }

    // What he said that he would do binds only him, not who plays his seat now. What he said of the Loyalty Cards he
    // looked at stays said.
    private void handedOver(int player) {
        early.removeIf(heard -> heard.player() == player);
        if (check != null && check.lines.removeIf(heard -> heard.player() == player)) {
            check.handedOver = true;
        }
        lines.removeIf(heard -> requestOf(player, heard));
        openRequests.remove(player);
        if (order() != null && order().target == player) {
            order().promise = null;
        }
        if (rollAsk != null && rollAsk.player == player) {
            rollAsk = null;
        } else if (rollAsk != null) {
            rollAsk.offered.remove((Integer) player);
        }
    }

    private void claimed(int speaker, Line.Claim claim) {
        val named = playerOf.get(claim.character());
        if (named == null || named == speaker) {
            return;
        }
        val before = claims.stream().filter(each -> each.speaker == speaker && each.named == named).findFirst();
        val seen = glances.stream().filter(glance -> glance.looker() == speaker && glance.player() == named)
                .mapToInt(Glance::cards).reduce(0, (first, last) -> last);
        val said = new ClaimMemory(speaker, named, claim.cylon(), seen, loyaltyCards.getOrDefault(named, 1),
                loyaltyCards.getOrDefault(speaker, 1), sleeperAgentTurn == null);
        said.denied = before.isPresent() && before.get().cylon == claim.cylon() && before.get().denied;
        before.ifPresent(claims::remove);
        claims.add(said);
    }

    private void crisis(boolean drawn) {
        crisisDrawn = drawn;
        early.clear();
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
        ordered(scope);
        if (scope.event() != null && ActionEvent.class.isAssignableFrom(scope.event())) {
            actions++;
            if (Objects.equals(scope.actor(), current) && !openCylons().contains(current)) {
                openRequests.keySet().removeIf(player -> player != current);
            }
        }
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
                    switch (shown.fact()) {
                        case PlayerFact.LoyaltyCardSeen look ->
                                glance(look.playerNumber(), look.targetPlayerNumber(), 1, scope);
                        case PlayerFact.CardsGained gained ->
                                loyalty(gained.pile(), gained.playerNumber(), gained.cards().size());
                        case PlayerFact.CardsLost lost ->
                                loyalty(lost.pile(), lost.playerNumber(), -lost.cards().size());
                        default -> {
                        }
                    }
                }
                case Hidden hidden -> {
                    if (hidden.fact() == PlayerFact.LoyaltyCardSeen.class) {
                        glance(hidden.playerNumber(), hidden.otherPlayerNumber(), hidden.count(), scope);
                    } else if (hidden.pile() == PlayerPile.LOYALTY) {
                        loyalty(hidden.pile(), hidden.playerNumber(),
                                hidden.fact() == PlayerFact.CardsGained.class ? hidden.count() : -hidden.count());
                    }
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
        if (scope.event() == PlayCardsIntoSkillCheckEvent.class && check != null) {
            check.asked.add(scope.actor());
        }
        accused(scope);
        // everyone draws the color named, from the deck everyone sees
        if (scope.event() == CaptainsCabinEvent.class && draws.size() > drawn
                && draws.get(drawn).color() != SkillCardColor.TREACHERY) {
            deeds.add(new Deed(scope.actor(), DeedType.CABIN, turn));
        }
    }

    // Whom an "Executive Order" went to, and whether he does what he said.
    private void ordered(ScopeLog scope) {
        if (scope.details() instanceof ExecutiveOrderEvent order && order.targetPlayerNumber() != null) {
            if (order() != null) {
                return; // the same one again, once the cost of the card is paid ("Reluctant")
            }
            val request = request(order.targetPlayerNumber());
            val promise = request == null ? null : request.promise();
            orders.add(new OrderMemory(scope.actor(), order.targetPlayerNumber(), turn, promise,
                    promise != null && possible(promise, order.targetPlayerNumber())));
            return;
        }
        val order = order();
        if (order == null) {
            return;
        }
        if (order.promise != null && !order.kept) {
            order.kept = switch (order.promise.kind()) {
                case ESCORT -> movesCivilianShip(scope);
                case ATTACK -> scope.event() == AttackCylonShipEvent.class || scope.event() == LaunchNukeEvent.class
                        || scope.event() == MainBatteriesEvent.class;
                case PLAY_CARD -> scope.event() != null && scope.actor() == order.target
                        && (SkillCardEvent.class.isAssignableFrom(scope.event())
                        || QuorumCardEvent.class.isAssignableFrom(scope.event())
                        || MutinyCardEvent.class.isAssignableFrom(scope.event()));
                case USE_LOCATION -> scope.details() instanceof LocationEvent used
                        && used.location() == order.promise.location();
                case LEAVE_SICKBAY, LEAVE_MEDICAL_CENTER -> !sickbay(order.target);
            };
        }
        if (scope.event() == GrantEvent.class && scope.actor() == order.target) {
            order.grants++;
        }
        if (scope.event() == ResetActingPlayerEvent.class) {
            order.over = true;
        }
    }

    private boolean possible(Line.Promise promise, int player) {
        return switch (promise.kind()) {
            case ESCORT -> inSpace(civilianShips);
            case ATTACK -> inSpace(cylonShips);
            case LEAVE_SICKBAY, LEAVE_MEDICAL_CENTER -> sickbay(player);
            case PLAY_CARD -> true;
            // whoever gave the order may have left it nothing to do
            case USE_LOCATION -> switch (promise.location()) {
                case COMMUNICATIONS -> inSpace(civilianShips);
                case WEAPONS_CONTROL, MAIN_BATTERIES, PEGASUS_CIC -> inSpace(cylonShips);
                default -> true;
            };
        };
    }

    private boolean inSpace(Set<Integer> ships) {
        return shipAt.keySet().stream().anyMatch(ships::contains);
    }

    private boolean sickbay(int player) {
        return playerOf.entrySet().stream().filter(entry -> entry.getValue() == player)
                .map(entry -> movedTo.get(entry.getKey()))
                .anyMatch(location -> location == Location.SICKBAY || location == Location.MEDICAL_CENTER);
    }

    // escorted, or moved from one area to another ("Communications")
    private boolean movesCivilianShip(ScopeLog scope) {
        return scope.facts().stream().anyMatch(fact -> fact instanceof Shown(ShipFact.ShipMoved moved, var ignored)
                && civilianShips.contains(moved.shipId()) && moved.from() == ShipZone.GALACTICA_SPACE
                && (moved.to() == ShipZone.CIVILIAN_DECK || moved.to() == ShipZone.GALACTICA_SPACE));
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
                        && Objects.equals(hidden.playerNumber(), seat) && hidden.pile() == PlayerPile.SKILL ->
                        paid = true;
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
        if (moved.from() == ShipZone.CIVILIAN_DECK || moved.from() == ShipZone.PREPARED_CIVILIAN_SHIPS) {
            civilianShips.add(moved.shipId());
        } else if (moved.from() == ShipZone.CYLON_SUPPLY || moved.from() == ShipZone.CYLON_FLEET_SPACE) {
            cylonShips.add(moved.shipId());
        }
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

    // an ask is for one roll
    private void rollStarted() {
        if (rollAsk != null && rollAsk.rolled) {
            rollAsk = null;
        } else if (rollAsk != null) {
            rollAsk.rolled = true;
        }
    }

    private void rollCard(int player, Integer modifier) {
        if (roll != null && modifier != null) {
            rollCards.add(new RollCard(player, modifier, roll, turn));
        }
    }

    // the cards of one look come one by one
    private void glance(int looker, int player, int cards, ScopeLog scope) {
        val more = lookScope == scope.scopeId() && glances.getLast().looker() == looker
                && glances.getLast().player() == player;
        glances.add(new Glance(looker, player, cards + (more ? glances.removeLast().cards() : 0), turn));
        lookScope = scope.scopeId();
    }

    private void loyalty(PlayerPile pile, int player, int cards) {
        if (pile == PlayerPile.LOYALTY) {
            loyaltyCards.merge(player, cards, Integer::sum);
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
                rollAsk = null;
                spaceMoves.clear();
                crisis(false);
            }
            case PlayerFact.OwnTurnStarted f -> {
                current = f.playerNumber();
                openRequests.values().forEach(heard -> lines.add(new Heard(heard.player(), true, heard.line(), turn, 0)));
            }
            case GameFact.CrisisCardPlayed ignored -> crisis(true);
            case ShipFact.ShipMoved f -> {
                shipMoved(scope, f);
                shipDeed(scope, f);
            }
            case BoardFact.LocationRepaired ignored -> repaired(scope);
            case BoardFact.ResourceIncreased ignored -> deed(scope, DeedType.RESOURCE);
            case GameFact.SkillCardPlayed f -> skillCardPlayed(f);
            case GameFact.DieRollStarted f -> {
                roll = f.rollFor();
                rollStarted();
            }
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
            case PlayerFact.InfiltrationStarted f -> infiltrating.add(f.playerNumber());
            case PlayerFact.InfiltrationEnded f -> infiltrating.remove(f.playerNumber());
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

    private Set<Integer> openCylons() {
        val cylons = new HashSet<>(revealedCylons);
        playerOf.forEach((character, player) -> {
            if (character.type() == CharacterType.CYLON_LEADER && !infiltrating.contains(player)) {
                cylons.add(player);
            }
        });
        return cylons;
    }

    private From skillCheck(ScopeLog scope, SkillCheckFact fact, From source) {
        if (fact instanceof SkillCheckFact.SkillCheckStarted f) {
            check = new CheckMemory(f.type(), turn, openCylons(), playerOf.size());
            checks.add(check);
            check.lines.addAll(early);
            crisis(false);
            return null;
        }
        if (check == null) {
            return source;
        }
        switch (fact) {
            case SkillCheckFact.TargetChosen f -> {
                check.target = f.playerNumber();
                if (check.type == SkillCheckType.AIRLOCK && playerOf.entrySet().stream().anyMatch(entry ->
                        entry.getValue() == f.playerNumber() && movedTo.get(entry.getKey()) == Location.BRIG)) {
                    check.adjusted -= AIRLOCK_BRIG_REDUCTION;
                }
            }
            case SkillCheckFact.DifficultyAdjusted f -> check.adjusted += f.delta();
            case SkillCheckFact.CardsPlaced f when f.pile() == SkillCheckPile.CARDS -> {
                return putIn(source, f.cards().size(), f.cards());
            }
            case SkillCheckFact.CardsPlaced f -> {
                val matching = f.pile() == SkillCheckPile.MATCHING;
                if (source == null) {
                    // an ability moved them from the other pile ("All Hands on Deck")
                    f.cards().forEach((matching ? check.nonMatching : check.matching)::remove);
                }
                (matching ? check.matching : check.nonMatching).addAll(f.cards());
                // a card from a hand straight into a divided pile ("Force Their Hand") is put into the check too, and
                // everyone sees whose it is
                if (source != null && source.player() > 0) {
                    check.shown.computeIfAbsent(source.player(), ignored -> new ArrayList<>()).addAll(f.cards());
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
            case SkillCheckFact.CardsShown f ->
                    check.shown.computeIfAbsent(f.playerNumber(), ignored -> new ArrayList<>())
                            .addAll(f.cards());
            case SkillCheckFact.CardsLookedAt f when f.playerNumber() == seat ->
                    check.lookedAt.computeIfAbsent(f.targetPlayerNumber(), ignored -> new ArrayList<>()).addAll(f.cards());
            case SkillCheckFact.CardRemoved f when scope.event() == TiebreakCardsBeforeSkillCheckEvent.class ->
                    check.returnedBefore.add(f.card());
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
