package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheck;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.MutinyCard.FEED_THE_PEOPLE;
import static xyz.zlatanov.frakkintoasters.state.card.MutinyCard.PANIC;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.PILOTING;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.ADMIRALS_QUARTERS;

class SkillCheckAbilityOrderTest extends TestHarness {

    SkillCheck skillCheck;

    @BeforeEach
    void setUp() {
        checkWith(KARA_STARBUCK_THRACE, SAUL_TIGH, LAURA_ROSLIN);
    }

    @Test
    void theFixedOrderHoldsEveryAbilityButTrustInstinctsOnce() {
        val abilities = Arrays.stream(SkillCardType.values())
                .filter(type -> type.hasSkillCheckAbility() && type != TRUST_INSTINCTS)
                .collect(Collectors.toSet());

        assertEquals(abilities, Set.copyOf(SkillCheckAbilityOrder.FIXED));
        assertEquals(abilities.size(), SkillCheckAbilityOrder.FIXED.size());
    }

    @Test
    void abilitiesThatChangeNothingForEachOtherResolveInTheFixedOrder() {
        val left = new ArrayList<>(List.of(DRADIS_CONTACT, BAIT, PERSONAL_VICES, A_BETTER_MACHINE, VIOLENT_OUTBURSTS,
                EXPLOIT_A_WEAKNESS, INSTALL_UPGRADES, ESTABLISH_NETWORK, PROTECT_THE_FLEET, IRON_WILL, ALL_HANDS_ON_DECK));
        val resolved = new ArrayList<SkillCardType>();
        while (!left.isEmpty()) {
            val next = SkillCheckAbilityOrder.next(game, left);
            assertEquals(1, next.size());
            resolved.addAll(next);
            left.removeAll(next);
        }

        assertEquals(List.of(ALL_HANDS_ON_DECK, IRON_WILL, PROTECT_THE_FLEET, ESTABLISH_NETWORK, INSTALL_UPGRADES,
                EXPLOIT_A_WEAKNESS, VIOLENT_OUTBURSTS, A_BETTER_MACHINE, PERSONAL_VICES, BAIT, DRADIS_CONTACT), resolved);
    }

    @Test
    void theCurrentPlayerAlwaysPlacesTrustInstinctsAmongOtherAbilities() {
        for (val other : SkillCheckAbilityOrder.FIXED) {
            assertAsked(TRUST_INSTINCTS, other);
        }
        assertNext(TRUST_INSTINCTS, TRUST_INSTINCTS);
    }

    @Test
    void quickThinkingMayTakeACardOfStrength3OrLess() {
        inTheCheck(new SkillCard(0, QUICK_THINKING), new SkillCard(4, VIOLENT_OUTBURSTS));
        assertNext(QUICK_THINKING, VIOLENT_OUTBURSTS, QUICK_THINKING);

        inTheCheck(new SkillCard(3, A_BETTER_MACHINE));
        assertAsked(QUICK_THINKING, VIOLENT_OUTBURSTS);
    }

    @Test
    void redTapeDiscardsExploitAWeakness() {
        inTheCheck(new SkillCard(0, RED_TAPE), new SkillCard(0, IRON_WILL), new SkillCard(5, EXPLOIT_A_WEAKNESS));

        assertAsked(RED_TAPE, EXPLOIT_A_WEAKNESS);
        assertNext(RED_TAPE, IRON_WILL, RED_TAPE); // "Exploit a Weakness" resolved already
    }

    @Test
    void redTapeDiscardsThePilotingStrengthOfProtectTheFleet() {
        inTheCheck(new SkillCard(4, MAXIMUM_FIREPOWER), new SkillCard(6, BUILD_NUKE));
        assertNext(RED_TAPE, PROTECT_THE_FLEET, RED_TAPE);

        inTheCheck(new SkillCard(5, MAXIMUM_FIREPOWER));
        assertAsked(RED_TAPE, PROTECT_THE_FLEET);
        assertNext(RED_TAPE, IRON_WILL, RED_TAPE);

        skillCheck.zeroStrength(PILOTING); // "Blind Devotion"
        assertNext(RED_TAPE, PROTECT_THE_FLEET, RED_TAPE);
    }

