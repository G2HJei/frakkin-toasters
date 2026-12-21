package xyz.zlatanov.frakkintoasters.bot;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.BotAnswer.Fallback;
import xyz.zlatanov.frakkintoasters.bot.policy.AbilityPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.AccusePolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.CardsPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.IonianPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.CombatPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.CrisisPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.DefaultPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.InterruptPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.JumpPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.MotivePolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.NewCapricaPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.Policy;
import xyz.zlatanov.frakkintoasters.bot.policy.Policy.Proposal;
import xyz.zlatanov.frakkintoasters.bot.policy.RevealPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.RevealedCylonPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.SetupPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.SkillCheckPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.TargetPolicy;
import xyz.zlatanov.frakkintoasters.bot.policy.TurnPolicy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * A bot answers from what its seat knows ({@link BotInput}) with one of the answers its projection lists. It never
 * throws: a policy that throws or answers something unlisted falls back to the default policy, and that to the first
 * listed answer, each fallback reported in the answer.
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

    private final List<Policy> policies;
    private final Policy       fallback = new DefaultPolicy();

    private Bot(List<Policy> policies) {
        this.policies = List.copyOf(policies);
    }

    /**
     * The bot with every policy, which the presets tune.
     */
    public static Bot standard() {
        return new Bot(List.of(new MotivePolicy(), new SkillCheckPolicy(), new CrisisPolicy(), new InterruptPolicy(),
                new TargetPolicy(), new NewCapricaPolicy(), new AccusePolicy(), new RevealPolicy(),
                new RevealedCylonPolicy(), new CardsPolicy(), new SetupPolicy(), new CombatPolicy(), new JumpPolicy(),
                new AbilityPolicy(), new IonianPolicy(), new TurnPolicy()));
    }

    /**
     * The default policy alone, for the arena's measure of the others.
     */
    public static Bot plain() {
        return new Bot(List.of());
    }

    public static Bot of(Policy... policies) {
        return new Bot(List.of(policies));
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
        if (slips > 0 && (situation.decide() != null || situation.choose() != null)
                && situation.random().nextDouble() < slips) {
            val slip = propose(fallback, situation, fallbacks);
            if (slip.isPresent()) {
                return answer(situation, slip.get(), SLIP, fallbacks);
            }
        }
        for (val policy : policies) {
            val proposal = propose(policy, situation, fallbacks);
            if (proposal.isPresent()) {
                return answer(situation, proposal.get(), policy.name(), fallbacks);
            }
        }
        val proposal = propose(fallback, situation, fallbacks);
        if (proposal.isPresent()) {
            return answer(situation, proposal.get(), fallback.name(), fallbacks);
        }
        if (!fallbacks.stream().map(Fallback::policy).toList().contains(fallback.name())) {
            fallbacks.add(new Fallback(fallback.name(), NOTHING_FOUND, "no proposal"));
        }
        val first = DefaultPolicy.firstListed(situation)
                .orElse(new Proposal(new BotMove.Wait(), "no answer listed"));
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

    // A proposal that is listed, or none: what failed is noted.
    private static Optional<Proposal> propose(Policy policy, Situation situation, List<Fallback> fallbacks) {
        try {
            val proposal = policy.propose(situation);
            if (proposal.isEmpty()) {
                return proposal;
            }
            if (listed(situation, proposal.get().move())) {
                return proposal;
            }
            fallbacks.add(new Fallback(policy.name(), NOT_LISTED, String.valueOf(proposal.get().move())));
        } catch (RuntimeException | StackOverflowError thrown) {
            fallbacks.add(new Fallback(policy.name(), THREW, String.valueOf(thrown)));
        }
        return Optional.empty();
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
