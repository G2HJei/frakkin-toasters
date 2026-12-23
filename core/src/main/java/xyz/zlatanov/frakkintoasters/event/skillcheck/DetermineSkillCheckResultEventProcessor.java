package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.CommandAuthorityEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.OfferCommandAuthorityEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.InstallUpgradesEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.IronWillEvent;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterSkillCheckPassed;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.SkillCheckView;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIG;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.AIRLOCK;

public class DetermineSkillCheckResultEventProcessor extends EventProcessor<DetermineSkillCheckResultEvent> {

    private static final int DECLARE_EMERGENCY_REDUCTION = 2;
    private static final int JURY_RIGGED_REDUCTION       = 4;
    private static final int AIRLOCK_BRIG_REDUCTION      = 4;
    private static final int IRON_WILL_MARGIN            = 4;
    private static final int IRON_WILL_MORALE_LOSS       = 0;
    private static final int A_SECOND_CHANCE_MARGIN      = 4;

    public static int difficulty(GameView game) {
        return difficulty(game, true);
    }

    /**
     * @param beforeKnown whether the cards played before the check count: a viewer who can't see them face down learns
     *                    what they do at their reveal
     */
    public static int difficulty(GameView game, boolean beforeKnown) {
        val skillCheck = game.activeSkillCheck();
        // "Declare Emergency" and "Jury Rigged" reduce the difficulty, but never the partial pass number.
        return skillCheck.type().difficulty()
                - (skillCheck.emergencyDeclared() ? DECLARE_EMERGENCY_REDUCTION : 0)
                - (beforeKnown && playedBefore(skillCheck, JURY_RIGGED) ? JURY_RIGGED_REDUCTION : 0)
                - (airlockOnPrisoner(game) ? AIRLOCK_BRIG_REDUCTION : 0)
                + skillCheck.difficultyAdjustment();
    }

    /**
     * The partial pass number of the active skill check, {@code null} when its card prints none or when the difficulty
     * came down to it, where a strength that reaches it passes.
     */
    public static Integer partialPass(GameView game, boolean beforeKnown) {
        val partialPass = game.activeSkillCheck().type().partialPass();
        return partialPass != null && partialPass < difficulty(game, beforeKnown) ? partialPass : null;
    }

    /**
     * The result a strength gets against the active skill check's difficulty as it stands, which the table shows while
     * the strength is still changing.
     */
    public static SkillCheckResult result(GameView game, int strength, boolean beforeKnown) {
        return result(game, strength, difficulty(game, beforeKnown));
    }

    /**
     * Iron Will, once resolved: the strength from which the check's fail effect isn't triggered, {@code null} without it.
     */
    public static Integer failPreventedFrom(GameView game, boolean beforeKnown) {
        return game.activeSkillCheck().resolvedAbilities().contains(IRON_WILL)
                ? difficulty(game, beforeKnown) - IRON_WILL_MARGIN
                : null;
    }

    /**
     * Iron Will, once resolved: the strength at or under which the fleet loses 1 morale, {@code null} without it.
     */
    public static Integer moraleLostAtOrBelow(GameView game) {
        return game.activeSkillCheck().resolvedAbilities().contains(IRON_WILL) ? IRON_WILL_MORALE_LOSS : null;
    }

    /**
     * "A Second Chance", played before the check: the strength, 4 over the printed difficulty, from which the current
     * player gains a miracle token; {@code null} without it.
     */
    public static Integer miracleFrom(GameView game) {
        val skillCheck = game.activeSkillCheck();
        return playedBefore(skillCheck, A_SECOND_CHANCE) ? skillCheck.type().difficulty() + A_SECOND_CHANCE_MARGIN : null;
    }

