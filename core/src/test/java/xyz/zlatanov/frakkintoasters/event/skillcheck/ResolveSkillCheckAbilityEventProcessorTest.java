package xyz.zlatanov.frakkintoasters.event.skillcheck;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import xyz.zlatanov.frakkintoasters.EventTestHarness;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact.AbilityResolved;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact.CardRemoved;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact.CardsPlaced;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.*;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheck;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.state.character.Character.KARA_STARBUCK_THRACE;
import static xyz.zlatanov.frakkintoasters.state.character.Character.WILLIAM_ADAMA;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.PILOTING;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile.MATCHING;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckPile.NON_MATCHING;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.WATER_SABOTAGED;

class ResolveSkillCheckAbilityEventProcessorTest extends EventTestHarness<ResolveSkillCheckAbilityEvent> {

    SkillCheck skillCheck;

    @BeforeEach
    void setUp() {
        player(1).character(KARA_STARBUCK_THRACE);
        skillCheck = game.startSkillCheck(ADMIRALS_QUARTERS);
    }

    public static Stream<Arguments> shouldFollowupWithTheAbilityOfTheCard() {
        return Stream.of(
                arguments(DOGFIGHT, single(new PlayerDecisionEvent<>(1, DogfightEvent.class))),
                arguments(FORCE_THEIR_HAND, single(new PlayerDecisionEvent<>(1, ForceTheirHandEvent.class))),
                arguments(QUICK_THINKING, single(new PlayerDecisionEvent<>(1, QuickThinkingEvent.class))),
                arguments(A_BETTER_MACHINE, single(new ABetterMachineEvent())),
                arguments(BAIT, single(new BaitEvent())),
                arguments(DRADIS_CONTACT, single(new DradisContactEvent())),
                arguments(EXPLOIT_A_WEAKNESS, single(new PlayerDecisionEvent<>(1, ExploitAWeaknessEvent.class))),
                arguments(PERSONAL_VICES, single(new PersonalVicesEvent())),
                arguments(VIOLENT_OUTBURSTS, single(new ViolentOutburstsEvent())),
                arguments(RED_TAPE, single(new RedTapeEvent())),
                arguments(TRUST_INSTINCTS, single(new TrustInstinctsEvent()))
        );
    }

    @ParameterizedTest
    @MethodSource
    void shouldFollowupWithTheAbilityOfTheCard(SkillCardType type, Followup expected) {
        inTheCheck(type);

        execute(new ResolveSkillCheckAbilityEvent(type));

        assertFollowup(expected);
    }

    // The strength and result read these later.
    @ParameterizedTest
    @EnumSource(names = {"IRON_WILL", "INSTALL_UPGRADES", "ALL_HANDS_ON_DECK", "ESTABLISH_NETWORK"})
    void shouldOnlyRecordTheAbilitiesWithoutAnEvent(SkillCardType type) {
        inTheCheck(type);

        execute(new ResolveSkillCheckAbilityEvent(type));

        assertEquals(List.of(type), skillCheck.resolvedAbilities());
    }

    @Test
    void shouldRecordTheAbilityAsResolved() {
        inTheCheck(RED_TAPE);

        execute(new ResolveSkillCheckAbilityEvent(RED_TAPE));

        assertFollowup(new RedTapeEvent());
        assertEquals(List.of(new AbilityResolved(RED_TAPE)), journal.facts());
    }

    // "For each skill card in this check with a strength of 0, add 1": those cards are matching, after the cards there.
    @Test
    void allHandsOnDeckPutsTheCardsOfStrength0OnTheMatchingPile() {
        skillCheck.zeroStrength(PILOTING); // "Blind Devotion"
        skillCheck.matchingPile().addOnTop(List.of(new SkillCard(0, ALL_HANDS_ON_DECK), new SkillCard(3, LAUNCH_SCOUT)));
        skillCheck.nonMatchingPile().addOnTop(List.of(
                new SkillCard(0, RED_TAPE), new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(4, COMBAT_VETERAN)));

        execute(new ResolveSkillCheckAbilityEvent(ALL_HANDS_ON_DECK));

        assertEquals(List.of(new SkillCard(0, ALL_HANDS_ON_DECK), new SkillCard(3, LAUNCH_SCOUT), new SkillCard(0, RED_TAPE),
                new SkillCard(4, COMBAT_VETERAN)), skillCheck.matchingPile().cards());
        assertEquals(List.of(new SkillCard(1, CONSOLIDATE_POWER)), skillCheck.nonMatchingPile().cards());
        assertEquals(List.of(
                new AbilityResolved(ALL_HANDS_ON_DECK),
                new CardRemoved(new SkillCard(0, RED_TAPE), null),
                new CardsPlaced(MATCHING, List.of(new SkillCard(0, RED_TAPE)), false),
                new CardRemoved(new SkillCard(4, COMBAT_VETERAN), null),
                new CardsPlaced(MATCHING, List.of(new SkillCard(4, COMBAT_VETERAN)), false)), journal.facts());
    }

