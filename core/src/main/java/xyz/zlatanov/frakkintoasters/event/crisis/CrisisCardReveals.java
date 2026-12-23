package xyz.zlatanov.frakkintoasters.event.crisis;

import lombok.NoArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.DelusionalIntuitionEvent;
import xyz.zlatanov.frakkintoasters.event.character.DelusionalIntuitionEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.SecretDestinyEvent;
import xyz.zlatanov.frakkintoasters.event.character.SecretDestinyEventProcessor;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;

@NoArgsConstructor(access = PRIVATE)
public final class CrisisCardReveals {

    /**
     * "Secret Destiny" comes before "Delusional Intuition" (the BoardGameGeek FAQ's sequence). The option that keeps the
     * card names nobody, so the choice is the player's who can use "Secret Destiny".
     */
    public static Followup drawn(GameView game, CrisisCard card, PlayerView drawer) {
        val keep = DelusionalIntuitionEventProcessor.canUse(game, drawer)
                ? new LetCrisisCardStandEvent(card)
                : new ResolveCrisisCardEvent(card);
        return game.players().stream()
                .filter(player -> SecretDestinyEventProcessor.canUse(game, player))
                .findFirst()
                .map(starbuck -> one(new SecretDestinyEvent(starbuck.number(), card), keep))
                .orElse(stands(game, card, drawer));
    }

    /**
     * The card resolves, whoever drew it: "Delusional Intuition" draws for the card the player drew first.
     */
    public static Followup stands(GameView game, CrisisCard card, PlayerView drawer) {
        val resolve = new ResolveCrisisCardEvent(card);
        return DelusionalIntuitionEventProcessor.canUse(game, drawer)
                ? all(new DelusionalIntuitionEvent(drawer.number()), resolve)
                : single(resolve);
    }
}
