package xyz.zlatanov.frakkintoasters.event.turn;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.ally.EncounterAllyEventProcessor;
import xyz.zlatanov.frakkintoasters.event.ally.OfferAllyEncounterEvent;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.KLEPTOMANIA;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.POLITICALLY_ADROIT;

public class EndOfMovementStepEventProcessor extends EventProcessor<EndOfMovementStepEvent> {

    // Under the Ionian Nebula the step ends with an encounter (rule 8.3.6).
    public static boolean actsThen(GameView game, PlayerView player) {
        return hasAbilityThen(player) || game.objective() == ObjectiveCard.IONIAN_NEBULA;
    }

    @Override
    public Followup process() {
        if (game.turn().endedEarly()) {
            return NONE;
        }
        val current = game.currentPlayer();
        val abilities = new EndOfMovementAbilitiesEvent();
        val encounter = new OfferAllyEncounterEvent();
        if (!hasAbilityThen(current)) {
            return game.objective() == ObjectiveCard.IONIAN_NEBULA ? single(encounter) : NONE;
        }
        if (EncounterAllyEventProcessor.offer(game, current) == NONE) {
            return single(abilities);
        }
        if (EndOfMovementAbilitiesEventProcessor.act(game, current)) {
            // "Because both effects happen at the same time, the current player chooses the order" (Tim Uren in the
            // BoardGameGeek FAQ).
            return one(all(abilities, encounter), all(encounter, abilities));
        }
        // The order he would choose: an ally may take Ellen to someone, and Romo is alone only for now.
        return current.hasAbility(POLITICALLY_ADROIT) ? all(encounter, abilities) : single(encounter);
    }

    private static boolean hasAbilityThen(PlayerView player) {
        return player.hasAbility(POLITICALLY_ADROIT) || player.hasAbility(KLEPTOMANIA);
    }
}
