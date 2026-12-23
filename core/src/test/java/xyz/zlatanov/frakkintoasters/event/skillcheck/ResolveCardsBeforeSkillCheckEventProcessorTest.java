package xyz.zlatanov.frakkintoasters.event.skillcheck;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;
import java.util.stream.IntStream;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_2;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;

class ResolveCardsBeforeSkillCheckEventProcessorTest extends EventTestHarness<ResolveCardsBeforeSkillCheckEvent> {

    @BeforeEach
    void setUp() {
        player(1).character(CAVIL);
        player(2).character(KARA_STARBUCK_THRACE);
        player(3).character(SAMUEL_T_ANDERS);
        game.startSkillCheck(ADMIRALS_QUARTERS);
    }

    @Test
    void shouldFollowUpWithDestinyDeckWhenNoCardPlayed() {
        execute(new ResolveCardsBeforeSkillCheckEvent());
        assertFollowup(all(single(new PlayFromDestinyDeckEvent()), playCardsInto(), shuffleAndDivide()));
    }

    // The Chief of Staff is asked before any card goes into the check.
    @Test
    void theChiefOfStaffMayMakePoliticsCountPositive() {
        ops.titles().putInPlay(QuorumCard.ASSIGN_CHIEF_OF_STAFF, 2);

        execute(new ResolveCardsBeforeSkillCheckEvent());

        assertFollowup(all(one(new UseChiefOfStaffEvent(2), new NoOpEvent(2)), single(new PlayFromDestinyDeckEvent()),
                playCardsInto(), shuffleAndDivide()));
    }

    @Test
    void theChiefOfStaffIsNotAskedWhenPoliticsCountsPositiveAlready() {
        game.endSkillCheck();
        game.startSkillCheck(SkillCheckType.BRIG);
        ops.titles().putInPlay(QuorumCard.ASSIGN_CHIEF_OF_STAFF, 2);

        execute(new ResolveCardsBeforeSkillCheckEvent());

        assertFollowup(all(single(new PlayFromDestinyDeckEvent()), playCardsInto(), shuffleAndDivide()));
    }

    // Starting with the player to the left of the current player, and ending with the current player (rule 10.3.1).
    @Test
    void shouldLetEachPlayerPlayCardsIntoTheCheckFromTheLeftOfTheCurrentPlayer() {
        ops.changeCurrentPlayer(2);
        execute(new ResolveCardsBeforeSkillCheckEvent());
        assertFollowup(all(
                single(new PlayFromDestinyDeckEvent()),
                all(new PlayerDecisionEvent<>(3, PlayCardsIntoSkillCheckEvent.class),
                        new PlayerDecisionEvent<>(1, PlayCardsIntoSkillCheckEvent.class),
                        new PlayerDecisionEvent<>(2, PlayCardsIntoSkillCheckEvent.class)),
                shuffleAndDivide()));
    }

    @Test
    void shouldNotPlayFromDestinyDeckWhenGutsAndInitiativeIsInPlay() {
        addPlayedBefore(1, GUTS_AND_INITIATIVE);
        execute(new ResolveCardsBeforeSkillCheckEvent());
        assertFollowup(all(playCardsInto(), shuffleAndDivide()));
    }

    // "Each human player with 4 or less Skill Cards in hand may draw 2 Skill Cards."
    @Test
    void shouldLetHumansWith4CardsOrLessDraw2() {
        addPlayedBefore(1, SUPPORT_THE_PEOPLE);
        gainSkillCards(2, 4);
        gainSkillCards(3, 5);

        execute(new ResolveCardsBeforeSkillCheckEvent());

        assertFollowup(all(supportThePeople(2), moreCardsBefore(), single(new RevealCardsBeforeSkillCheckEvent())));
    }

    // "Eligible players receive two cards and then more interrupts can be played" (the BoardGameGeek FAQ's sequence): the
    // draws come once, and the check goes on after the second reveal.
    @Test
    void shouldLetThemDrawOnce() {
        addPlayedBefore(1, SUPPORT_THE_PEOPLE);
        ops.skillCheck().revealPlayedBefore();
        ops.skillCheck().revealPlayedBefore();

        execute(new ResolveCardsBeforeSkillCheckEvent());

        assertFollowup(all(single(new PlayFromDestinyDeckEvent()), playCardsInto(), shuffleAndDivide()));
    }

    @Test
    void shouldGoOnWhenNobodyMayDraw() {
        addPlayedBefore(1, SUPPORT_THE_PEOPLE);
        gainSkillCards(2, 5);
        gainSkillCards(3, 5);

        execute(new ResolveCardsBeforeSkillCheckEvent());

        assertFollowup(all(single(new PlayFromDestinyDeckEvent()), playCardsInto(), shuffleAndDivide()));
    }

    @Test
    void shouldOfferSupportThePeopleClockwiseFromTheCurrentPlayer() {
        ops.changeCurrentPlayer(3);
        addPlayedBefore(1, SUPPORT_THE_PEOPLE);

        execute(new ResolveCardsBeforeSkillCheckEvent());

        assertFollowup(all(supportThePeople(3), supportThePeople(2), moreCardsBefore(),
                single(new RevealCardsBeforeSkillCheckEvent())));
    }

    @Test
    void shouldCombineMultiplePlayedBeforeEffects() {
        addPlayedBefore(1, GUTS_AND_INITIATIVE);
        addPlayedBefore(3, SUPPORT_THE_PEOPLE);
        gainSkillCards(3, 5);

        execute(new ResolveCardsBeforeSkillCheckEvent());

        assertFollowup(all(supportThePeople(2), moreCardsBefore(), single(new RevealCardsBeforeSkillCheckEvent())));
    }

    private static Followup moreCardsBefore() {
        return single(new SimultaneousDecisionsEvent(List.of(
                new PlayerDecisionEvent<>(2, PlayCardsBeforeSkillCheckEvent.class),
                new PlayerDecisionEvent<>(3, PlayCardsBeforeSkillCheckEvent.class))));
    }

    private static Followup playCardsInto() {
        return all(
                new PlayerDecisionEvent<>(2, PlayCardsIntoSkillCheckEvent.class),
                new PlayerDecisionEvent<>(3, PlayCardsIntoSkillCheckEvent.class),
                new PlayerDecisionEvent<>(1, PlayCardsIntoSkillCheckEvent.class));
    }

    private static Followup shuffleAndDivide() {
        return single(new ShuffleAndDivideCardsEvent());
    }

    private static Followup supportThePeople(int playerNumber) {
        return one(new PlayerDecisionEvent<>(playerNumber, DrawSkillCardsEvent.class, DRAW_EXACTLY_2),
                new NoOpEvent(playerNumber));
    }

    private void addPlayedBefore(int playerNumber, SkillCardType skillCardType) {
        game.activeSkillCheck().playedBefore(playerNumber, List.of(new SkillCard(0, skillCardType)));
    }

    private void gainSkillCards(int playerNumber, int count) {
        player(playerNumber).gainSkillCards(IntStream.range(0, count)
                .mapToObj(i -> new SkillCard(0, AT_ANY_COST))
                .toArray(SkillCard[]::new));
    }

}