    @Test
    void dogfightRemovesACardForAFighterToDamage() {
        assertAsked(DOGFIGHT, IRON_WILL);

        noFightersInTheReserves();
        assertNext(IRON_WILL, DOGFIGHT, IRON_WILL);

        viperMarkVIIAt(GALACTICA_SPACE_1);
        assertAsked(DOGFIGHT, IRON_WILL);
    }

    @Test
    void redTapeMayDiscardTheCardAHumanPlaysForForceTheirHand() {
        assertNext(RED_TAPE, FORCE_THEIR_HAND, RED_TAPE);

        player(1).skillCards().addOnTop(new SkillCard(5, TEST_THE_LIMITS));
        assertAsked(FORCE_THEIR_HAND, RED_TAPE);
        assertNext(FORCE_THEIR_HAND, IRON_WILL, FORCE_THEIR_HAND);

        revealCylon();
        assertNext(RED_TAPE, FORCE_THEIR_HAND, RED_TAPE);
    }

    @Test
    void moralDilemmaMayDiscardTheCardsForForceTheirHand() {
        checkWith(LEE_ADAMA, SAUL_TIGH, LAURA_ROSLIN);
        assertNext(FORCE_THEIR_HAND, EXPLOIT_A_WEAKNESS, FORCE_THEIR_HAND);

        player(1).skillCards().addOnTop(new SkillCard(1, REPAIR));
        assertAsked(FORCE_THEIR_HAND, EXPLOIT_A_WEAKNESS);

        checkWith(KARA_STARBUCK_THRACE, LEE_ADAMA, LAURA_ROSLIN);
        player(1).skillCards().addOnTop(new SkillCard(1, REPAIR));
        assertNext(FORCE_THEIR_HAND, EXPLOIT_A_WEAKNESS, FORCE_THEIR_HAND);
    }

    @Test
    void personalVicesGivesAHumanTheCardForForceTheirHand() {
        assertAsked(FORCE_THEIR_HAND, PERSONAL_VICES);

        revealCylon();
        assertNext(FORCE_THEIR_HAND, PERSONAL_VICES, FORCE_THEIR_HAND);
    }

    @ParameterizedTest
    @EnumSource(names = {"BAIT", "DRADIS_CONTACT"})
    void protectTheFleetMayMeetTheShipsAnotherAbilityPlaces(SkillCardType placing) {
        inTheCheck(new SkillCard(2, EVASIVE_MANOEUVRES), new SkillCard(4, REPAIR));
        assertNext(PROTECT_THE_FLEET, placing, PROTECT_THE_FLEET);

        inTheCheck(new SkillCard(1, EVASIVE_MANOEUVRES));
        assertAsked(PROTECT_THE_FLEET, placing);

        skillCheck.zeroStrength(PILOTING); // "Blind Devotion"
        assertNext(PROTECT_THE_FLEET, placing, PROTECT_THE_FLEET);
    }

    @Test
    void nothingMeetsInSpaceWhileGalacticaIsAway() {
        inTheCheck(new SkillCard(3, MAXIMUM_FIREPOWER));
        ops.newCaprica().start();

        assertNext(PROTECT_THE_FLEET, BAIT, PROTECT_THE_FLEET);
    }

    // His viper is back in the "Reserves", where "Protect the Fleet" may launch it.
    @Test
    void violentOutburstsTakesAPilotOutOfHisViper() {
        inTheCheck(new SkillCard(3, MAXIMUM_FIREPOWER));
        assertNext(PROTECT_THE_FLEET, VIOLENT_OUTBURSTS, PROTECT_THE_FLEET);

        ops.player(1).pilot(viperAt(GALACTICA_SPACE_1).id());
        assertAsked(PROTECT_THE_FLEET, VIOLENT_OUTBURSTS);
    }

    @Test
    void aMutinyCardThatSendsAPilotToTheBrigTakesHimOutOfHisViper() {
        inTheCheck(new SkillCard(3, MAXIMUM_FIREPOWER));
        ops.player(1).pilot(viperAt(GALACTICA_SPACE_1).id());
        assertNext(PROTECT_THE_FLEET, PERSONAL_VICES, PROTECT_THE_FLEET);
        assertNext(PROTECT_THE_FLEET, EXPLOIT_A_WEAKNESS, PROTECT_THE_FLEET);
        assertAsked(PROTECT_THE_FLEET, PERSONAL_VICES, EXPLOIT_A_WEAKNESS); // his second

        player(1).mutinyCards().addOnTop(PANIC);
        assertAsked(PROTECT_THE_FLEET, PERSONAL_VICES);
        assertAsked(PROTECT_THE_FLEET, FORCE_THEIR_HAND);
        assertAsked(PROTECT_THE_FLEET, EXPLOIT_A_WEAKNESS);
    }

