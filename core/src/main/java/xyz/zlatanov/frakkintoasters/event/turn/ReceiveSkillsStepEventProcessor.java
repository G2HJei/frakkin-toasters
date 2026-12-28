package xyz.zlatanov.frakkintoasters.event.turn;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.TakeLocationTraumaEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.TakeLocationTraumaEventProcessor;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.character.SkillSetOption;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Set;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.drawExactly;
import static xyz.zlatanov.frakkintoasters.state.GameStep.RECEIVE_SKILLS;
import static xyz.zlatanov.frakkintoasters.state.board.Location.HUB_DESTROYED;
import static xyz.zlatanov.frakkintoasters.state.board.Location.MEDICAL_CENTER;
import static xyz.zlatanov.frakkintoasters.state.board.Location.RESURRECTION_SHIP;
import static xyz.zlatanov.frakkintoasters.state.board.Location.SICKBAY;
import static xyz.zlatanov.frakkintoasters.state.board.LocationsArea.GALACTICA;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.*;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.CYLON_LEADER;

public class ReceiveSkillsStepEventProcessor extends EventProcessor<ReceiveSkillsStepEvent> {

    private static final Set<Location> DRAW_ONE_CARD = Set.of(SICKBAY, RESURRECTION_SHIP, MEDICAL_CENTER); // rules 9.3, 9.5, 9.8.3

    @Override
    public Followup process() {
        ops.changeStep(RECEIVE_SKILLS);
        val current = game.currentPlayer();
        if (game.locate(current.character()).filter(HUB_DESTROYED::equals).isPresent()) {
            // "Hub Destroyed": he discards his Super Crisis Cards and draws no Skill Cards
            current.superCrisisCards().cards().forEach(card -> ops.player(current.number()).discardSuperCrisisCard(card));
            return NONE;
        }
        val trauma = TakeLocationTraumaEventProcessor.tokenToTake(game, current);
        if (trauma.isPresent()) {
            // the token before the Skill Cards (rule 8.2.1): a disaster may execute him, which ends his turn
            return all(new TakeLocationTraumaEvent(current.number(), trauma.get()), new ReceiveSkillCardsEvent());
        }
        return draw(game, ops, current);
    }

    /**
     * @param ability the one that changes how many cards he draws, null for none
     */
    private record SkillDraw(int cards, CharacterAbility ability) {

        private static SkillDraw of(int cards) {
            return new SkillDraw(cards, null);
        }
    }

    static Followup draw(GameView game, GameOps ops, PlayerView player) {
        val draw = drawOf(game, player);
        if (draw.ability() != null) {
            ops.player(player.number()).useAbility(draw.ability());
        }
        return draw.cards() == 0
                ? NONE
                : single(new PlayerDecisionEvent<>(player.number(), DrawSkillCardsEvent.class, drawExactly(draw.cards())));
    }

    private static SkillDraw drawOf(GameView game, PlayerView player) {
        val location = game.locate(player.character());
        if (player.hasAbility(STARTS_ON_THE_BENCH) && player.turns() == 1) {
            // Samuel T. Anders skips the step on his first turn, and on his player's next turn when he replaces an
            // executed character (rule A2.1.1.14): his turns count from his selection.
            return new SkillDraw(0, STARTS_ON_THE_BENCH);
        }
        if (player.hasAbility(GRIEVING) && location.filter(Location::isHazardousLocation).isPresent()) {
            return new SkillDraw(0, GRIEVING); // Sharon "Athena" Agathon draws nothing in a hazardous location
        }
        if (location.filter(DRAW_ONE_CARD::contains).isPresent()) {
            return SkillDraw.of(1);
        }
        if (player.character().type() == CYLON_LEADER) {
            // An Infiltrating Cylon Leader draws 1 more (rule 6.2.3.2), Aaron Doral 2 more ("Industrious"). Neither applies
            // in "Sickbay" or the "Medical Center", where every player draws 1.
            if (!player.isInfiltrating()) {
                return SkillDraw.of(skillSetSize(player)); // rule 8.2.2.4
            }
            return player.hasAbility(INDUSTRIOUS)
                    ? new SkillDraw(skillSetSize(player) + 2, INDUSTRIOUS)
                    : SkillDraw.of(skillSetSize(player) + 1);
        }
        if (player.isRevealedCylon()) {
            return SkillDraw.of(2); // rule 8.2.2.3
        }
        // Karl "Helo" Agathon (alt.)'s "Family Commitments": one fewer when he isn't on Galactica, e.g. piloting
        val awayFromGalactica = location.filter(GALACTICA.locations()::contains).isEmpty();
        return player.hasAbility(FAMILY_COMMITMENTS) && awayFromGalactica
                ? new SkillDraw(skillSetSize(player) - 1, FAMILY_COMMITMENTS)
                : SkillDraw.of(skillSetSize(player));
    }

    // The player always draws the full count, however many cards they hold (rule 8.2.2).
    private static int skillSetSize(PlayerView player) {
        return player.character().skillSet().stream().mapToInt(SkillSetOption::count).sum();
    }
}
