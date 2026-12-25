package xyz.zlatanov.frakkintoasters.event.player;

import xyz.zlatanov.frakkintoasters.event.character.ForLoveEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscards;
import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.character.EmotionallyFragileEvent;
import xyz.zlatanov.frakkintoasters.event.character.EmotionallyFragileEventProcessor;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonOnExecutionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.HAND;
import static xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEventProcessor.canBeSelected;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.MUTINEER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.EMOTIONALLY_FRAGILE;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.CYLON_LEADER;

public class ExecuteEventProcessor extends EventProcessor<ExecuteEvent> {

    // A revealed Cylon may ignore an execution (rule 6.1.2.1), and a Cylon Leader counts as one unless Infiltrating. An
    // effect that names a Cylon player executes him all the same (ExecuteEvent.cylonToo).
    public static boolean canBeExecuted(GameView game, int playerNumber) {
        return game.player(playerNumber).isHuman();
    }

    @Override
    protected boolean isValid() {
        return event.cylonToo() || event.leftBehind() || canBeExecuted(game, event.playerNumber());
    }

    @Override
    public Followup process() {
        // Queued with the others left behind, and overtaken: what Galactica left there cost the morale that executed Dee
        // ("Emotionally Fragile"), which revealed her as a Cylon.
        if (event.leftBehind() && !(player.isHuman() && game.onNewCaprica(player))) {
            return NONE;
        }
        // His hand's discard is one "For Love" may make smaller (FAQ): she is asked first, then the execution goes on.
        if (!event.handDiscarded() && !player.skillCards().isEmpty()
                && ForLoveEventProcessor.athenaFor(game, player.number(), HAND, 0).isPresent()) {
            return all(new ForcedDiscardEvent(player.number(), HAND, 0, false),
                    new ExecuteEvent(player.number(), event.withoutMoraleLoss(), true, event.cylonToo(), event.leftBehind()));
        }
        discardCards();
        val cylonCards = player.loyaltyCards().cards().stream().filter(LoyaltyCard::isCylon).distinct().toList();
        Followup followup;
        if (!player.isHuman()) {
            ops.player(player.number()).resurrect(); // he keeps his Super Crisis Cards (FAQ)
            followup = NONE;
        } else if (player.character().type() == CYLON_LEADER) {
            followup = infiltratingLeader();
        } else if (!cylonCards.isEmpty()) {
            // He reveals one "You Are a Cylon" card, his choice when he holds two different ones, and gives the others
            // away with his other Loyalty Cards.
            followup = one(cylonCards.stream()
                    .map(card -> new RevealCylonOnExecutionEvent(player.number(), card))
                    .toArray(Event[]::new));
        } else {
            followup = human();
        }
        if (player.number() == game.turn().currentPlayerNumber()) {
            // "If the executed character was being played by the current player, that player's turn ends, regardless
            // of whether his character was a human or Cylon."
            ops.endTurnEarly();
        }
        return followup;
    }

    // "He discards his hand of Skill and Mutiny Cards and his miracle token(s) (Quorum Cards in his hand are
    // unaffected)." The Quorum Cards given to his character go too, e.g. "Assign Mission Specialist". For an
    // Infiltrating Cylon Leader they go as the Infiltration ends (rule 6.2.3.5).
    private void discardCards() {
        val playerOps = ops.player(player.number());
        if (!event.handDiscarded()) {
            playerOps.discard(player.skillCards().cards().toArray(SkillCard[]::new));
        }
        playerOps.discard(player.mutinyCards().cards().toArray(MutinyCard[]::new));
        playerOps.loseMiracleTokens();
        ops.titles().discardQuorumCardsGivenTo(player.number());
    }

    // "If a player is a Cylon Leader, he has no Loyalty Cards to reveal": his Infiltration ends at the "Resurrection
    // Ship". Cylon Leaders hold no titles (rule 6.2.3.3).
    private Followup infiltratingLeader() {
        ops.player(player.number()).endInfiltration();
        return NONE;
    }

