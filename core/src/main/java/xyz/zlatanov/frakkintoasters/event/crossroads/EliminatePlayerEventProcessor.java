package xyz.zlatanov.frakkintoasters.event.crossroads;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextPresidentEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEventProcessor;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;

import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;

import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.MUTINEER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterType.CYLON_LEADER;

public class EliminatePlayerEventProcessor extends EventProcessor<EliminatePlayerEvent> {

    private PlayerView eliminated;

    @Override
    protected void init() {
        eliminated = isPlayer(event.eliminatedPlayerNumber()) ? game.player(event.eliminatedPlayerNumber()) : null;
    }

    @Override
    protected boolean isValid() {
        return eliminated != null && eliminated.character() != null;
    }

    // His execution's steps (rule 15.4.1.1) without a new character, nor a Cylon's move to the "Resurrection Ship".
    @Override
    public Followup process() {
        val number = eliminated.number();
        val character = eliminated.character();
        val playerOps = ops.player(number);
        val followups = new ArrayList<Event>();
        // his Skill, Quorum, Mutiny and Super Crisis Cards, his miracle tokens and his trauma (choices.md)
        playerOps.discard(eliminated.skillCards().cards().toArray(SkillCard[]::new));
        playerOps.discard(eliminated.mutinyCards().cards().toArray(MutinyCard[]::new));
        eliminated.quorumCards().cards().forEach(playerOps::discardHeldQuorumCard);
        eliminated.superCrisisCards().cards().forEach(playerOps::discardSuperCrisisCard);
        playerOps.loseMiracleTokens();
        ops.titles().discardQuorumCardsGivenTo(number);
        ops.trauma().discard(number, eliminated.trauma());
        if (character.type() != CYLON_LEADER && eliminated.isHuman()) {
            val cylonCard = eliminated.loyaltyCards().cards().stream().filter(LoyaltyCard::isCylon).findFirst();
            if (cylonCard.isPresent()) {
                playerOps.revealLoyaltyCard(cylonCard.get()); // an unrevealed Cylon reveals as an executed one would
            } else {
                followups.addAll(human());
            }
        }
        playerOps.removeCharacter();
        playerOps.eliminate();
        if (number == game.turn().currentPlayerNumber()) {
            ops.endTurnEarly(); // the turn goes on from the next player's (rule 15.4.1 step 6)
        }
        // his titles pass on, past him (rules 4.4, 15.4.1.1); with no human left nobody takes them, as the Cylons win
        // when the Trial ends (choices.md)
        if (game.players().stream().noneMatch(PlayerView::isHuman)) {
            return followups.isEmpty() ? NONE : all(followups.toArray(Event[]::new));
        }
        if (game.president() == character) {
            followups.add(new DetermineNextPresidentEvent());
        }
        if (game.admiral() == character) {
            followups.add(new DetermineNextAdmiralEvent());
        }
        if (game.cag() == character) {
            followups.add(new DetermineNextCagEvent());
        }
        return followups.isEmpty() ? NONE : all(followups.toArray(Event[]::new));
    }

    // As an executed human: his Loyalty Cards revealed and discarded, a Final Five card resolving first and leaving the
    // game, and -1 morale (rules 5.4.1.2, 7.1).
    private java.util.List<Event> human() {
        val playerOps = ops.player(eliminated.number());
        val loyaltyCards = eliminated.loyaltyCards().cards().stream().filter(card -> card != MUTINEER).toList();
        val finalFive = loyaltyCards.stream().filter(LoyaltyCard::isFinalFive).toList();
        loyaltyCards.forEach(playerOps::revealLoyaltyCard);
        if (ops.galactica().decreaseMorale(1) > 0) {
            ops.moraleLostToExecution();
        }
        playerOps.removeLoyaltyCardsFromGame(finalFive);
        playerOps.discardLoyaltyCards(loyaltyCards.stream().filter(card -> !card.isFinalFive()).toList());
        val followups = new ArrayList<Event>();
        finalFive.forEach(card -> followups.addAll(ExecuteEventProcessor.finalFiveRevealed(game, eliminated.number())));
        return followups;
    }
}
