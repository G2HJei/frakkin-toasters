package xyz.zlatanov.frakkintoasters.event.player;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.loyalty.DealLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.ally.RemoveChosenAllyEvent;
import xyz.zlatanov.frakkintoasters.event.ally.RemoveChosenAllyEventProcessor;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawStartingTraumaEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEventProcessor;
import xyz.zlatanov.frakkintoasters.state.character.Character;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.board.Location.BRIG;
import static xyz.zlatanov.frakkintoasters.state.board.Location.DETENTION;
import static xyz.zlatanov.frakkintoasters.state.character.Character.GAIUS_BALTAR;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SHARON_BOOMER_VALERII;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.CYLON_DETECTOR;

public class FinishExecutionEventProcessor extends EventProcessor<FinishExecutionEvent> {

    @Override
    protected boolean isValid() {
        return player.character() != null && game.removedComponents().contains(event.executedCharacter());
    }

    @Override
    public Followup process() {
        // "The player adds one card from the "You Are Not a Cylon" deck to the Loyalty deck, shuffles the Loyalty deck
        // thoroughly, and draws one new Loyalty Card"
        ops.loyaltyDeck().addNotACylon();
        val followups = new ArrayList<Event>();
        if (DrawTraumaEventProcessor.hasTrauma(game, player.number())) {
            followups.add(new DrawStartingTraumaEvent(player.number())); // right after choosing him (rule 7.6)
        }
        if (RemoveChosenAllyEventProcessor.allyOf(game, player).isPresent()) {
            followups.add(new RemoveChosenAllyEvent(player.number())); // after his trauma (rule 7.5)
        }
        if (player.isMutineer()) {
            // The new character "immediately receives the "You Are the Mutineer" Card faceup" (rule 7.1), and "anytime a
            // human player receives" it, he draws one Mutiny Card (rule 5.2.1). He has no title to give away.
            followups.add(new DrawMutinyCardEvent(player.number()));
        }
        followups.add(new DealLoyaltyCardsEvent(player.number(), loyaltyCardsToDeal(), false));
        val imprisoned = player.character() == SHARON_BOOMER_VALERII && sleeperAgentPhaseDone();
        if (imprisoned) {
            // "If selected after the Sleeper Agent phase, she is immediately placed in the "Brig"", or in "Detention" for a
            // character executed on New Caprica (rule A2.1.1.15)
            followups.add(new SendToBrigEvent(player.number(), event.onNewCaprica() ? DETENTION : null));
        }
        // "Detention" takes no title from anyone (rule 9.8.2)
        val toBrig = imprisoned && !event.onNewCaprica();
        if (player.character() == GAIUS_BALTAR && sleeperAgentPhaseDone()) {
            // "If Gaius Baltar is selected as a new character after the Sleeper Agent phase, he may not use his "Cylon
            // Detector" ability" (rule A2.1.1.6). He keeps the miracle token, which pays for other effects.
            ops.player(player.number()).loseAbility(CYLON_DETECTOR);
        }
        // "If the Admiral, President or CAG is executed, the title will change hands after the new character is
        // selected", to the highest in line, the new character included (rules 4.4, 7.3).
        val executed = event.executedCharacter();
        if (game.president() == executed) {
            followups.add(new DetermineNextPresidentEvent());
        }
        if (game.admiral() == executed || !toBrig && inBrig(game.admiral())) {
            followups.add(new DetermineNextAdmiralEvent());
        }
        if (game.cag() == executed || !toBrig && inBrig(game.cag())) {
            followups.add(new DetermineNextCagEvent());
        }
        return all(followups.toArray(Event[]::new));
    }

    // An Admiral or a CAG in the "Brig" holds the title because every human was there, and the new character is the
    // first one outside it (rules 4.4.2.3 and 4.4.3.2).
    private boolean inBrig(Character titleHolder) {
        return titleHolder != null && galacticaBoard.charactersIn(BRIG).contains(titleHolder);
    }

    // One card, and the additional ones for the characters that have them (rules 7.1, A2.1.1.6 and A2.1.1.15). Before the
    // Sleeper Agent phase the player of an executed Sharon "Boomer" Valerii draws one more, a new Gaius Baltar adds a card
    // to the deck and draws one more, and a new Boomer only adds a card. After it a new Boomer draws one more.
    private int loyaltyCardsToDeal() {
        var cards = 1;
        if (sleeperAgentPhaseDone()) {
            return player.character() == SHARON_BOOMER_VALERII ? cards + 1 : cards;
        }
        if (event.executedCharacter() == SHARON_BOOMER_VALERII) {
            cards++;
        }
        if (player.character() == GAIUS_BALTAR) {
            ops.loyaltyDeck().addNotACylon();
            cards++;
        } else if (player.character() == SHARON_BOOMER_VALERII) {
            ops.loyaltyDeck().addNotACylon();
        }
        return cards;
    }

    private boolean sleeperAgentPhaseDone() {
        return game.distanceTraveled() >= game.objective().sleeperAgentDistance();
    }
}
