package xyz.zlatanov.frakkintoasters.state;

import lombok.val;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.view.DieRollView;

import java.util.ArrayList;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.BEST_OF_THE_BEST;

/**
 * One die roll, from the window before it to its result. The cards played on it survive a reroll, e.g. the +2 of a
 * "Strategic Planning" card (rule A2.1.1.10).
 */
public class DieRoll implements DieRollView {

    static final int LOWEST  = 1;
    static final int HIGHEST = 8;

    private final RollFor                rollFor;
    private       int                    roller;
    private       Integer                value;
    private final List<SkillCardType>    cards     = new ArrayList<>();
    private       int                    modifier;
    private final List<CharacterAbility> abilities = new ArrayList<>();
    private       boolean                replaced;
    private       boolean                fixed;

    // a journal from before the rolls were labeled starts them without one
    public DieRoll(RollFor rollFor, int roller) {
        this.rollFor = rollFor == null ? RollFor.OTHER : rollFor;
        this.roller = roller;
    }

    @Override
    public int roller() {
        return roller;
    }

    @Override
    public RollKind kind() {
        return rollFor.kind();
    }

    @Override
    public RollSource source() {
        return rollFor.source();
    }

    @Override
    public List<Integer> steps() {
        // "Best of the Best": the result is the number of raiders destroyed, so every result counts
        return cards.contains(BEST_OF_THE_BEST) ? null : rollFor.steps();
    }

    @Override
    public Integer value() {
        return value;
    }

    @Override
    public List<SkillCardType> cards() {
        return List.copyOf(cards);
    }

    @Override
    public int modifier() {
        return modifier;
    }

    @Override
    public List<CharacterAbility> abilities() {
        return List.copyOf(abilities);
    }

    @Override
    public boolean replaced() {
        return replaced;
    }

    @Override
    public boolean fixed() {
        return fixed;
    }

    @Override
    public int result() {
        if (value == null) {
            throw new FrakCallTheAdmiralException("The die wasn't rolled yet");
        }
        if (fixed) {
            return value; // "Longshot" or "Hotshot": nothing modifies the face (rule A2.1.1.13)
        }
        return Math.clamp(value + modifier, LOWEST, HIGHEST);
    }

    @Override
    public Integer outcome() {
        return outcomeWith(0);
    }

    @Override
    public Integer outcomeWith(int extraModifier) {
        val steps = steps();
        if (value == null || steps == null) {
            return null;
        }
        val result = fixed ? value : Math.clamp(value + modifier + extraModifier, LOWEST, HIGHEST);
        return outcomeOf(steps, result);
    }

    @Override
    public boolean differsFrom(int face, int modifier) {
        val steps = steps();
        val other = Math.clamp(face + modifier, LOWEST, HIGHEST);
        return steps == null ? other != result() : outcomeOf(steps, other) != outcomeOf(steps, result());
    }

    private static int outcomeOf(List<Integer> steps, int result) {
        return (int) steps.stream().filter(step -> step <= result).count();
    }

    @Mutates
    public void roller(int roller) {
        this.roller = roller;
    }

    @Mutates
    public void roll(int value) {
        this.value = value;
    }

    @Mutates
    public void useAbility(CharacterAbility ability) {
        abilities.add(ability);
    }

    @Mutates
    public void replace(int value, boolean fixed) {
        this.value = value;
        this.replaced = true;
        this.fixed = fixed;
    }

    @Mutates
    public void play(SkillCardType card, int modifier) {
        cards.add(card);
        this.modifier += modifier;
    }
}
