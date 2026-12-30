package xyz.zlatanov.frakkintoasters.arena;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotAnswer;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.eval.EffectKey;
import xyz.zlatanov.frakkintoasters.bot.eval.EffectTable;
import xyz.zlatanov.frakkintoasters.bot.eval.Position;
import xyz.zlatanov.frakkintoasters.bot.eval.PositionValue;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.journal.FactApplier;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.FactRecorded;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.ActivateUnmannedViperEvent;
import xyz.zlatanov.frakkintoasters.event.ActivateViperEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.ViperActivation;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonOnExecutionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.DetermineSkillCheckResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.state.Die;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Player;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.skill.PlayedCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * What one arena game's bots did: one thread fills it, the run merges it.
 */
final class ArenaGame {

    /**
     * A bot's answer that something went wrong in: a policy threw or answered something unlisted, or the engine refused
     * what the bot answered.
     */
    record Fallback(int players, long seed, int seat, String kind, String policy, String what, String why) {
    }

    // by the kind of decision, how often each policy answered it
    final Map<String, Map<String, Integer>> decisions = new TreeMap<>();
    final List<Fallback>                    fallbacks = new ArrayList<>();
    final Histogram                         answerTime = new Histogram();
    final Histogram                         foldTime   = new Histogram();
    final int                               players;
    final long                              seed;
    GameReport                              report;
    Team                                    winner;
    // the game stopped with every human in the "Brig", where nobody draws a Crisis Card: a valid stall
    boolean                                 brigStall;
    int                                     turns;
    int                                     distance;

    ArenaGame(int players, long seed) {
        this.players = players;
        this.seed = seed;
    }

    // a single game's answers and the state at each turn, kept only when asked for (ArenaRun's --seed)
    List<String> trace;
    private int  tracedTurn;

    void trace(int seat, String kind, Side side, GameProjection projection, BotAnswer answer) {
        if (trace == null) {
            return;
        }
        val turn = projection.turn().number();
        if (turn != tracedTurn) {
            tracedTurn = turn;
            val galactica = projection.galactica();
            val space = new TreeMap<String, Integer>();
            for (val ship : galactica.ships()) {
                if (ship.location() != null && ship.location().isSpaceLocation()) {
                    space.merge(ship.location().name().toLowerCase() + " " + ship.type().name().toLowerCase(), 1,
                            Integer::sum);
                }
            }
            trace.add("== turn " + turn + " (p" + projection.turn().currentPlayer() + "): fuel " + galactica.fuel()
                    + ", food " + galactica.food() + ", morale " + galactica.morale() + ", population "
                    + galactica.population() + ", jump " + galactica.jumpPreparation() + ", distance "
                    + projection.distanceTraveled() + "\n   space " + space);
        }
        var check = "";
        if (projection.skillCheck() != null && kind.endsWith("PlayCardsIntoSkillCheckEvent")) {
            val active = projection.skillCheck();
            val hand = projection.players().stream().filter(player -> player.number() == seat).findFirst()
                    .map(player -> player.skillCards().cards()).orElse(List.of());
            val matching = hand == null ? List.<SkillCard>of()
                    : hand.stream().filter(card -> active.colors().contains(card.type().color())).toList();
            check = " [" + active.type() + " difficulty " + active.difficulty() + " " + active.colors() + ", in "
                    + active.cards().count() + ", hand " + (hand == null ? 0 : hand.size()) + ", matching "
                    + matching.size() + " of " + matching.stream().mapToInt(card -> card.value()).sum() + "]";
        }
        trace.add("t" + turn + " " + projection.turn().step() + " p" + seat + " " + side.name().toLowerCase() + " "
                + kind + check + " -> " + answer.policy() + ": " + answer.reason() + " | " + answer.move());
    }

    // the lines said, by "side|kind"
    final Map<String, Integer> lines = new TreeMap<>();
    // what came of them, by "side|what"
    final Map<String, Integer> words = new TreeMap<>();
    // the side of whoever asked for an "Executive Order", by the turn and his seat
    private final Map<String, Side> askers = new HashMap<>();
    // what everyone heard about each check, by its place among the game's checks
    private List<BotMemory.CheckMemory> talked = List.of();

    void said(int seat, Side side, int turn, Line line, String text) {
        lines.merge(side(side) + IN + kind(line), 1, Integer::sum);
        if (line instanceof Line.OrderRequest) {
            askers.put(turn + " " + seat, side);
        }
        if (trace != null) {
            trace.add("t" + turn + " p" + seat + " " + side.name().toLowerCase() + " says: " + text);
        }
    }

