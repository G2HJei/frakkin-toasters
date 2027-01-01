package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterPool;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;

public class BanCharacterEventProcessor extends EventProcessor<BanCharacterEvent> {

    // Judged by the host's bans and his own alone: a rejection mustn't tell him what another player banned.
    @Override
    protected boolean isValid() {
        val picks = game.banPicks(player.number());
        return picks.size() < bansEach(game) && game.turn().number() == 0 && player.character() == null
                && event.character() != null && pool(game, picks).canLose(event.character());
    }

    @Override
    public Followup process() {
        ops.pickBan(player.number(), event.character());
        return NONE;
    }

    /**
     * @return how many characters each player bans: as many as the option says, but no more than the host's bans leave
     * to spare, so that a player always finds another one to ban
     */
    public static int bansEach(GameView game) {
        return Math.min(game.options().bansPerPlayer(), pool(game, List.of()).spare());
    }

    /**
     * @return the characters left without the host's bans and these
     */
    static CharacterPool pool(GameView game, Collection<Character> bans) {
        val banned = new ArrayList<>(game.options().bannedCharacters());
        banned.addAll(bans);
        return CharacterPool.without(banned, game.allPlayers().size());
    }
}
