package xyz.zlatanov.frakkintoasters.event.action.mutiny;

import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.action.MutinyCardEventProcessor;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveFromBrigEvent;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.player.MoveFromBrigEventProcessor.isOnItsBoard;

public class MakeADealEventProcessor extends MutinyCardEventProcessor<MakeADealEvent> {

    public static boolean canPlay(GameView game, PlayerView player) {
        return game.players().stream().anyMatch(prisoner -> isPrisoner(game, player, prisoner));
    }

    private static boolean isPrisoner(GameView game, PlayerView player, PlayerView prisoner) {
        return game.locate(prisoner.character()).filter(game.brigFor(player)::equals).isPresent();
    }

    @Override
    public MutinyCard card() {
        return MutinyCard.MAKE_A_DEAL;
    }

    // The card says any location on Galactica, so a hazardous one ("Sickbay") counts too, the "Brig" not. Played on New
    // Caprica, it moves a character from "Detention" to any other location there (rule 9.8.2). Whoever draws has to be
    // able to draw Mutiny Cards: a human, or an Infiltrating Cylon Leader (rules 5.2.3.4 and 5.2.3.5), the player himself
    // included.
    @Override
    protected boolean isValidPlay() {
        return isPlayer(event.targetPlayerNumber())
                && isPrisoner(game, player, game.player(event.targetPlayerNumber()))
                && isOnItsBoard(game.brigFor(player), event.destination())
                && isPlayer(event.drawerPlayerNumber())
                && game.player(event.drawerPlayerNumber()).isHuman();
    }

    @Override
    protected Followup resolve() {
        return all(new MoveFromBrigEvent(event.targetPlayerNumber(), event.destination()),
                thenDiscard(),
                new DrawMutinyCardEvent(event.drawerPlayerNumber()));
    }
}