    /**
     * What a player said another one is, and what that one is.
     */
    void claimed(Side speaker, boolean cylon, Side named) {
        words.merge(side(speaker) + IN + "claim: a " + (named.cylon() ? "Cylon" : "human") + (cylon ? " accused" : " cleared"),
                1, Integer::sum);
    }

    private static String side(Side side) {
        return side.cylon() ? "cylons" : "humans";
    }

    private static String kind(Line line) {
        val kind = line.getClass().getSimpleName();
        return line instanceof Line.Offer(var card) && !card.playableBeforeSkillCheck() ? kind + " on a roll" : kind;
    }

    // Who got the "Executive Order" he asked for, and what he did with it.
    private void orders(BotMemory memory) {
        for (val order : memory.orders()) {
            val asker = askers.get(order.turn() + " " + order.target());
            if (asker != null) {
                val word = "order: " + (order.promise() == null ? "nothing promised" : order.kept() ? "promise kept"
                        : order.possible() ? "promise broken" : "promise impossible");
                words.merge(side(asker) + IN + word, 1, Integer::sum);
                if (trace != null) {
                    trace.add("t" + order.turn() + " p" + order.target() + " " + word + " " + order.promise());
                }
            }
        }
    }

    void answered(int seat, String kind, Side side, BotAnswer answer, long nanos) {
        answerTime.add(nanos);
        decisions.computeIfAbsent(kind, ignored -> new TreeMap<>())
                .merge(side.name().toLowerCase() + " " + answer.policy(), 1, Integer::sum);
        for (val fallback : answer.fallbacks()) {
            fallbacks.add(new Fallback(players, seed, seat, kind, fallback.policy(), fallback.kind(), fallback.why()));
        }
    }

    // what the bots did with their actions, keyed "side|what": the action, a viper's activation by its kind, or none
    final Map<String, Integer> actions = new TreeMap<>();
    static final String        NO_ACTION = "no action";
    private static final Set<Class<?>> ACTIONS = Set.of(ActionEvent.class, ActivateViperEvent.class,
            ActivateUnmannedViperEvent.class);

    /**
     * What the answer did with an action: an action's decision, the option of one with its answer or staying, or a
     * viper's activation. An option whose decision comes next counts there; the intent's answer was counted with it.
     */
    void acted(Side side, GameProjection projection, BotAnswer answer) {
        if (Bot.INTENT.equals(answer.policy())) {
            return;
        }
        final String what = switch (projection.input()) {
            case GameProjection.Decide decide when ACTIONS.contains(decide.action())
                    && answer.move() instanceof BotMove.Submit(var event) -> action(event);
            case GameProjection.Choose choose when choose.options().stream().anyMatch(option ->
                    LegalAnswers.decisionOf(option) != null && ACTIONS.contains(LegalAnswers.decisionOf(option).action()))
                    && answer.move() instanceof BotMove.Choose(int option, var then) -> {
                val chosen = choose.options().get(option);
                if (then != null) {
                    yield action(then);
                }
                // staying lets an action go; "Command" activating fewer vipers than it may doesn't
                val action = choose.options().stream().anyMatch(each -> LegalAnswers.decisionOf(each) != null
                        && LegalAnswers.decisionOf(each).action() == ActionEvent.class);
                if (chosen instanceof Followup.Single(NoOpEvent ignored)) {
                    yield action ? NO_ACTION : null;
                }
                yield chosen instanceof Followup.Single(Event event) && LegalAnswers.decisionOf(chosen) == null
                        ? action(event) : null;
            }
            case null, default -> null;
        };
        if (what != null) {
            actions.merge((side == Side.HUMAN ? "humans" : "cylons") + IN + what, 1, Integer::sum);
        }
    }

    private static String action(Event event) {
        final ViperActivation activation = switch (event) {
            case ActivateViperEvent viper -> viper.activation();
            case ActivateUnmannedViperEvent viper -> viper.activation();
            default -> null;
        };
        val name = event.getClass().getSimpleName().replace("Event", "");
        if (activation == null) {
            return name;
        }
        return name + ": " + (activation.launchLocation() != null ? "launch"
                : activation.moveLocation() != null ? "move"
                : activation.attackCylonShipId() != null ? "attack"
                : activation.escortCivilianShipId() != null ? "escort" : "none");
    }

    void fallback(int seat, String kind, String what, String why) {
        fallbacks.add(new Fallback(players, seed, seat, kind, "arena", what, why));
    }

