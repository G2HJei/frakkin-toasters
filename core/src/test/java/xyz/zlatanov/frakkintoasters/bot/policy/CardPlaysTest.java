package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.action.character.CagAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.DischargeOfAFirearmEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.PrimacyEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.SendAMessageEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.PresidentialPardonEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.BuildNukeEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.NegotiationEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.PreventivePolicyEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.RaptorSpecialistEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.RaptorSpecialistEvent.Choice;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.UnorthodoxPlanEvent;
import xyz.zlatanov.frakkintoasters.event.character.FastLearnerEvent;
import xyz.zlatanov.frakkintoasters.event.character.FastLearnerIntoCheckEvent;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.CAVIL;
import static xyz.zlatanov.frakkintoasters.state.character.Character.FELIX_GAETA;
import static xyz.zlatanov.frakkintoasters.state.character.Character.SHERMAN_DOC_COTTLE;

/**
 * What the cards and abilities are worth on the board as it stands ({@link CardPlays}, {@link ActionValues}).
 */
class CardPlaysTest extends PolicyHarness {

    private static final int GAETA  = 1;
    private static final int ROSLIN = 2;
    private static final int APOLLO = 4;
    private static final int COMMON = 1;

    private ActionValues values(int seat) {
        val situation = decide(seat, ActionEvent.class);
        return new ActionValues(situation, new Outcomes(situation));
    }

    private double value(int seat, Event event) {
        return values(seat).of(event);
    }

    private static SkillCard card(SkillCardType type) {
        return new SkillCard(COMMON, type);
    }

    private static Class<?> event(String cards, Enum<?> card) throws ClassNotFoundException {
        val name = Arrays.stream(card.name().split("_"))
                .map(word -> word.charAt(0) + word.substring(1).toLowerCase())
                .collect(Collectors.joining());
        return Class.forName(ActionEvent.class.getPackageName() + ".action." + cards + "." + name + "Event");
    }

    // The one-letter words too: "Make a Deal", "Send a Message".
    @Test
    void everyQuorumCardIsFoundByItsEvent() throws ClassNotFoundException {
        for (val card : QuorumCard.values()) {
            assertEquals(card, ActionValues.byName(QuorumCard.class, event("quorum", card)).orElseThrow());
        }
    }

    @Test
    void everyMutinyCardIsFoundByItsEvent() throws ClassNotFoundException {
        for (val card : MutinyCard.values()) {
            assertEquals(card, ActionValues.byName(MutinyCard.class, event("mutiny", card)).orElseThrow());
        }
    }

    @Test
    void aRepairIsWorthMoreTheMoreLocationsAreDamaged() {
        galacticaBoard.damage(ARMORY);
        val one = values(GAETA).repair(ARMORY);
        galacticaBoard.damage(RESEARCH_LAB).damage(COMMUNICATIONS);

        assertTrue(one > 0);
        assertTrue(values(GAETA).repair(ARMORY) > one);
        assertEquals(0, values(GAETA).repair(COMMAND));
    }

    // Only for a player with "Repair" in hand is a damaged location worth going to.
    @Test
    void aDamagedLocationIsWorthItsRepair() {
        galacticaBoard.damage(ARMORY).damage(RESEARCH_LAB).damage(COMMUNICATIONS);
        assertEquals(0, values(GAETA).location(ARMORY));

        hand(GAETA, card(SkillCardType.REPAIR));
        val values = values(GAETA);
        assertTrue(values.location(ARMORY) > 0);
        assertTrue(values.location(ARMORY) < values.repair(ARMORY), "less the card");

        hiddenCylon(GAETA);
        assertEquals(0, values(GAETA).location(ARMORY));
    }

    // "Specialized" forbids Cottle an Engineering Card's "Action:".
    @Test
    void whoMayNotPlayARepairGoesToNoDamagedLocationForIt() {
        galacticaBoard.damage(ARMORY).damage(RESEARCH_LAB).damage(COMMUNICATIONS);
        ops.player(GAETA).removeCharacter();
        player(GAETA).character(SHERMAN_DOC_COTTLE);
        hand(GAETA, card(SkillCardType.REPAIR));

        assertEquals(0, values(GAETA).location(ARMORY));
    }

