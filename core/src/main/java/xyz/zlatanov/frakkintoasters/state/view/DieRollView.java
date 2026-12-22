package xyz.zlatanov.frakkintoasters.state.view;

import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.List;

public interface DieRollView {

    /**
     * @return the player who rolls the die, whoever plays it when "Best of the Best" is rolled instead of an attack
     */
    int roller();

    RollKind kind();

    /**
     * @return what rolls the die, null where the kind says it ({@link RollFor})
     */
    RollSource source();

    /**
     * @return the lowest result of each outcome after the first ({@link RollFor}), null where any result may count
     */
    List<Integer> steps();

    Integer value();

    /**
     * @return the Skill Cards that took effect on this roll, e.g. "Strategic Planning". A reroll keeps them
     */
    List<SkillCardType> cards();

    int modifier();

    /**
     * @return the character abilities used on this roll, e.g. a reroll by "FTL Operator". A reroll keeps them
     */
    List<CharacterAbility> abilities();

    /**
     * @return whether an ability set the face instead of the die ("Hotshot", "Longshot"), so there is no die to reroll
     */
    boolean replaced();

    /**
     * @return whether the face is the result, which nothing modifies or rerolls ("Longshot", "Hotshot")
     */
    boolean fixed();

    /**
     * @return the face plus the modifier, treated as 1 to 8 after all of them (rule 13.1), or a fixed face as it is
     */
    int result();

    /**
     * @return the outcome of the result, the number of steps it reached: 0 is the lowest, e.g. a miss. null before the
     * roll or without steps
     */
    Integer outcome();

    /**
     * @return the outcome were the modifier added too, e.g. a "Calculations" card's
     */
    Integer outcomeWith(int extraModifier);

    /**
     * @return whether the roll would have come to something else on that face with that modifier in place of its own.
     * Without steps any other result counts
     */
    boolean differsFrom(int face, int modifier);
}