    /**
     * A skill check: what it was worth to the humans when its cards were first asked for, and how it went.
     *
     * @param stakes     how much better a pass left the humans than a fail, in resources
     * @param humanCards the cards the humans put in
     * @param needless   those of them that changed nothing: without them it would have passed too, or it failed
     * @param flipped    whether the result would have been another without the hidden Cylons' cards
     */
    record Check(double stakes, SkillCheckResult result, int cards, int humanCards, int needless, boolean flipped) {
    }

    // the rounds of the suspicion readings: 1 to 3, 4 to 6, 7 to 9, 10 on
    static final int ROUNDS_PER_BUCKET = 3;
    static final int BUCKETS           = 4;

    final List<Check>          checks    = new ArrayList<>();
    // by the round bucket: the suspicion of the hidden Cylons added up and how many, then the humans'
    final double[][]           suspicion = new double[BUCKETS][4];
    // each check's stakes by its turn and type, until the game's end says how it went
    private final Map<String, Double>  checkStakes = new LinkedHashMap<>();
    private final Map<Integer, Integer> readAt     = new HashMap<>();

    // What a bot's seat sees, measured against what the arena knows: the stakes of a check its cards are asked for,
    // and once a turn, how suspect a human finds the true hidden Cylons and the humans.
    void observe(int seat, GameEngine engine, GameProjection projection, BotMemory memory, Side side, BotTuning tuning) {
        val turn = projection.turn().number();
        if (projection.skillCheck() != null && projection.input() instanceof GameProjection.Decide decide
                && decide.action() == PlayCardsIntoSkillCheckEvent.class) {
            val type = projection.skillCheck().type();
            checkStakes.computeIfAbsent(turn + " " + type, ignored -> {
                val table = EffectTable.standard();
                return PositionValue.stakes(Position.of(projection), table.effect(EffectKey.check(type, SkillCheckResult.PASS)),
                        table.effect(EffectKey.check(type, SkillCheckResult.FAIL)), tuning.value());
            });
        }
        if (side != Side.HUMAN || Objects.equals(readAt.put(seat, turn), turn)) {
            return;
        }
        val read = Suspicion.of(projection, memory, seat, tuning);
        val bucket = Math.min(BUCKETS - 1, (turn - 1) / players / ROUNDS_PER_BUCKET);
        for (val player : engine.view().players()) {
            if (player.number() == seat || player.isRevealedCylon() || player.character() == null
                    || player.character().type() == CharacterType.CYLON_LEADER) {
                continue;
            }
            val cylon = player.loyaltyCards().cards().stream().anyMatch(LoyaltyCard::isCylon);
            suspicion[bucket][cylon ? 0 : 2] += read.of(player.number());
            suspicion[bucket][cylon ? 1 : 3]++;
        }
    }

    /**
     * A hidden Cylon's reveal, as the journal shows it.
     *
     * @param reason the policy and reason of the bot's answer, its numbers left out; {@code executed} for the reveal an
     *               execution brings, {@code unrecorded} where no bot answered it
     * @param won    the Cylons won in the turn of the reveal
     */
    record Reveal(String reason, LoyaltyCard card, int round, int distance, boolean won) {
    }

    /**
     * A player who held a "You Are a Cylon" card, a Cylon Leader not counted.
     *
     * @param executed revealed at his execution
     * @param brigged  sent to the "Brig" while he held it hidden
     */
    record HiddenCylon(boolean revealed, boolean executed, boolean brigged) {
    }

    private record Revealed(LoyaltyCard card, int turn, int distance, boolean executed) {
    }

    static final String EXECUTED   = "executed";
    static final String UNRECORDED = "unrecorded";
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?%?");

    final List<Reveal>                 reveals      = new ArrayList<>();
    final List<HiddenCylon>            hiddenCylons = new ArrayList<>();
    // the reason of each seat's latest answer that reveals it, until the journal shows whether it did
    private final Map<Integer, String> revealing    = new HashMap<>();

    void revealing(int seat, GameProjection projection, BotAnswer answer) {
        if (Bot.INTENT.equals(answer.policy())) {
            return; // the answer picked with its option, whose reason is kept
        }
        final Event event = switch (answer.move()) {
            case BotMove.Submit(var submitted) -> submitted;
            case BotMove.Choose(var ignored, var then) when then != null -> then;
            case BotMove.Choose(int option, var ignored) when projection.input() instanceof GameProjection.Choose choose
                    && choose.options().get(option) instanceof Followup.Single(var single) -> single;
            default -> null;
        };
        if (event instanceof RevealCylonEvent) {
            revealing.put(seat, answer.policy() + ": " + NUMBER.matcher(answer.reason()).replaceAll("#"));
        }
    }