    @Test
    void theHangarDeckIsWorthNothingWithoutAFighterToLaunch() {
        val unmanned = viperAt(GALACTICA_SPACE_4);
        galacticaBoard.reserves().stream().filter(HumanFighter.class::isInstance)
                .forEach(fighter -> ops.ship(fighter.id()).destroy());
        assertTrue(values(APOLLO).location(HANGAR_DECK) > 0, "the unmanned one in space");

        ops.ship(unmanned.id()).destroy();
        assertEquals(0, values(APOLLO).location(HANGAR_DECK));
        assertEquals(0, values(APOLLO).orderSpot(HANGAR_DECK));
    }

    // With nothing worth moving for, the seat waits where an "Executive Order" serves it.
    @Test
    void aSeatWithoutAnActionWaitsWhereAnExecutiveOrderServesIt() {
        assertTrue(values(ROSLIN).orderSpot(QUORUM_CHAMBER) > values(ROSLIN).orderSpot(RESEARCH_LAB));
        assertEquals(0, values(GAETA).orderSpot(QUORUM_CHAMBER));
        assertTrue(values(APOLLO).orderSpot(HANGAR_DECK) > values(APOLLO).orderSpot(COMMAND));

        assertEquals(0, values(GAETA).orderSpot(ARMORY));
        galacticaBoard.boardGalactica(centurion());
        assertTrue(values(GAETA).orderSpot(ARMORY) > 0);
    }

    @Test
    void aPardonIsForATrustedPrisoner() {
        moveTo(BRIG, FELIX_GAETA);
        val pardon = new PresidentialPardonEvent(ROSLIN, GAETA, COMMAND);
        looksAt(ROSLIN, GAETA);
        assertTrue(value(ROSLIN, pardon) > 0);

        hiddenCylon(GAETA);
        looksAt(ROSLIN, GAETA);
        assertTrue(value(ROSLIN, pardon) < 0);
    }

    @Test
    void aQuorumCardIsWorthMoreForAScarceResource() {
        val plenty = values(ROSLIN).plays().quorum(QuorumCard.FOOD_RATIONING, null);
        food(2);
        assertTrue(values(ROSLIN).plays().quorum(QuorumCard.FOOD_RATIONING, null) > plenty);
    }

    // "Send a Message" damages Galactica: a hidden Cylon plays it for that and calls it a bad card.
    @Test
    void aHiddenCylonPlaysAMutinyCardThatHurts() {
        val message = new SendAMessageEvent(GAETA, null);
        assertTrue(value(GAETA, message) < 0);

        hiddenCylon(GAETA);
        val values = values(GAETA);
        assertTrue(Scored.VISIBLE_HARM * values.of(message) + values.own(message) > 0);
    }

    // With one Mutiny Card in hand the next sends him to the "Brig": he is readier to play it.
    @Test
    void playingAMutinyCardIsWorthMoreWhenTheNextOneMeansTheBrig() {
        val message = new SendAMessageEvent(GAETA, null);
        val first = values(GAETA).own(message);
        player(GAETA).<MutinyCard>pile(PlayerPile.MUTINY).addOnTop(MutinyCard.SEND_A_MESSAGE);
        assertTrue(first > 0);
        assertTrue(values(GAETA).own(message) > first);
    }

    // Its basestar keeps the pursuit track where it is while no other Cylon ship is around.
    @Test
    void negotiationIsAHumansCardOnlyInClearSpace() {
        val negotiation = new NegotiationEvent(GAETA, card(SkillCardType.NEGOTIATION));
        assertTrue(value(GAETA, negotiation) > 0);

        raiderAt(GALACTICA_SPACE_1);
        assertTrue(value(GAETA, negotiation) < 0);
    }

    @Test
    void preventivePolicyIsKeptUntilAResourceIsCritical() {
        val policy = new PreventivePolicyEvent(GAETA, card(SkillCardType.PREVENTIVE_POLICY), Resource.FOOD);
        assertTrue(Double.isNaN(value(GAETA, policy)));

        food(2);
        assertTrue(value(GAETA, policy) > 0);

        hiddenCylon(GAETA);
        assertTrue(Double.isNaN(value(GAETA, policy)));
    }

