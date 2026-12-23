package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.FollowupUtils;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.character.BlindDevotionEventProcessor;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.List;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.eachPlayerFromTheLeft;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.ASSIGN_CHIEF_OF_STAFF;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.FAST_LEARNER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.POLITICS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.GUTS_AND_INITIATIVE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.SUPPORT_THE_PEOPLE;

public class ResolveCardsBeforeSkillCheckEventProcessor extends EventProcessor<ResolveCardsBeforeSkillCheckEvent> {

    @Override
    public Followup process() {
        val draws = supportThePeople();
        if (draws.isEmpty()) {
            return intoTheCheck();
        }
        // More cards may be played before the check then (the BoardGameGeek FAQ's sequence), whose reveal brings the check
        // back here.
        draws.add(FollowupUtils.cardsBeforeSkillCheck(game));
        draws.add(single(new RevealCardsBeforeSkillCheckEvent()));
        return allOf(draws.toArray(Followup[]::new));
    }

    // "Each human player with 4 or less Skill Cards in hand may draw 2 Skill Cards."
    private List<Followup> supportThePeople() {
        val draws = new ArrayList<Followup>();
        if (!cardInPlay(SUPPORT_THE_PEOPLE) || game.activeSkillCheck().timesRevealed() > 1) {
            return draws;
        }
        playersFrom(game, game.turn().currentPlayerNumber()).stream()
                .filter(PlayerView::isHuman)
                .filter(p -> p.skillCards().size() <= 4)
                .map(PlayerView::number)
                .map(n -> one(
                        new PlayerDecisionEvent<>(n, DrawSkillCardsEvent.class, EventConstraint.DRAW_EXACTLY_2),
                        new NoOpEvent(n)))
                .forEach(draws::add);
        return draws;
    }

    private Followup intoTheCheck() {
        showFastLearnersCards();
        val followUps = new ArrayList<Followup>();
        // The Chief of Staff may use the card before any card is added to the check, when Politics doesn't count
        // positive already.
        game.quorumCardHolder(ASSIGN_CHIEF_OF_STAFF)
                .filter(holder -> UseChiefOfStaffEventProcessor.canUse(game))
                .map(holder -> one(new UseChiefOfStaffEvent(holder), new NoOpEvent(holder)))
                .ifPresent(followUps::add);
        if (!cardInPlay(GUTS_AND_INITIATIVE)) {
            followUps.add(single(new PlayFromDestinyDeckEvent()));
        }
        // Only the players who may put a card in are asked, e.g. not Aaron Doral in another player's Action step.
        followUps.add(eachPlayerFromTheLeft(game, PlayCardsIntoSkillCheckEvent.class,
                player -> PlayCardsIntoSkillCheckEventProcessor.maxCards(game, player) > 0));
        // "Blind Devotion": once every card is in, before they are revealed.
        followUps.add(BlindDevotionEventProcessor.offer(game));
        followUps.add(single(new ShuffleAndDivideCardsEvent()));
        return allOf(followUps.toArray(Followup[]::new)); // the offers nobody can take are NONE
    }

    // They went in before the "Investigative Committee" was revealed, and lie face up as the cards anyone plays in.
    private void showFastLearnersCards() {
        val cards = game.activeSkillCheck().cards().cards();
        if (game.activeSkillCheck().investigated() && !cards.isEmpty()) {
            game.players().stream()
                    .filter(player -> player.hasAbility(FAST_LEARNER))
                    .findFirst()
                    .ifPresent(dee -> ops.skillCheck().show(dee.number(), cards));
        }
    }

    private boolean cardInPlay(SkillCardType skillCardType) {
        return game.activeSkillCheck()
                .playedBeforeSkillCheck()
                .stream()
                .map(SkillCard::type)
                .anyMatch(skillCardType::equals);
    }
}
