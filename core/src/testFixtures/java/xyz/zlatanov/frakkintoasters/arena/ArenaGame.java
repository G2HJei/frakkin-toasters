package xyz.zlatanov.frakkintoasters.arena;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotAnswer;
import xyz.zlatanov.frakkintoasters.bot.BotMemory;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.eval.EffectKey;
import xyz.zlatanov.frakkintoasters.bot.eval.EffectTable;
import xyz.zlatanov.frakkintoasters.bot.eval.Position;
import xyz.zlatanov.frakkintoasters.bot.eval.PositionValue;
import xyz.zlatanov.frakkintoasters.bot.eval.Suspicion;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.journal.FactApplier;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.FactRecorded;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.event.skillcheck.DetermineSkillCheckResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameReport;
import xyz.zlatanov.frakkintoasters.state.Die;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.character.CharacterType;
import xyz.zlatanov.frakkintoasters.state.skill.PlayedCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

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

    void answered(int seat, String kind, Side side, BotAnswer answer, long nanos) {
        answerTime.add(nanos);
        decisions.computeIfAbsent(kind, ignored -> new TreeMap<>())
                .merge(side.name().toLowerCase() + " " + answer.policy(), 1, Integer::sum);
        for (val fallback : answer.fallbacks()) {
            fallbacks.add(new Fallback(players, seed, seat, kind, fallback.policy(), fallback.kind(), fallback.why()));
        }
    }

    void fallback(int seat, String kind, String what, String why) {
        fallbacks.add(new Fallback(players, seed, seat, kind, "arena", what, why));
    }

    /**
     * A skill check: what it was worth to the humans when its cards were first asked for, and how it went.
     *
     * @param stakes  how much better a pass left the humans than a fail, in resources
     * @param flipped whether the result would have been another without the hidden Cylons' cards
     */
    record Check(double stakes, SkillCheckResult result, int cards, boolean flipped) {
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

    // How each check whose stakes were read went, the journal played again: each card put in by the hand it left (as
    // GameReporter counts them), and whether the hidden Cylons' cards changed the result.
    private void settleChecks(GameEngine engine) {
        val facts = engine.journal().entries().stream()
                .filter(FactRecorded.class::isInstance)
                .map(entry -> ((FactRecorded) entry).fact())
                .toList();
        if (facts.isEmpty() || !(facts.getFirst() instanceof GameFact.GameStarted started)) {
            return;
        }
        val randomness = new Randomness();
        val game = Game.builder(started.playerCount())
                .objective(started.objective())
                .randomness(randomness)
                .die(new Die(randomness))
                .build();
        val played = new ArrayList<PlayedCard>();
        PlayerFact.CardsLost leftHand = null;
        for (val fact : facts.subList(1, facts.size())) {
            val cameFromHand = leftHand;
            leftHand = null;
            switch (fact) {
                case SkillCheckFact.SkillCheckStarted ignored -> played.clear();
                case PlayerFact.CardsLost lost when lost.pile() == PlayerPile.SKILL -> leftHand = lost;
                case SkillCheckFact.CardsPlaced placed when cameFromHand != null
                        && cameFromHand.cards().equals(placed.cards()) ->
                        placed.cards().forEach(card -> played.add(new PlayedCard(cameFromHand.playerNumber(), card)));
                case SkillCheckFact.ResultDetermined(var result) when game.activeSkillCheck() != null ->
                        settle(game, played, result);
                default -> {
                }
            }
            FactApplier.apply(game, fact);
        }
    }

    private void settle(Game game, List<PlayedCard> played, SkillCheckResult result) {
        val active = game.activeSkillCheck();
        val stakes = checkStakes.get(game.turn().number() + " " + active.type());
        if (stakes == null || active.totalStrength() == null) {
            return;
        }
        int cylonStrength = 0;
        boolean cylonCards = false;
        for (val card : played) {
            val player = game.player(card.playerNumber());
            if (!player.isRevealedCylon() && player.loyaltyCards().cards().stream().anyMatch(LoyaltyCard::isCylon)) {
                cylonStrength += active.strength(card.skillCard());
                cylonCards = true;
            }
        }
        val without = DetermineSkillCheckResultEventProcessor.result(game, active.totalStrength() - cylonStrength, true);
        checks.add(new Check(stakes, result, played.size(), cylonCards && without != result));
    }

    // how the game stood when it stopped, for a single game's printout
    String endState = "";

    void end(GameEngine engine) {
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
        settleChecks(engine);
        brigStall = winner == null && view.players().stream()
                .filter(PlayerView::isHuman)
                .allMatch(player -> view.locate(player.character()).filter(Location.BRIG::equals).isPresent());
    }
}