    // "Lose 1 morale", the character leaves the game, and the player discards his Loyalty Cards and chooses a new
    // character. If he is the Mutineer, the new character keeps the card.
    private Followup human() {
        val playerNumber = player.number();
        val character = player.character();
        val onNewCaprica = game.onNewCaprica(player);
        val playerOps = ops.player(playerNumber);
        val loyaltyCards = player.loyaltyCards().cards().stream().filter(card -> card != MUTINEER).toList();
        val finalFive = loyaltyCards.stream().filter(LoyaltyCard::isFinalFive).toList();
        val revealedGoals = player.loyaltyCards().revealedCards().stream()
                .filter(card -> card.personalGoalResource() != null)
                .toList();
        // "If all of the player's Loyalty Cards are "You Are Not a Cylon" cards, he reveals all of them" (rule 7.1): the
        // face down ones, as the Mutineer card lies face up.
        loyaltyCards.forEach(playerOps::revealLoyaltyCard);
        if (!event.withoutMoraleLoss() && ops.galactica().decreaseMorale(1) > 0) {
            ops.moraleLostToExecution(); // unless a "Preventative Policy" took the loss
        }
        val fragile = event.leftBehind() ? List.<Integer>of() : fragilePlayers();
        playerOps.removeCharacter();
        // A Final Five card the execution reveals resolves, then leaves the game (rule 5.4.1.2).
        playerOps.removeLoyaltyCardsFromGame(finalFive);
        playerOps.discardLoyaltyCards(loyaltyCards.stream().filter(card -> !card.isFinalFive()).toList());
        // "He discards all his Loyalty Cards", the Personal Goals he revealed before too.
        playerOps.discardLoyaltyCards(revealedGoals);
        // proven human, he discards his trauma tokens with them; a Cylon keeps his (rule 7.6)
        ops.trauma().discard(playerNumber, player.trauma());
        // left behind on New Caprica, he chooses no new character, so rule 7.2 doesn't apply (choices.md)
        if (!event.leftBehind() && Arrays.stream(Character.values()).noneMatch(c -> canBeSelected(game, c))) {
            // "If a human is executed and there are no available characters left to be selected, then the humans
            // immediately lose the game." (rule 7.2)
            return single(new CylonsWinEvent());
        }
        val followups = new ArrayList<Followup>();
        finalFive.forEach(card -> followups.add(finalFiveRevealed(game, playerNumber)));
        if (!event.leftBehind()) {
            followups.add(single(new PlayerDecisionEvent<>(playerNumber, SelectCharacterEvent.class)));
            followups.add(single(new FinishExecutionEvent(playerNumber, character, onNewCaprica)));
        }
        fragile.forEach(dee -> followups.add(single(new EmotionallyFragileEvent(dee))));
        return allOf(followups.toArray(Followup[]::new));
    }

    // "If morale is reduced to 2 by means of a human's execution, fully resolve that execution first, then resolve Dee's
    // execution." (Tim Uren in the BoardGameGeek FAQ)
    private List<Integer> fragilePlayers() {
        val fragile = game.players().stream()
                .map(PlayerView::number)
                .filter(number -> EmotionallyFragileEventProcessor.isTriggered(game, number))
                .toList();
        fragile.forEach(number -> ops.player(number).clearAbilityTrigger(EMOTIONALLY_FRAGILE));
        return fragile.stream().filter(number -> number != player.number()).toList();
    }

    // Each Final Five card revealed by an execution makes every player discard 2 Skill Cards, but the revealed Cylons
    // (rule 5.4.1.2). The executed player already discarded his hand, but a card "For Love" kept.
    public static Followup finalFiveRevealed(GameView game, int executedPlayerNumber) {
        return SimultaneousDiscards.of(game, playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .filter(other -> other.number() != executedPlayerNumber) // his character is gone
                .filter(PlayerView::isHuman)
                .filter(other -> !other.skillCards().isEmpty())
                .toList(), (other, kind) -> single(ForcedDiscards.discard(game, other, kind, 2)));
    }
}