    /**
     * Whether "Declare Emergency", not declared yet, changes the outcome: the check passes at 2 less, or Iron Will then
     * prevents a fail it wouldn't otherwise. It never changes the partial pass number.
     */
    public static boolean declareEmergencyChangesOutcome(GameView game) {
        if (game.onMission()) {
            return false; // no card ability touches a mission (rule 9.9.3.1)
        }
        val strength = game.activeSkillCheck().totalStrength();
        val difficulty = difficulty(game);
        val reduced = difficulty - DECLARE_EMERGENCY_REDUCTION;
        return result(game, strength, reduced) != result(game, strength, difficulty)
                || failPrevented(game, strength, reduced) != failPrevented(game, strength, difficulty);
    }

    // Airlock: "Reduce the difficulty of this check by 4 if the character is in the "Brig.""
    private static boolean airlockOnPrisoner(GameView game) {
        val skillCheck = game.activeSkillCheck();
        return skillCheck.type() == AIRLOCK
                && game.locate(game.player(skillCheck.targetPlayerNumber()).character()).filter(BRIG::equals).isPresent();
    }

    @Override
    protected boolean isValid() {
        val skillCheck = game.activeSkillCheck();
        return skillCheck.totalStrength() != null
                && skillCheck.result() == null;
    }

    @Override
    public Followup process() {
        val strength = game.activeSkillCheck().totalStrength();
        val difficulty = difficulty(game);
        val result = result(game, strength, difficulty);
        ops.skillCheck().determineResult(result);
        if (failPrevented(game, strength, difficulty)) {
            ops.skillCheck().preventFailResult();
        }
        return followup(result, strength);
    }

    private static SkillCheckResult result(GameView game, int strength, int difficulty) {
        if (strength >= difficulty) {
            return PASS;
        }
        val partialPass = game.activeSkillCheck().type().partialPass();
        return partialPass != null && strength >= partialPass ? PARTIAL_PASS : FAIL;
    }

    // Iron Will: "If total strength in this skill check is within 4 of the difficulty, do not trigger the fail effect."
    private static boolean failPrevented(GameView game, int strength, int difficulty) {
        return result(game, strength, difficulty) == FAIL
                && game.activeSkillCheck().resolvedAbilities().contains(IRON_WILL)
                && strength >= difficulty - IRON_WILL_MARGIN;
    }

    private Followup followup(SkillCheckResult result, int strength) {
        val followups = new ArrayList<Followup>();
        val moraleLoss = moraleLostAtOrBelow(game);
        if (moraleLoss != null && strength <= moraleLoss) {
            followups.add(single(new IronWillEvent()));
        }
        // before "Change of Plans" and the result, which may give the current player another character (BoardGameGeek FAQ)
        val miracle = miracleFrom(game);
        if (miracle != null && strength >= miracle) {
            followups.add(single(new ASecondChanceEvent()));
        }
        if (result == PASS && !game.onMission()) { // "Change of Plans" can't replace a mission's pass
            followups.add(single(new OpenInterruptWindowEvent(new AfterSkillCheckPassed())));
        }
        // after "Change of Plans", which may replace the pass result
        followups.add(single(new ResolveSkillCheckResultEvent()));
        // After the result, which may discard cards (BoardGameGeek FAQ). "If this skill check passes ... If it fails": a
        // partial pass is neither, and draws none (Zach Tewalthomas in the BoardGameGeek FAQ).
        if (abilityResolved(INSTALL_UPGRADES) && result != PARTIAL_PASS) {
            followups.add(single(new InstallUpgradesEvent(result == PASS)));
        }
        // "Command Authority" takes the cards once the result is resolved, when someone may have it.
        if (CommandAuthorityEventProcessor.mayBeOffered(game)) {
            followups.add(single(new OfferCommandAuthorityEvent()));
        }
        // after everything the result queued
        followups.add(single(new EndSkillCheckEvent()));
        return all(followups.toArray(Followup[]::new));
    }

    private boolean abilityResolved(SkillCardType type) {
        return game.activeSkillCheck().resolvedAbilities().contains(type);
    }

    private static boolean playedBefore(SkillCheckView skillCheck, SkillCardType type) {
        return skillCheck.playedBeforeSkillCheck().stream()
                .map(SkillCard::type)
                .anyMatch(type::equals);
    }
}
