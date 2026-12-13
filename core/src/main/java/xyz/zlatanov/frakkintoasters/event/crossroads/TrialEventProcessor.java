package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsStep;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.ANTAGONISTIC;
import static xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken.BENEVOLENT;

public class TrialEventProcessor extends EventProcessor<TrialEvent> {

    private static final int FEW = 2;

    @Override
    protected boolean isValid() {
        val crossroads = game.crossroads();
        return crossroads != null && crossroads.step() != CrossroadsStep.TRIAL && crossroads.step() != CrossroadsStep.OVER;
    }

    // Steps 1 to 3 of rule 15.4.1, each player from the current one on.
    @Override
    public Followup process() {
        val crossroads = ops.crossroads();
        crossroads.clearForTrial();
        if (game.turn().actingPlayerNumber() != game.turn().currentPlayerNumber()) {
            ops.resetActingPlayer(); // the last revealed player is done
        }
        val order = playersFrom(game, game.turn().currentPlayerNumber());
        order.stream().filter(player -> !player.trauma().isEmpty()).forEach(player -> crossroads.showTokens(player.number()));
        // the humans, unrevealed Cylons among them, discard their benevolent tokens, the Cylons their antagonistic ones
        for (val player : order) {
            val kind = CrossroadsSides.onHumanSide(game, player) ? BENEVOLENT : ANTAGONISTIC;
            crossroads.discardInTrial(player.number(), player.trauma().stream().filter(token -> token == kind).toList());
        }
        for (val player : order) {
            if (player.trauma().size() <= FEW) {
                crossroads.discardInTrial(player.number(), player.trauma());
            }
        }
        return eliminations(game, null);
    }

    /**
     * Steps 4 and 5: the player with the most tokens left is eliminated. Of tied humans the President picks one, tied
     * Cylons all go, and a mixed tie takes every Cylon and one human. Nobody goes when nobody has a token left
     * (choices.md).
     *
     * @param pickedHuman the President's pick among several tied humans, null before it
     */
    static Followup eliminations(GameView game, Integer pickedHuman) {
        val tied = tied(game);
        val humans = tied.stream().filter(player -> CrossroadsSides.onHumanSide(game, player)).toList();
        if (pickedHuman == null && humans.size() > 1) {
            val picker = picker(game);
            return one(humans.stream()
                    .map(human -> new ChooseTrialEliminationEvent(picker, human.number()))
                    .toArray(Event[]::new));
        }
        // in turn order from the current player (choices.md)
        val steps = new ArrayList<Event>();
        tied.stream()
                .filter(player -> !CrossroadsSides.onHumanSide(game, player) || humans.size() == 1
                        || pickedHuman != null && player.number() == pickedHuman)
                .forEach(player -> steps.add(new EliminatePlayerEvent(player.number())));
        steps.add(new FinishTrialEvent());
        return steps.size() == 1 ? single(steps.getFirst()) : all(steps.toArray(Event[]::new));
    }

    static List<PlayerView> tied(GameView game) {
        val order = playersFrom(game, game.turn().currentPlayerNumber());
        val most = order.stream().mapToInt(player -> player.trauma().size()).max().orElse(0);
        return most == 0 ? List.of() : order.stream().filter(player -> player.trauma().size() == most).toList();
    }

    // The President, also when he is tied; the current player if nobody holds the title (choices.md).
    static int picker(GameView game) {
        return game.president() == null ? game.turn().currentPlayerNumber() : game.playerNumber(game.president());
    }
}
