package xyz.zlatanov.frakkintoasters.event.interrupt;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PoliticalProwessEventProcessor;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.view.DieRollView;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.List;
import java.util.Optional;

import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.BEST_OF_THE_BEST;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CALCULATIONS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.EVASIVE_MANOEUVRES;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.MAJOR_VICTORY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.MAXIMUM_FIREPOWER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.PASS;
import static xyz.zlatanov.frakkintoasters.event.skillcheck.DetermineSkillCheckResultEventProcessor.declareEmergencyChangesOutcome;

public class PlayInterruptCardEventProcessor extends EventProcessor<PlayInterruptCardEvent> {

    // "Calculations": "add or subtract 1"
    private static final int CALCULATIONS_MODIFIER = 1;

    @Override
    protected boolean isValid() {
        val window = game.turn().interruptWindow();
        if (window.isEmpty() || !holdsSkillCards(event.cards())) {
            return false;
        }
        // One card or the ability: once it has resolved, the rest is offered again (ReopenInterruptWindowEvent).
        return event.cards().size() + (event.ability() == null ? 0 : 1) <= 1
                && event.cards().stream().allMatch(card -> canPlay(game, player, card.type(), window.get()))
                && isModifierOfTheCard()
                && isAbility(window.get());
    }

    @Override
    public Followup process() {
        for (val card : event.cards()) {
            val modifier = card.type() == CALCULATIONS ? event.calculationsModifier() : null;
            ops.interrupts().play(new PlayedInterruptCard(event.playerNumber(), card, modifier));
        }
        if (event.ability() != null) {
            ops.interrupts().useAbility(event.usedAbility());
        }
        return Followup.NONE;
    }

    public static boolean holdsCardFor(GameView game, PlayerView player, InterruptWindow window) {
        return player.skillCards().cards().stream().anyMatch(card -> canPlay(game, player, card.type(), window));
    }

    public static boolean canPlay(GameView game, PlayerView player, SkillCardType type, InterruptWindow window) {
        if (!player.isHuman() || !window.cards().contains(type)) {
            return false; // revealed Cylons can't use the abilities of Skill Cards (rule 6.1.2.3)
        }
        if (isClosed(game)) {
            return false;
        }
        return switch (type) {
            // "Limit of 1 "Strategic Planning" card used per die roll", which a reroll doesn't change.
            case STRATEGIC_PLANNING -> !game.turn().dieRoll().cards().contains(STRATEGIC_PLANNING);
            // It takes the place of the attack's roll, once.
            case BEST_OF_THE_BEST -> !game.turn().dieRoll().cards().contains(BEST_OF_THE_BEST);
            // "Only 1 "Calculations" card may be used per die roll", which a reroll doesn't change, and only while +1 or
            // -1 changes what the roll does. A reroll opens the window again on the new roll, where it may then.
            case CALCULATIONS -> !game.turn().dieRoll().cards().contains(CALCULATIONS)
                    && !Boolean.FALSE.equals(calculationsChangesOutcome(game.turn().dieRoll()));
            // A reroll needs a die: not after "Hotshot" set the face.
            case EVASIVE_MANOEUVRES -> RollAbilities.canReroll(game.turn().dieRoll());
            // the attacker, who is the one acting, while the roll has a die to reroll
            case MAXIMUM_FIREPOWER -> player.number() == game.turn().actingPlayerNumber()
                    && RollAbilities.canReroll(game.turn().dieRoll());
            // "The first 4 raiders activating in your space area": the player pilots a viper where raiders are, and no
            // card played before makes the same ones miss.
            case RUN_INTERFERENCE -> pilotedFighterArea(game, player)
                    .filter(area -> !game.boards().galactica().shipsIn(area, Raider.class).isEmpty())
                    .filter(area -> !game.turn().raidersToMiss().containsKey(area))
                    .isPresent();
            // "after you destroy": the player who destroyed it is the one acting. "Limit of 1 a turn."
            case MAJOR_VICTORY -> player.number() == game.turn().actingPlayerNumber()
                    && !game.turn().resolvedInterruptCardTypes().contains(MAJOR_VICTORY);
            case POLITICAL_PROWESS -> PoliticalProwessEventProcessor.canPlay(game);
            // "after a skill check is passed", which only one card replaces. Whoever took his back doesn't play it there
            // again, or two holders could go on forever.
            case CHANGE_OF_PLANS -> game.activeSkillCheck() != null && game.activeSkillCheck().result() == PASS
                    && !game.activeSkillCheck().passResultReplaced() && !game.onMission()
                    && !game.turn().tookWindowCardBack().contains(player.number());
            // "Limit of 1 "Declare Emergency" card used per skill check", and only when it changes the outcome.
            case DECLARE_EMERGENCY -> game.activeSkillCheck() != null && !game.activeSkillCheck().emergencyDeclared()
                    && game.activeSkillCheck().totalStrength() != null && game.activeSkillCheck().result() == null
                    && declareEmergencyChangesOutcome(game);
            default -> throw new FrakCallTheAdmiralException("Not an interrupt card: " + type);
        };
    }

    /**
     * @return whether the first card or ability played closed the open window, as it does without the option "Wait for
     * interrupt cards": a pass is all that is left to answer there, until it has resolved
     */
    public static boolean isClosed(GameView game) {
        return !game.options().waitForInterrupts()
                && !(game.turn().windowCards().isEmpty() && game.turn().windowAbilities().isEmpty());
    }

    public static Optional<Location> pilotedFighterArea(GameView game, PlayerView player) {
        val galactica = game.boards().galactica();
        return Optional.ofNullable(player.character())
                .flatMap(galactica::pilotedFighter)
                .map(galactica::locate);
    }

    private boolean isModifierOfTheCard() {
        if (event.cards().stream().noneMatch(card -> card.type() == CALCULATIONS)) {
            return event.calculationsModifier() == null;
        }
        return event.calculationsModifier() != null && Math.abs(event.calculationsModifier()) == CALCULATIONS_MODIFIER;
    }

    private boolean isAbility(InterruptWindow window) {
        if (event.ability() == null) {
            return event.discard() == null && event.result() == null;
        }
        return (event.discard() == null || holdsSkillCards(List.of(event.discard())))
                && RollAbilities.isUse(game, player, event.usedAbility(), window);
    }

    /**
     * @return whether a "Calculations" card changes what the roll does, as the die shows now, null where that isn't
     * known (any result may count): then it is offered
     */
    public static Boolean calculationsChangesOutcome(DieRollView roll) {
        val outcome = roll.outcome();
        if (outcome == null) {
            return null;
        }
        return !outcome.equals(roll.outcomeWith(CALCULATIONS_MODIFIER)) || !outcome.equals(roll.outcomeWith(-CALCULATIONS_MODIFIER));
    }
}
