package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.CharacterPenalties;
import xyz.zlatanov.frakkintoasters.event.character.NecessaryStepsEventProcessor;
import xyz.zlatanov.frakkintoasters.event.deck.Discard1MutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.Collections;

import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;

public class DrawMutinyCardEventProcessor extends EventProcessor<DrawMutinyCardEvent> {

    @Override
    public Followup process() {
        // Revealed Cylons never draw Mutiny Cards, and Cylon Leaders only while Infiltrating (rules 5.2.3.4 and 5.2.3.5).
        if (!player.isHuman()) {
            return NONE;
        }
        // "Necessary Steps": Tom Zarek (alt.) picks the card the player gets instead.
        val necessarySteps = NecessaryStepsEventProcessor.drawFor(game, ops, player.number(), false);
        if (necessarySteps.isPresent()) {
            return necessarySteps.get();
        }
        ops.player(player.number()).drawMutinyCard();
        return afterDrawing(game, ops, player);
    }

    /**
     * @return what follows a Mutiny Card the player got: the "Brig" on the second card, on the third for the Mutineer,
     * and the discards down to what he may keep
     */
    public static Followup afterDrawing(GameView game, GameOps ops, PlayerView player) {
        // The "Brig" and the Mutiny Card discards before "Moral Dilemma": a "Bait" it discards draws another Mutiny
        // Card, which has to see them done.
        return allOf(keepWhatHeMay(game, player), CharacterPenalties.mutinyCardDrawn(game, ops, player));
    }

    private static Followup keepWhatHeMay(GameView game, PlayerView player) {
        // The second Mutiny Card sends a player to the "Brig", the third the Mutineer (rules 5.2.3.2 and 5.2.3.3), on New
        // Caprica to "Detention" (rule 9.8.2).
        val extraCards = player.mutinyCards().size() - cardsToKeep(player);
        if (extraCards <= 0) {
            return NONE;
        }
        return staysWhereHeIs(game, player)
                ? discard(player.number(), extraCards)
                : all(single(new SendToBrigEvent(player.number())), discard(player.number(), extraCards));
    }

    /**
     * @return whether that many more Mutiny Cards send the player to the "Brig" from where he is
     */
    public static boolean sentToBrigBy(GameView game, PlayerView player, int cards) {
        return cards > 0 && player.isHuman() && !staysWhereHeIs(game, player)
                && player.mutinyCards().size() + cards > cardsToKeep(player);
    }

    private static int cardsToKeep(PlayerView player) {
        return player.isMutineer() ? 2 : 1;
    }

    // In the "Brig" he keeps that many and discards the rest. So does a "Stranded" Karl "Helo" Agathon, who isn't on the
    // board and doesn't move (rule A2.1.1.10).
    private static boolean staysWhereHeIs(GameView game, PlayerView player) {
        return game.locate(player.character()).isEmpty() || game.imprisoned(player);
    }

    private static Followup discard(int playerNumber, int cards) {
        // One card at a time, so the player chooses which ones he keeps.
        val decision = single(new PlayerDecisionEvent<>(playerNumber, Discard1MutinyCardEvent.class));
        return all(Collections.nCopies(cards, decision).toArray(Followup[]::new));
    }
}
