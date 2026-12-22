package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.character.CharacterPool;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;

public class BanCharacterEventProcessor extends EventProcessor<BanCharacterEvent> {

    @Override
    protected boolean isValid() {
        val pool = pool(game);
        return game.options().playersBanCharacters() && game.turn().number() == 0 && player.character() == null
                && event.character() != null && pool.hasSpare() && pool.canLose(event.character());
    }

    @Override
    public Followup process() {
        ops.banCharacter(player.number(), event.character());
        return offer(game, playersFrom(game, player.number()).get(1).number());
    }

    /**
     * @return the player's ban, none once there are only as many characters left as players
     */
    public static Followup offer(GameView game, int playerNumber) {
        return game.options().playersBanCharacters() && pool(game).hasSpare()
                ? single(new PlayerDecisionEvent<>(playerNumber, BanCharacterEvent.class))
                : NONE;
    }

    private static CharacterPool pool(GameView game) {
        val banned = new ArrayList<>(game.options().bannedCharacters());
        banned.addAll(game.playerBans());
        return CharacterPool.without(banned, game.allPlayers().size());
    }
}