    // what the game spent (each resource lost, the Skill Cards that left and reached the hands, the Mutiny Cards drawn,
    // the players sent to the "Brig"), keyed "what|the events it happened in" ({@link #cause})
    final Map<String, Integer> losses = new TreeMap<>();
    static final String        IN     = "|";
    // how often each event ran
    final Map<String, Integer> events   = new TreeMap<>();
    // each resource at 0 when the game ended, with the events of the loss that emptied it
    final List<String>         emptied  = new ArrayList<>();
    private final Map<Resource, String> lastLoss = new EnumMap<>(Resource.class);

    // The innermost events a fact was recorded in, the closest first: what cost the resource.
    private static String cause(Map<Integer, JournalEntry.ScopeOpened> scopes, int scopeId) {
        val names = new ArrayList<String>();
        var scope = scopes.get(scopeId);
        while (scope != null && names.size() < CAUSE_DEPTH) {
            val name = scope.event().getClass().getSimpleName().replace("Event", "");
            if (names.isEmpty() || !names.getLast().equals(name)) {
                names.add(name);
            }
            scope = scope.parentId() == scope.scopeId() ? null : scopes.get(scope.parentId());
        }
        return String.join(" < ", names);
    }

    private static final int CAUSE_DEPTH = 3;
    // the events whose causes the report lists beside the resources
    private static final Map<Class<?>, String> COUNTED = Map.of(DrawMutinyCardEvent.class, "Mutiny Cards drawn",
            SendToBrigEvent.class, "Sent to the \"Brig\"");

    // Whether the scope or one it runs in is of the event type.
    private static boolean within(Map<Integer, JournalEntry.ScopeOpened> scopes, int scopeId, Class<?> type) {
        var scope = scopes.get(scopeId);
        while (scope != null) {
            if (type.isInstance(scope.event())) {
                return true;
            }
            scope = scope.parentId() == scope.scopeId() ? null : scopes.get(scope.parentId());
        }
        return false;
    }