    // Establish Network doubles an Engineering card of strength 1, which then no longer counts positive for "Inspirational
    // Leader": it goes back to the non-matching pile.
    @Test
    void establishNetworkMovesADoubled1OffTheMatchingPileForWilliamAdama() {
        player(2).character(WILLIAM_ADAMA);
        game.turn().currentPlayerNumber(2);
        game.endSkillCheck();
        skillCheck = game.startSkillCheck(WATER_SABOTAGED); // politics, leadership and tactics
        skillCheck.matchingPile().addOnTop(List.of(new SkillCard(1, COMBAT_VETERAN), new SkillCard(1, REPAIR)));
        skillCheck.nonMatchingPile().addOnTop(new SkillCard(0, ESTABLISH_NETWORK));

        execute(new ResolveSkillCheckAbilityEvent(ESTABLISH_NETWORK));

        assertEquals(List.of(new SkillCard(1, COMBAT_VETERAN)), skillCheck.matchingPile().cards());
        assertEquals(List.of(new SkillCard(0, ESTABLISH_NETWORK), new SkillCard(1, REPAIR)), skillCheck.nonMatchingPile().cards());
        assertEquals(List.of(
                new AbilityResolved(ESTABLISH_NETWORK),
                new CardRemoved(new SkillCard(1, REPAIR), null),
                new CardsPlaced(NON_MATCHING, List.of(new SkillCard(1, REPAIR)), false)), journal.facts());
        // Combat Veteran 1 counts positive, Repair 2 negative
        assertEquals(1 - 2, TotalSkillCheckStrengthEventProcessor.strength(game));
    }

    @Test
    void shouldNotFollowupForceTheirHandWhenCurrentPlayerNonHuman() {
        revealCylon();
        inTheCheck(FORCE_THEIR_HAND);

        execute(new ResolveSkillCheckAbilityEvent(FORCE_THEIR_HAND));

        assertEquals(List.of(FORCE_THEIR_HAND), skillCheck.resolvedAbilities());
    }

    @Test
    void shouldAskForProtectTheFleetWith3PilotingStrengthInTheCheck() {
        inTheCheck(PROTECT_THE_FLEET);
        skillCheck.nonMatchingPile().addOnTop(new SkillCard(3, MAXIMUM_FIREPOWER));

        execute(new ResolveSkillCheckAbilityEvent(PROTECT_THE_FLEET));

        assertFollowup(single(new PlayerDecisionEvent<>(1, ProtectTheFleetEvent.class)));
    }

    @Test
    void shouldNotAskForProtectTheFleetWithLessPilotingStrength() {
        inTheCheck(PROTECT_THE_FLEET);
        skillCheck.nonMatchingPile().addOnTop(new SkillCard(2, MAXIMUM_FIREPOWER));

        execute(new ResolveSkillCheckAbilityEvent(PROTECT_THE_FLEET));

        assertFollowup(Followup.NONE);
    }

    @Test
    void shouldNotResolveAnAbilityTwiceInACheck() {
        inTheCheck(RED_TAPE);
        skillCheck.resolved(RED_TAPE);

        assertInvalid(new ResolveSkillCheckAbilityEvent(RED_TAPE));
    }

    @Test
    void shouldNotResolveTheAbilityOfACardNotInTheCheck() {
        assertInvalid(new ResolveSkillCheckAbilityEvent(RED_TAPE));
    }

    @Test
    void shouldNotResolveACardWithoutAnAbility() {
        inTheCheck(REPAIR);

        assertInvalid(new ResolveSkillCheckAbilityEvent(REPAIR));
    }

    @Test
    void shouldNotResolveNothing() {
        assertInvalid(new ResolveSkillCheckAbilityEvent(null));
    }

    // on the pile it belongs on, where a resolved ability leaves it
    private void inTheCheck(SkillCardType type) {
        SkillCard card = new SkillCard(0, type);
        skillCheck.pile(skillCheck.pileOf(card, false)).addOnTop(card);
    }
}
