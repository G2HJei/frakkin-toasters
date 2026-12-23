package xyz.zlatanov.frakkintoasters.event.character;

import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.Set;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.player.ExecuteEventProcessor.canBeExecuted;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.EMOTIONALLY_FRAGILE;

public class EmotionallyFragileEventProcessor extends EventProcessor<EmotionallyFragileEvent> {

    private static final int MORALE = 2;

    /**
     * @return whether a character chosen now is executed at once (Corey Konieczka in the BoardGameGeek FAQ)
     */
    public static boolean executesAtOnce(GameView game, Character character) {
        return character == EMOTIONALLY_FRAGILE.character() && game.boards().galactica().morale() <= MORALE;
    }

    public static boolean isTriggered(GameView game, int playerNumber) {
        return game.turn().triggeredAbilities().getOrDefault(playerNumber, Set.of()).contains(EMOTIONALLY_FRAGILE);
    }

    // Queued with its trigger cleared after an execution that lowered the morale (ExecuteEventProcessor).
    @Override
    protected boolean isValid() {
        return isPlayer(player.number());
    }

    @Override
    public Followup process() {
        if (isTriggered(game, player.number())) {
            ops.player(player.number()).clearAbilityTrigger(EMOTIONALLY_FRAGILE);
        }
        // Not when something already executed her or revealed her in the meantime.
        return player.hasAbility(EMOTIONALLY_FRAGILE) && canBeExecuted(game, player.number())
                ? single(new ExecuteEvent(player.number(), true))
                : NONE;
    }
}
