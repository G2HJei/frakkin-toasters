package xyz.zlatanov.frakkintoasters.event.turn;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.player.SimultaneousDraws;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.CYLON_LEADER;

public class ReceiveStartingSkillsEventProcessor extends EventProcessor<ReceiveStartingSkillsEvent> {

    @Override
    public Followup process() {
        return SimultaneousDraws.of(playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .skip(1)     // The current player is the first player.
                .toList(), ReceiveStartingSkillsEventProcessor::startingCards);
    }

    private static int startingCards(PlayerView player) {
        // A Cylon Leader draws 2, no more than his skill set allows (FAQ), but 3 when he starts Infiltrating, as Sharon
        // "Athena" Agathon does (rules 6.2.1.1, A3.9), and D'Anna Biers at the "Press Room".
        return player.character().type() == CYLON_LEADER && !player.isInfiltrating() ? 2 : 3;
    }
}
