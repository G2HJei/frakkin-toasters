package xyz.zlatanov.frakkintoasters.bot;

import lombok.val;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.answer.Pick;
import xyz.zlatanov.frakkintoasters.engine.answer.ShapedAnswer;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;

/**
 * The listed answers as a bot reads and fills them. Nothing here judges an answer: {@link LegalAnswers#covers} does.
 */
public final class Answers {

    private Answers() {
    }

    /**
     * A random class among those that answer, then a random answer of it, as the fuzzer's {@code AnswerFinder} picks; a
     * shape filled with its cheapest elements, or its example where they don't fit.
     *
     * @return {@code null} without answers
     */
    public static Event random(LegalAnswers answers, Random random) {
        val byClass = new TreeMap<String, List<Object>>();
        answers.events().forEach(event -> byClass.computeIfAbsent(event.getClass().getName(), key -> new ArrayList<>())
                .add(event));
        answers.shapes().forEach(shape -> byClass.computeIfAbsent(shape.example().getClass().getName(),
                key -> new ArrayList<>()).add(shape));
        if (byClass.isEmpty()) {
            return null;
        }
        val ofClass = new ArrayList<>(byClass.values()).get(random.nextInt(byClass.size()));
        val choice = ofClass.get(random.nextInt(ofClass.size()));
        if (choice instanceof Event event) {
            return event;
        }
        val shape = (ShapedAnswer) choice;
        val pick = shape.pick();
        if (pick instanceof Pick.ShipPick) {
            // Each ship of the pick goes into some answer of its sizes, not each set of them: only the example is sure
            // to be legal.
            return shape.example();
        }
        if (shape.example() instanceof PlayCardsBeforeSkillCheckEvent) {
            // One Reckless or "Restore Order" card at most (rule 10.4.4), which the pick doesn't say.
            return shape.example();
        }
        val most = Math.min(pick.max(), pick.elements().size());
        val size = most <= pick.min() ? pick.min() : pick.min() + random.nextInt(most - pick.min() + 1);
        return fillOrExample(answers, shape, cheapest(pick, size));
    }

    /**
     * The first answer listed: a shape's example, which is always legal.
     *
     * @return {@code null} without answers
     */
    public static Event first(LegalAnswers answers) {
        if (!answers.events().isEmpty()) {
            return answers.events().getFirst();
        }
        return answers.shapes().isEmpty() ? null : answers.shapes().getFirst().example();
    }

    /**
     * The shape filled with the elements at these positions, when the answers cover it, otherwise its example.
     */
    public static Event fillOrExample(LegalAnswers answers, ShapedAnswer shape, List<Integer> positions) {
        val filled = positions == null ? null : shape.fill(positions);
        return filled != null && answers.covers(filled) ? filled : shape.example();
    }

    /**
     * The positions of the {@code size} cheapest elements, the weakest Skill Cards first, in their order; where the
     * cards have to add up to a strength ("Selfish"), the strongest first until they do.
     *
     * @return {@code null} when no such positions fit the pick
     */
    public static List<Integer> cheapest(Pick pick, int size) {
        return cheapest(pick, size, Answers::strength);
    }

    /**
     * The same, the Skill Cards of a pick without a strength to reach by the strength given: the one a discard counts
     * them at.
     */
    public static List<Integer> cheapest(Pick pick, int size, ToIntFunction<SkillCard> strengthOf) {
        val elements = pick.elements();
        if (size > elements.size()) {
            return null;
        }
        val positions = new ArrayList<>(IntStream.range(0, elements.size()).boxed().toList());
        if (pick instanceof Pick.SkillCardPick cards && cards.minStrength() > 0) {
            positions.sort(Comparator.comparingInt((Integer at) -> -cards.cards().get(at).value()));
            val chosen = new ArrayList<Integer>();
            var strength = 0;
            for (val at : positions) {
                if (chosen.size() >= size && strength >= cards.minStrength()) {
                    break;
                }
                chosen.add(at);
                strength += cards.cards().get(at).value();
            }
            return strength >= cards.minStrength() && chosen.size() <= pick.max() ? sorted(chosen) : null;
        }
        if (pick instanceof Pick.SkillCardPick cards) {
            positions.sort(Comparator.comparingInt((Integer at) -> strengthOf.applyAsInt(cards.cards().get(at))));
        }
        return sorted(new ArrayList<>(positions.subList(0, size)));
    }

    private static List<Integer> sorted(List<Integer> positions) {
        positions.sort(Comparator.naturalOrder());
        return positions;
    }

    private static int strength(SkillCard card) {
        return card.value();
    }

    /**
     * The options in an order that doesn't change between runs: a set of followups iterates by identity hashes.
     */
    public static List<Integer> stableOrder(List<Followup> options) {
        return IntStream.range(0, options.size()).boxed()
                .sorted(Comparator.comparing((Integer at) -> options.get(at).toString()).thenComparing(at -> at))
                .toList();
    }
}