    // The journal played again: how each check whose stakes were read went (each card put in by the hand it left, as
    // GameReporter counts them, and whether the hidden Cylons' cards changed the result), and the hidden Cylons' reveals
    // and their time in the "Brig" before them.
    private void replay(GameEngine engine) {
        val scopes = new HashMap<Integer, JournalEntry.ScopeOpened>();
        val recorded = new ArrayList<FactRecorded>();
        for (val entry : engine.journal().entries()) {
            switch (entry) {
                case JournalEntry.ScopeOpened opened -> {
                    scopes.put(opened.scopeId(), opened);
                    events.merge(opened.event().getClass().getSimpleName(), 1, Integer::sum);
                    val counted = COUNTED.get(opened.event().getClass());
                    if (counted != null) {
                        losses.merge(counted + IN + cause(scopes, opened.parentId()), 1, Integer::sum);
                    }
                }
                case FactRecorded fact -> recorded.add(fact);
                default -> {
                }
            }
        }
        if (recorded.isEmpty() || !(recorded.getFirst().fact() instanceof GameFact.GameStarted started)) {
            return;
        }
        val randomness = new Randomness();
        val game = Game.builder(started.playerCount())
                .objective(started.objective())
                .options(started.options())
                .randomness(randomness)
                .die(new Die(randomness))
                .build();
        val played = new ArrayList<PlayedCard>();
        val revealed = new TreeMap<Integer, Revealed>();
        val brigged = new HashSet<Integer>();
        Integer cylonsWon = null;
        PlayerFact.CardsLost leftHand = null;
        int check = -1;
        for (val entry : recorded.subList(1, recorded.size())) {
            val fact = entry.fact();
            val cameFromHand = leftHand;
            leftHand = null;
            switch (fact) {
                case SkillCheckFact.SkillCheckStarted ignored -> {
                    played.clear();
                    check++;
                }
                case PlayerFact.CardsLost lost when lost.pile() == PlayerPile.SKILL -> {
                    leftHand = lost;
                    losses.merge("Skill Cards lost" + IN + cause(scopes, entry.scopeId()), lost.cards().size(),
                            Integer::sum);
                }
                case PlayerFact.CardsGained gained when gained.pile() == PlayerPile.SKILL ->
                        losses.merge("Skill Cards gained" + IN + cause(scopes, entry.scopeId()), gained.cards().size(),
                                Integer::sum);
                case SkillCheckFact.CardsPlaced placed when cameFromHand != null
                        && cameFromHand.cards().equals(placed.cards()) ->
                        placed.cards().forEach(card -> played.add(new PlayedCard(cameFromHand.playerNumber(), card)));
                case SkillCheckFact.ResultDetermined(var result) when game.activeSkillCheck() != null ->
                        settle(game, played, result, check < talked.size() ? talked.get(check) : null);
                case PlayerFact.CharacterMoved(var character, var to) when to == Location.BRIG ->
                        game.players().stream()
                                .filter(player -> player.character() == character && !player.isRevealedCylon()
                                        && player.loyaltyCards().cards().stream().anyMatch(LoyaltyCard::isCylon))
                                .forEach(player -> brigged.add(player.number()));
                case PlayerFact.LoyaltyCardRevealed(int player, var card) when card.isCylon()
                        && !revealed.containsKey(player) ->
                        revealed.put(player, new Revealed(card, game.turn().number(), game.distanceTraveled(),
                                within(scopes, entry.scopeId(), RevealCylonOnExecutionEvent.class)));
                case BoardFact.ResourceDecreased(var resource, int amount) -> {
                    val cause = cause(scopes, entry.scopeId());
                    losses.merge(resource.name().charAt(0) + resource.name().substring(1).toLowerCase() + " lost" + IN
                            + cause, amount, Integer::sum);
                    lastLoss.put(resource, cause);
                }
                case GameFact.GameEnded(var winner, var ignored) when winner == Team.CYLONS ->
                        cylonsWon = game.turn().number();
                default -> {
                }
            }
            FactApplier.apply(game, fact);
        }
        val galactica = game.boards().galactica();
        for (val resource : Resource.values()) {
            val level = switch (resource) {
                case FUEL -> galactica.fuel();
                case FOOD -> galactica.food();
                case MORALE -> galactica.morale();
                case POPULATION -> galactica.population();
            };
            if (level <= 0) {
                emptied.add(resource + " " + lastLoss.getOrDefault(resource, UNRECORDED));
            }
        }
        for (val entry : revealed.entrySet()) {
            val reveal = entry.getValue();
            val reason = reveal.executed() ? EXECUTED : revealing.getOrDefault(entry.getKey(), UNRECORDED);
            reveals.add(new Reveal(reason, reveal.card(), (reveal.turn() - 1) / players + 1, reveal.distance(),
                    cylonsWon != null && cylonsWon == reveal.turn()));
        }
        for (val player : game.players()) {
            val cylon = player.loyaltyCards().cards().stream().anyMatch(LoyaltyCard::isCylon)
                    || player.loyaltyCards().revealedCards().stream().anyMatch(LoyaltyCard::isCylon);
            if (cylon) {
                val reveal = revealed.get(player.number());
                hiddenCylons.add(new HiddenCylon(reveal != null, reveal != null && reveal.executed(),
                        brigged.contains(player.number())));
            }
        }
    }

    private void settle(Game game, List<PlayedCard> played, SkillCheckResult result, BotMemory.CheckMemory talk) {
        val active = game.activeSkillCheck();
        val stakes = checkStakes.get(game.turn().number() + " " + active.type());
        if (stakes == null || active.totalStrength() == null) {
            return;
        }
        int cylonStrength = 0;
        boolean cylonCards = false;
        val human = new ArrayList<Integer>();
        for (val card : played) {
            val player = game.player(card.playerNumber());
            if (player.isRevealedCylon()) {
                continue;
            }
            if (hiddenCylon(player)) {
                cylonStrength += adds(game, card.skillCard());
                cylonCards = true;
            } else {
                human.add(adds(game, card.skillCard()));
            }
        }
        val without = DetermineSkillCheckResultEventProcessor.result(game, active.totalStrength() - cylonStrength, true);
        int needless = human.size();
        if (result != SkillCheckResult.FAIL) {
            // the cards that could have stayed in the hands, the weakest first
            needless = 0;
            int strength = active.totalStrength();
            for (val card : human.stream().sorted().toList()) {
                if (DetermineSkillCheckResultEventProcessor.result(game, strength - card, true) == result) {
                    strength -= card;
                    needless++;
                }
            }
        }
        checks.add(new Check(stakes, result, played.size(), human.size(), needless, cylonCards && without != result));
        if (trace != null) {
            trace.add("check t" + game.turn().number() + " " + active.type() + ": " + result + ", strength "
                    + active.totalStrength() + " of " + DetermineSkillCheckResultEventProcessor.difficulty(game, true)
                    + ", stakes " + String.format(Locale.ROOT, "%.1f", stakes) + ", "
                    + played.stream().map(card -> "p" + card.playerNumber() + " " + adds(game, card.skillCard()))
                    .collect(Collectors.joining(", ")));
        }
        if (talk != null) {
            words(game, played, result, talk);
        }
    }

