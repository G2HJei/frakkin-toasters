package xyz.zlatanov.frakkintoasters.bot;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealMotiveCardEvent;
import xyz.zlatanov.frakkintoasters.projection.GameProjection;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Choose;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.Decide;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.OptionAnswers;
import xyz.zlatanov.frakkintoasters.projection.GameProjection.PlayerProjection;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.Optional;
import java.util.Random;

/**
 * A pause as a policy sees it: what the seat is asked, if anything, and what it may do without being asked.
 *
 * @param decide  the decision the seat answers now, {@code null} without one
 * @param choose  the choice the seat makes now, {@code null} without one
 * @param anytime what the seat may do at any pause, {@code NONE} when nothing
 */
public record Situation(BotInput input, int seat, Side side, Decide decide, Choose choose, LegalAnswers anytime) {

    public static Situation of(BotInput input) {
        val seat = input.seat();
        val projection = input.projection();
        val decide = projection.input() instanceof Decide asked && asked.player() == seat ? asked : null;
        val choose = projection.input() instanceof Choose asked && asked.player() == seat ? asked : null;
        val anytime = projection.anytime().stream()
                .filter(answers -> answers.player() == seat)
                .map(GameProjection.AnytimeAnswers::answers)
                .findFirst()
                .map(Situation::motiveCards)
                .orElse(LegalAnswers.NONE);
        return new Situation(input, seat, Side.of(projection, seat), decide, choose, anytime);
    }

    // A Motive Card is the only thing a player does without being asked; a test's own anytime events don't count.
    private static LegalAnswers motiveCards(LegalAnswers answers) {
        return new LegalAnswers(
                answers.events().stream().filter(RevealMotiveCardEvent.class::isInstance).toList(),
                answers.shapes().stream().filter(shape -> shape.example() instanceof RevealMotiveCardEvent).toList());
    }

    /**
     * The side the seat plays for: a Cylon Leader plays his Motive Cards' team ({@link Side#leaderTeam}) as a human or
     * as a revealed Cylon, since everyone knows what he is.
     */
    public Side playing() {
        if (side != Side.CYLON_LEADER) {
            return side;
        }
        return Side.leaderTeam(me()) == Team.HUMANS ? Side.HUMAN : Side.REVEALED_CYLON;
    }

    public boolean asked() {
        return decide != null || choose != null;
    }

    public GameProjection projection() {
        return input.projection();
    }

    public BotMemory memory() {
        return input.memory();
    }

    public BotTuning tuning() {
        return input.tuning();
    }

    public Random random() {
        return input.random();
    }

    public PlayerProjection me() {
        return player(seat);
    }

    /**
     * Whether a card of the type is in the seat's hand.
     */
    public boolean holds(SkillCardType type) {
        val hand = me().skillCards().cards();
        return hand != null && hand.stream().anyMatch(card -> card.type() == type);
    }

    public PlayerProjection player(int number) {
        return projection().players().stream()
                .filter(player -> player.number() == number)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No player " + number));
    }

    /**
     * The answers of the decision the option asks the seat at once, empty when it asks none.
     */
    public Optional<LegalAnswers> optionAnswers(int option) {
        return choose == null ? Optional.empty() : choose.answers().stream()
                .filter(answers -> answers.option() == option)
                .map(OptionAnswers::answers)
                .findFirst();
    }

    /**
     * An option whose decision has no answer: choosing it would leave the seat without one.
     */
    public boolean dead(int option) {
        return optionAnswers(option).map(LegalAnswers::isEmpty).orElse(false);
    }
}
