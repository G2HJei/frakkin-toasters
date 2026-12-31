package xyz.zlatanov.frakkintoasters.bot;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotAnswer.Fallback;
import xyz.zlatanov.frakkintoasters.bot.policy.AbilityPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.AccusePolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.AnswerTalk;
import xyz.zlatanov.frakkintoasters.bot.policy.CardsPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.CheckTalk;
import xyz.zlatanov.frakkintoasters.bot.policy.IonianPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.CombatPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.CrisisPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.DefaultPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.InterruptPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.JumpPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.LoyaltyTalk;
import xyz.zlatanov.frakkintoasters.bot.policy.MotivePolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.NewCapricaPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.OrderTalk;
import xyz.zlatanov.frakkintoasters.bot.policy.Policy;
import xyz.zlatanov.frakkintoasters.bot.policy.Policy.Proposal;
import xyz.zlatanov.frakkintoasters.bot.policy.RevealPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.RevealedCylonPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.RollTalk;
import xyz.zlatanov.frakkintoasters.bot.policy.SetupPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.SkillCheckPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.TargetPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.TradePolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.TurnPolicy;
import xyz.zlatanov.frakkintoasters.bot.talk.Cue;
import xyz.zlatanov.frakkintoasters.bot.talk.Line;
import xyz.zlatanov.frakkintoasters.bot.talk.TalkRound;
import xyz.zlatanov.frakkintoasters.bot.talk.Talker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * A bot answers from what its seat knows ({@link BotInput}) with one of the answers its projection lists. Every policy
 * scores the answers it would give from 0 to 100, and the bot draws one of the three highest, each as likely as its
 * share of their scores: the same draw for the same position ({@link #random}). It takes the answer at
 * {@link Policy#MUST}, or the action it moved for among the three, without a draw. It never throws: a policy that throws
 * or answers something unlisted is left out, the default policy answers where nothing scored, and the first listed
 * answer where that fails, each fallback reported in the answer.
 */
public final class Bot {

    // the policy of an answer picked earlier with the option that asked it
    public static final String  INTENT        = "intent";
    // an answer the tuning's slips left to the default policy
    public static final String  SLIP          = "slip";
    private static final String FIRST         = "first";
    private static final String THREW         = "THREW";
    private static final String NOT_LISTED    = "NOT_LISTED";
    private static final String NOTHING_FOUND = "NOTHING";
    // the answers drawn from: the highest scores
    private static final int    TOP           = 3;

    private final List<Policy> policies;
    private final Policy       fallback = new DefaultPolicy();
    private final List<Talker> talkers;

    private Bot(List<Policy> policies, List<Talker> talkers) {
        this.policies = List.copyOf(policies);
        this.talkers = List.copyOf(talkers);
    }

    /**
     * The bot with every policy, which the presets tune.
     */
    public static Bot standard() {
        return new Bot(List.of(new MotivePolicy(), new SkillCheckPolicy(), new CrisisPolicy(), new InterruptPolicy(),
                new TargetPolicy(), new NewCapricaPolicy(), new AccusePolicy(), new RevealPolicy(),
                new RevealedCylonPolicy(), new CardsPolicy(), new SetupPolicy(), new CombatPolicy(), new JumpPolicy(),
                new AbilityPolicy(), new IonianPolicy(), new TradePolicy(), new TurnPolicy()),
                List.of(new AnswerTalk(), new CheckTalk(), new OrderTalk(), new RollTalk(), new LoyaltyTalk()));
    }

    /**
     * The default policy alone, for the arena's measure of the others.
     */
    public static Bot plain() {
        return new Bot(List.of(), List.of());
    }

    public static Bot of(Policy... policies) {
        return new Bot(List.of(policies), List.of());
    }

    public static Bot of(Talker... talkers) {
        return new Bot(List.of(), List.of(talkers));
    }

    /**
     * The bot's own randomness, the same for the same position: never the game's, whose draws a bot would shift.
     *
     * @param game     the game's id or seed
     * @param sequence the journal's played size
     */
    public static Random random(long game, int seat, int sequence) {
        var mixed = game * 0x9E3779B97F4A7C15L + seat * 0xC2B2AE3D27D4EB4FL + sequence * 0x165667B19E3779F9L;
        mixed ^= mixed >>> 31;
        return new Random(mixed);
    }

    /**
     * The randomness of what a bot says, apart from that of its answers: a game without talk plays as it did.
     */
    public static Random talkRandom(long game, int seat, int sequence) {
        return random(~game, seat, sequence);
    }

    /**
     * What the seat says on the cue (agents/bots.md, "Talk"): the first line one of its talkers has. It throws what a
     * talker throws; whoever holds the round goes on without the line.
     *
     * @param input its randomness is {@link #talkRandom}
     */
    public Optional<Line> say(BotInput input, Cue cue) {
        val situation = Situation.of(input);
        return talkers.stream().flatMap(talker -> talker.say(situation, cue).stream()).findFirst();
    }

    /**
     * What the seat says right before it makes the move ({@link #answer}), if anybody listens to it.
     *
     * @param input its randomness is {@link #talkRandom}
     */
    public Optional<Line> say(BotInput input, BotMove move) {
        val situation = Situation.of(input);
        return TalkRound.speakers(situation.projection(), List.of(situation.seat())).isEmpty() ? Optional.empty()
                : talkers.stream().flatMap(talker -> talker.say(situation, move).stream()).findFirst();
    }

    public BotAnswer answer(BotInput input) {
        final Situation situation;
        try {
            situation = Situation.of(input);
        } catch (RuntimeException thrown) {
            return new BotAnswer(new BotMove.Wait(), "unreadable projection", FIRST,
                    List.of(new Fallback("situation", THREW, String.valueOf(thrown))));
        }
        val fallbacks = new ArrayList<Fallback>();
        val intended = intent(situation);
        if (intended.isPresent()) {
            return new BotAnswer(intended.get(), "as intended", INTENT, List.of());
        }
        val slips = situation.tuning().slips();
        if (slips > 0 && (situation.decide() != null || situation.choose() != null) && !gaveItsWord(situation)
                && situation.random().nextDouble() < slips) {
            val slip = propose(fallback, situation, fallbacks);
            if (!slip.isEmpty()) {
                return answer(situation, slip.getFirst(), SLIP, fallbacks);
            }
        }
        val drawn = draw(situation, scored(situation, fallbacks));
        if (drawn.isPresent()) {
            return answer(situation, drawn.get().proposal(), drawn.get().policy(), fallbacks);
        }
        val proposal = propose(fallback, situation, fallbacks);
        if (!proposal.isEmpty()) {
            return answer(situation, proposal.getFirst(), fallback.name(), fallbacks);
        }
        if (!fallbacks.stream().map(Fallback::policy).toList().contains(fallback.name())) {
            fallbacks.add(new Fallback(fallback.name(), NOTHING_FOUND, "no proposal"));
        }
        val first = DefaultPolicy.firstListed(situation)
                .orElse(new Proposal(new BotMove.Wait(), "no answer listed", 0));
        return answer(situation, first, FIRST, fallbacks);
    }

    private BotAnswer answer(Situation situation, Proposal proposal, String policy, List<Fallback> fallbacks) {
        switch (proposal.move()) {
            case BotMove.Choose(var ignored, var then) -> situation.memory().intent(then);
            case BotMove.Submit ignored -> situation.memory().intent(null);
            default -> {
            }
        }
        return new BotAnswer(proposal.move(), proposal.reason(), policy, fallbacks);
    }

    // Whether the others count on what it does now: a bot that slips keeps its word all the same.
    private static boolean gaveItsWord(Situation situation) {
        val memory = situation.memory();
        val seat = situation.seat();
        return memory.check() != null && memory.check().lines().stream().anyMatch(heard -> heard.player() == seat)
                || memory.order() != null && memory.order().target() == seat && memory.order().promise() != null
                || memory.rollAsk() != null && memory.rollAsk().offered().contains(seat);
    }

    private record Candidate(String policy, Proposal proposal) {
    }

    // Every policy's proposals above 0, the highest first, a move that several propose once.
    private List<Candidate> scored(Situation situation, List<Fallback> fallbacks) {
        val candidates = new LinkedHashMap<BotMove, Candidate>();
        for (val policy : policies) {
            for (val proposal : propose(policy, situation, fallbacks)) {
                if (proposal.score() > 0) {
                    candidates.merge(proposal.move(), new Candidate(policy.name(), proposal), Bot::higher);
                }
            }
        }
        return candidates.values().stream()
                .sorted(Comparator.comparingInt((Candidate each) -> -each.proposal().score()))
                .toList();
    }

    private static Candidate higher(Candidate one, Candidate other) {
        val best = other.proposal().score() > one.proposal().score() ? other : one;
        val planned = one.proposal().planned() || other.proposal().planned();
        return new Candidate(best.policy(), new Proposal(best.proposal().move(), best.proposal().reason(),
                best.proposal().score(), planned));
    }

    // One of the highest: one that has to be played, the action the seat moved for, or by chance in proportion to the
    // scores.
    private static Optional<Candidate> draw(Situation situation, List<Candidate> scored) {
        if (scored.isEmpty() || scored.getFirst().proposal().score() >= Policy.MUST) {
            return scored.stream().findFirst();
        }
        val top = scored.subList(0, Math.min(TOP, scored.size()));
        val planned = top.stream().filter(each -> each.proposal().planned()).findFirst();
        if (planned.isPresent()) {
            return planned;
        }
        var at = situation.random().nextInt(top.stream().mapToInt(each -> each.proposal().score()).sum());
        for (val each : top) {
            at -= each.proposal().score();
            if (at < 0) {
                return Optional.of(each);
            }
        }
        throw new IllegalStateException("A draw past the scores");
    }

    // The proposals that are listed: what failed is noted.
    private static List<Proposal> propose(Policy policy, Situation situation, List<Fallback> fallbacks) {
        val listed = new ArrayList<Proposal>();
        try {
            for (val proposal : policy.propose(situation)) {
                if (listed(situation, proposal.move())) {
                    listed.add(proposal);
                } else {
                    fallbacks.add(new Fallback(policy.name(), NOT_LISTED, String.valueOf(proposal.move())));
                }
            }
        } catch (RuntimeException | StackOverflowError thrown) {
            fallbacks.add(new Fallback(policy.name(), THREW, String.valueOf(thrown)));
        }
        return listed;
    }

    // The answer picked with the option that asked this decision, as long as it is still listed.
    private static Optional<BotMove> intent(Situation situation) {
        val intent = situation.memory().intent();
        if (!situation.asked() || !situation.anytime().isEmpty()) {
            return Optional.empty(); // it waits for the decision
        }
        situation.memory().intent(null);
        if (intent == null || situation.decide() == null || !situation.decide().answers().covers(intent)) {
            return Optional.empty();
        }
        return Optional.of(new BotMove.Submit(intent));
    }

    /**
     * Whether a move is one of the answers the seat's projection lists now.
     */
    public static boolean listed(Situation situation, BotMove move) {
        return switch (move) {
            case BotMove.Submit(var event) -> situation.decide() != null && situation.decide().answers().covers(event);
            case BotMove.Choose(int option, var then) -> situation.choose() != null
                    && option >= 0 && option < situation.choose().options().size()
                    && !situation.dead(option)
                    && (then == null || situation.optionAnswers(option).map(answers -> answers.covers(then)).orElse(false));
            case BotMove.Anytime(var event) -> situation.anytime().covers(event);
            case BotMove.Wait() -> !situation.asked();
        };
    }
}
