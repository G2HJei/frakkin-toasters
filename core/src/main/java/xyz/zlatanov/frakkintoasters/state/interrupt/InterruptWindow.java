package xyz.zlatanov.frakkintoasters.state.interrupt;

import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.Set;

import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

/**
 * A player may use a character ability there too ({@code RollAbilities}). Every player who can play is asked at once.
 * The first card or ability played closes the window to the others, unless the game waits for everyone's
 * ({@code GameOptions.waitForInterrupts}): then the current player settles conflicts (rule 13.3).
 */
public sealed interface InterruptWindow {

    Set<SkillCardType> cards();

    default boolean startsDieRoll() {
        return false;
    }

    default boolean followsDieRoll() {
        return false;
    }

    /**
     * @return whether the die is rolled next, for a new roll or again
     */
    default boolean precedesDieRoll() {
        return startsDieRoll();
    }

    /**
     * @return what the roll a window starts decides, null in a window that starts none, or in a journal from before
     * the rolls were labeled
     */
    default RollFor rollFor() {
        return null;
    }

    /**
     * @return who rolls the die of the roll a window starts, null in a window that starts none, or in a journal from
     * before the rolls named him
     */
    default Integer roller() {
        return null;
    }

    // "Strategic Planning": "Play before any die roll to add 2 to the result."
    record BeforeDieRoll(RollFor rollFor, Integer roller) implements InterruptWindow {

        public BeforeDieRoll() {
            this(RollFor.OTHER, null);
        }

        @Override
        public Set<SkillCardType> cards() {
            return Set.of(STRATEGIC_PLANNING);
        }

        @Override
        public boolean startsDieRoll() {
            return true;
        }
    }

    // The roll of a piloted viper's attack. "Best of the Best": "Play before a piloted viper makes an attack. Instead of
    // rolling the attack, roll a die and destroy that many raiders in the viper's space area." It is a die roll too,
    // so "Strategic Planning" can be played on it.
    record BeforePilotedViperAttack(RollFor rollFor, Integer roller) implements InterruptWindow {

        @Override
        public Set<SkillCardType> cards() {
            return Set.of(STRATEGIC_PLANNING, BEST_OF_THE_BEST);
        }

        @Override
        public boolean startsDieRoll() {
            return true;
        }
    }

    // The die is about to be rolled again. "If Helo is using his reroll ability and no Strategic Planning was played for
    // the first roll, any human may play one before the second roll." (Corey Konieczka in the BoardGameGeek FAQ)
    record BeforeReroll() implements InterruptWindow {

        @Override
        public Set<SkillCardType> cards() {
            return Set.of(STRATEGIC_PLANNING);
        }

        @Override
        public boolean precedesDieRoll() {
            return true;
        }
    }

    // "Calculations": "Play after a die is rolled to add or subtract 1 from the result."
    record AfterDieRoll() implements InterruptWindow {

        @Override
        public Set<SkillCardType> cards() {
            return Set.of(CALCULATIONS);
        }

        @Override
        public boolean followsDieRoll() {
            return true;
        }
    }

    // The roll of the "FTL Control" action, which Felix Gaeta's "FTL Operator" may reroll. Otherwise an AfterDieRoll.
    record AfterFtlControlRoll() implements InterruptWindow {

        @Override
        public Set<SkillCardType> cards() {
            return Set.of(CALCULATIONS);
        }

        @Override
        public boolean followsDieRoll() {
            return true;
        }
    }

    // The roll of an attack on a viper. "Evasive Maneuvers": "Play after any viper is attacked to reroll the die. If the
    // viper is piloted, subtract 2 from the new roll."
    record AfterViperAttacked(int humanFighterId) implements InterruptWindow {

        @Override
        public Set<SkillCardType> cards() {
            return Set.of(CALCULATIONS, EVASIVE_MANOEUVRES);
        }

        @Override
        public boolean followsDieRoll() {
            return true;
        }
    }

    // The roll of an attack on the occupation forces. Its player may discard a "Maximum Firepower" to reroll it (rule
    // 8.4.2). Otherwise an AfterDieRoll.
    record AfterOccupationForcesAttacked() implements InterruptWindow {

        @Override
        public Set<SkillCardType> cards() {
            return Set.of(CALCULATIONS, MAXIMUM_FIREPOWER);
        }

        @Override
        public boolean followsDieRoll() {
            return true;
        }
    }

    // "Run Interference": "Play before raiders are activated. The first 4 raiders activating in your space area
    // automatically miss (do not roll for them)."
    record BeforeRaidersActivate() implements InterruptWindow {

        @Override
        public Set<SkillCardType> cards() {
            return Set.of(RUN_INTERFERENCE);
        }
    }

    // "Major Victory": "Play after you destroy a basestar or a centurion on the Boarding Party track. Roll a die. If 5
    // or higher, gain 1 morale. Limit of 1 "Major Victory" card used per turn."
    record AfterBasestarOrCenturionDestroyed() implements InterruptWindow {

        @Override
        public Set<SkillCardType> cards() {
            return Set.of(MAJOR_VICTORY);
        }
    }

    // "Political Prowess": "Play before making a skill check triggered by a location. Do not make the skill check;
    // instead, it automatically passes or fails (your choice)."
    record BeforeSkillCheckMade() implements InterruptWindow {

        @Override
        public Set<SkillCardType> cards() {
            return Set.of(POLITICAL_PROWESS);
        }
    }

    // "Declare Emergency": "Play after strength is totaled in a skill check to reduce its difficulty by 2. Limit of 1
    // "Declare Emergency" card used per skill check."
    record AfterStrengthTotaled() implements InterruptWindow {

        @Override
        public Set<SkillCardType> cards() {
            return Set.of(DECLARE_EMERGENCY);
        }
    }

    // "Change of Plans": "Play this card after a skill check is passed. Instead of resolving the "pass" result, each
    // human player draws 2 Skill Cards."
    record AfterSkillCheckPassed() implements InterruptWindow {

        @Override
        public Set<SkillCardType> cards() {
            return Set.of(CHANGE_OF_PLANS);
        }
    }
}