    // The current player may name any human for "Exploit a Weakness", but draws the card of "Personal Vices" himself.
    @Test
    void exploitAWeaknessMaySendAnotherPilotToTheBrig() {
        checkWith(KARA_STARBUCK_THRACE, LOUANNE_KAT_KATRAINE, LAURA_ROSLIN);
        inTheCheck(new SkillCard(3, MAXIMUM_FIREPOWER));
        ops.player(2).pilot(viperAt(GALACTICA_SPACE_1).id());
        player(2).mutinyCards().addOnTop(FEED_THE_PEOPLE);

        assertAsked(PROTECT_THE_FLEET, EXPLOIT_A_WEAKNESS);
        assertNext(PROTECT_THE_FLEET, PERSONAL_VICES, PROTECT_THE_FLEET);
        assertNext(PROTECT_THE_FLEET, VIOLENT_OUTBURSTS, PROTECT_THE_FLEET);
    }

    // He boards the viper "Protect the Fleet" launches from "Sickbay", and leaves it for "Sickbay" if he boarded before.
    @Test
    void violentOutburstsMovesTheAlertViperPilot() {
        checkWith(LEE_APOLLO_ADAMA, SAUL_TIGH, LAURA_ROSLIN);
        inTheCheck(new SkillCard(3, MAXIMUM_FIREPOWER));
        assertAsked(PROTECT_THE_FLEET, VIOLENT_OUTBURSTS);

        moveTo(BRIG, LEE_APOLLO_ADAMA);
        assertNext(PROTECT_THE_FLEET, VIOLENT_OUTBURSTS, PROTECT_THE_FLEET);
    }

    @Test
    void moralDilemmaMayDiscardTheTreacheryCardOfPersonalVices() {
        assertNext(EXPLOIT_A_WEAKNESS, PERSONAL_VICES, EXPLOIT_A_WEAKNESS);

        checkWith(KARA_STARBUCK_THRACE, SAUL_TIGH, LEE_ADAMA);
        assertAsked(EXPLOIT_A_WEAKNESS, PERSONAL_VICES);
        assertNext(EXPLOIT_A_WEAKNESS, BAIT, EXPLOIT_A_WEAKNESS);
    }

    @Test
    void aBetterMachineAndPersonalVicesShareTheLastTreacheryCards() {
        treacheryDeck.clear();
        discardTreachery(4);
        assertAsked(A_BETTER_MACHINE, PERSONAL_VICES);

        discardTreachery(1);
        assertNext(A_BETTER_MACHINE, PERSONAL_VICES, A_BETTER_MACHINE); // 2 and one for each of the 3 humans
    }

    private void checkWith(Character... characters) {
        setUpGame();
        for (int i = 0; i < characters.length; i++) {
            player(i + 1).character(characters[i]);
            moveTo(COMMAND, characters[i]);
        }
        skillCheck = game.startSkillCheck(ADMIRALS_QUARTERS);
    }

    private void discardTreachery(int cards) {
        for (int i = 0; i < cards; i++) {
            game.decks().discard(new SkillCard(0, BAIT));
        }
    }

    private void inTheCheck(SkillCard... cards) {
        skillCheck.nonMatchingPile().addOnTop(List.of(cards));
    }

    private void noFightersInTheReserves() {
        while (galacticaBoard.removeFromReserves(Viper.class).isPresent()) {
            // until none is left
        }
        while (galacticaBoard.removeFromReserves(AssaultRaptor.class).isPresent()) {
            // until none is left
        }
    }

    private void assertAsked(SkillCardType... left) {
        assertEquals(List.of(left), SkillCheckAbilityOrder.next(game, List.of(left)));
    }

    private void assertNext(SkillCardType expected, SkillCardType... left) {
        assertEquals(List.of(expected), SkillCheckAbilityOrder.next(game, List.of(left)));
    }
}
