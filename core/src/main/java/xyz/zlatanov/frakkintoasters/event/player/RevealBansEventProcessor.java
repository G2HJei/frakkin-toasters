package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;

public class RevealBansEventProcessor extends EventProcessor<RevealBansEvent> {

    @Override
    public Followup process() {
        val players = playersFrom(game, game.turn().currentPlayerNumber());
        val banned = bansThatCount(players);
        for (val player : players) {
            for (val character : game.banPicks(player.number())) {
                if (banned.contains(character)) {
                    ops.banCharacter(player.number(), character);
                } else {
                    ops.dropBan(player.number(), character);
                }
            }
        }
        return NONE;
    }

    // Everyone's first ban comes before anyone's second, clockwise from the first player, while each player still finds
    // a character (choices.md).
    private Set<Character> bansThatCount(List<? extends PlayerView> players) {
        val banned = new HashSet<Character>();
        for (int ban = 0; ban < game.options().bansPerPlayer(); ban++) {
            for (val player : players) {
                val picks = game.banPicks(player.number());
                if (ban < picks.size() && BanCharacterEventProcessor.pool(game, banned).canLose(picks.get(ban))) {
                    banned.add(picks.get(ban));
                }
            }
        }
        return banned;
    }
}