    // what the card adds to the check, less than 0 for one against it
    private static int adds(Game game, SkillCard card) {
        val active = game.activeSkillCheck();
        val strength = active.strength(card);
        return active.pileOf(card, game.oneStrengthCountsPositive()) == SkillCheckPile.MATCHING ? strength : -strength;
    }

    private static boolean hiddenCylon(Player player) {
        return !player.isRevealedCylon() && player.loyaltyCards().cards().stream().anyMatch(LoyaltyCard::isCylon);
    }

    // Whether what was said about the check was kept, by the cards that went in and the sides of who spoke.
    private void words(Game game, List<PlayedCard> played, SkillCheckResult result, BotMemory.CheckMemory talk) {
        val outcome = result == SkillCheckResult.PASS ? "passed" : result == SkillCheckResult.PARTIAL_PASS ? "partly passed"
                : "failed";
        boolean alone = false;
        for (val said : talk.solos()) {
            if (said.line() instanceof Line.Solo(var card) && card != null && !talk.playedBefore(card)) {
                word(game, said.player(), "solo: its card didn't come");
                continue;
            }
            if (alone) {
                word(game, said.player(), "solo: another one's stands");
                continue;
            }
            alone = true;
            val strength = played.stream().filter(card -> card.playerNumber() == said.player())
                    .mapToInt(card -> adds(game, card.skillCard())).sum();
            word(game, said.player(), "solo: "
                    + (strength >= DetermineSkillCheckResultEventProcessor.difficulty(game, true) ? "its cards there, " : "short, ") + outcome);
        }
        for (val player : game.players()) {
            val pledge = talk.pledge(player.number());
            if (pledge != null) {
                val missing = pledge.missing(played.stream().filter(card -> card.playerNumber() == player.number()
                        && adds(game, card.skillCard()) > 0).map(PlayedCard::skillCard).toList());
                word(game, player.number(), "pledge: " + (missing == 0 ? "kept, " : "cards missing, ") + outcome);
            }
            val playing = talk.playing(player.number());
            if (playing != null) {
                val missing = playing.missing(played.stream().filter(card -> card.playerNumber() == player.number()
                        && (card.skillCard().value() == 0 || adds(game, card.skillCard()) > 0))
                        .map(PlayedCard::skillCard).toList());
                word(game, player.number(), "playing: " + (missing == 0 ? "true, " : "false, ") + outcome);
            }
        }
    }

    private void word(Game game, int player, String what) {
        words.merge((game.player(player).isRevealedCylon() || hiddenCylon(game.player(player)) ? "cylons" : "humans")
                + IN + what, 1, Integer::sum);
    }

    // how the game stood when it stopped, for a single game's printout
    String endState = "";

    /**
     * @param memory of any seat: every seat hears every line
     */
    void end(GameEngine engine, BotMemory memory) {
        talked = memory.checks();
        orders(memory);
        val view = engine.view();
        val state = new StringBuilder("fuel " + view.boards().galactica().fuel() + ", food "
                + view.boards().galactica().food() + ", morale " + view.boards().galactica().morale() + ", population "
                + view.boards().galactica().population() + ", jump track " + view.boards().galactica().jumpPreparation());
        for (val player : view.players()) {
            state.append("\n    p").append(player.number()).append(" ").append(player.character()).append(" at ")
                    .append(player.character() == null ? null : view.locate(player.character()).orElse(null))
                    .append(player.isRevealedCylon() ? ", revealed Cylon" : player.isHuman() ? ", human" : ", Cylon")
                    .append(", ").append(player.loyaltyCards().cards()).append(", ")
                    .append(player.skillCards().size()).append(" Skill Cards");
        }
        endState = state.toString();
        turns = view.turn().number();
        distance = view.distanceTraveled();
        winner = view.outcome().orElse(null);
        report = GameReport.of(engine.journal().entries()).orElse(null);
        replay(engine);
        brigStall = winner == null && view.players().stream()
                .filter(PlayerView::isHuman)
                .allMatch(player -> view.locate(player.character()).filter(Location.BRIG::equals).isPresent());
    }
}
