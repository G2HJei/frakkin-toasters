package xyz.zlatanov.frakkintoasters.event;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.mission.RemoveMissionCardEvent;
import xyz.zlatanov.frakkintoasters.event.character.NoOneGetsLeftBehindEventProcessor;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.endgame.EndGameEvent;
import xyz.zlatanov.frakkintoasters.event.jump.DrawDestinationCardsEvent;
import xyz.zlatanov.frakkintoasters.event.jump.MoveCylonShipsToFleetBoardEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ReturnAssaultRaptorEvent;
import xyz.zlatanov.frakkintoasters.event.ship.ReturnVipersToReservesEvent;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;

/**
 * The fleet jumps (rule 12.1.1). Each step is an event: the Admiral's choice of the Destination Card is a decision, so
 * the steps after it (the card's instructions, the Objective Card's, the reset of the Jump Preparation track) run from
 * {@code ResolveDestinationCardEvent}.
 */
public class JumpingTheFleetEventProcessor extends EventProcessor<JumpingTheFleetEvent> {

    @Override
    public Followup process() {
        val finalJumpDistance = game.objective().finalJumpDistance();
        if (finalJumpDistance != null && game.distanceTraveled() >= finalJumpDistance) {
            // "They do not draw a Destination Card; instead, the End Game determines the winnerPlayerNumbers."
            return single(new EndGameEvent());
        }
        val steps = new ArrayList<Followup>();
        // 1. Move Vipers. Mark VIIs are vipers. An assault raptor stays in its space area if its player chooses.
        for (val raptor : galacticaBoard.shipsInSpace(AssaultRaptor.class)) {
            val player = raptor.pilot() == null ? game.turn().currentPlayerNumber() : game.playerNumber(raptor.pilot());
            steps.add(one(new ReturnAssaultRaptorEvent(player, raptor.id()), new NoOpEvent(player)));
        }
        steps.add(single(new ReturnVipersToReservesEvent(true)));
        // 2. Move Cylon Ships.
        steps.add(single(new MoveCylonShipsToFleetBoardEvent()));
        // Karl "Helo" Agathon (alt.)'s "No One Gets Left Behind" belongs to the removal of the ships.
        steps.add(NoOneGetsLeftBehindEventProcessor.offer(game));
        // 3. Remove Mission Cards: the card on "Active Mission" leaves it (Earth only).
        if (game.missions().active() != null) {
            steps.add(single(new RemoveMissionCardEvent()));
        }
        // 4. Choose Destination, then the rest.
        steps.add(single(new DrawDestinationCardsEvent(event.blindJump())));
        return allOf(steps.toArray(Followup[]::new));
    }
}