    // The jump the next Crisis Card may bring spends fuel.
    @Test
    void preventivePolicySavesTheFuelOfTheNextJump() {
        val policy = new PreventivePolicyEvent(GAETA, card(SkillCardType.PREVENTIVE_POLICY), Resource.FUEL);
        assertTrue(Double.isNaN(value(GAETA, policy)));

        while (galacticaBoard.jumpPreparation() != JumpPreparation.MINUS_1) {
            galacticaBoard.advanceJumpPreparation();
        }
        assertTrue(value(GAETA, policy) > 0);
    }

    // A game starts with 2 nukes.
    @Test
    void aThirdNukeIsntBuilt() {
        val build = new BuildNukeEvent(GAETA, card(SkillCardType.BUILD_NUKE));
        assertTrue(Double.isNaN(value(GAETA, build)));

        game.discardNuke();
        assertTrue(value(GAETA, build) > 0);
    }

    @Test
    void raptorSpecialistBuildsAnAssaultRaptorWhileARaptorIsLeft() {
        val specialist = card(SkillCardType.RAPTOR_SPECIALIST);
        assertTrue(value(GAETA, new RaptorSpecialistEvent(GAETA, specialist, Choice.BUILD_ASSAULT_RAPTOR)) > 0);
        assertTrue(Double.isNaN(value(GAETA, new RaptorSpecialistEvent(GAETA, specialist, Choice.RETURN_RAPTOR))));
    }

    @Test
    void unorthodoxPlanTakesADamagedLocationsActionToo() {
        galacticaBoard.damage(RESEARCH_LAB);
        assertTrue(value(GAETA, new UnorthodoxPlanEvent(GAETA, card(SkillCardType.UNORTHODOX_PLAN), RESEARCH_LAB)) > 0);
    }

    @Test
    void aHumanShootsOnlyAPlayerHeKnowsToBeACylon() {
        val shot = new DischargeOfAFirearmEvent(GAETA, APOLLO);
        assertTrue(value(GAETA, shot) < 0);

        hiddenCylon(APOLLO);
        looksAt(GAETA, APOLLO);
        assertTrue(value(GAETA, shot) > 0);
    }

    // Apollo's "CAG" costs more at the start of the game than near its end.
    @Test
    void aOncePerGameAbilityCostsLessTheLaterItIs() {
        val early = values(APOLLO).own(new CagAbilityEvent(APOLLO));
        game.reachDestination(DestinationCard.ASTEROID_FIELD);
        game.reachDestination(DestinationCard.CYLON_AMBUSH);
        game.reachDestination(DestinationCard.CYLON_AMBUSH);

        assertTrue(early < 0);
        assertTrue(values(APOLLO).own(new CagAbilityEvent(APOLLO)) > early);
    }

    // "Fast Learner" draws three cards and then puts them into the check: it is paid for once.
    @Test
    void theStepsAfterAUseCostNothing() {
        val situation = decide(GAETA, ActionEvent.class);
        val outcomes = new Outcomes(situation);

        assertTrue(Miracles.keep(outcomes, new FastLearnerEvent(GAETA, SkillCardColor.POLITICS)) > 0);
        assertEquals(0, Miracles.keep(outcomes, new FastLearnerIntoCheckEvent(GAETA, List.of())));
    }

    // Cavil's basestar may damage the "Admiral's Quarters" or "FTL Control" "End the Chase" asks for.
    @Test
    void aCylonLeaderWeighsHisAbilityByHisMotives() {
        player(GAETA).removeCharacter();
        player(GAETA).character(CAVIL);
        val basestar = new PrimacyEvent(GAETA, null, false);
        player(GAETA).motiveCards().addOnTop(MotiveCard.HARVEST_THEIR_RESOURCES);
        assertEquals(0, values(GAETA).own(basestar));

        player(GAETA).motiveCards().addOnTop(MotiveCard.END_THE_CHASE);
        assertTrue(values(GAETA).own(basestar) > 0);

        galacticaBoard.damage(FTL_CONTROL);
        assertEquals(0, values(GAETA).own(basestar));
    }
}
