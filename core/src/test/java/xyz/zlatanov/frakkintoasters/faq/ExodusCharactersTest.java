package xyz.zlatanov.frakkintoasters.faq;

import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.JumpingTheFleetEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.SkilledPoliticianChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.SkilledPoliticianEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AssignMissionSpecialistEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ExecutePrisonerEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.InspirationalSpeechEvent;
import xyz.zlatanov.frakkintoasters.event.ally.ConsiderQuorumCardsEvent;
import xyz.zlatanov.frakkintoasters.event.ally.TakeQuorumCardEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.event.character.AdaptableEvent;
import xyz.zlatanov.frakkintoasters.event.character.MementoEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.FirstRerollEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.location.colonialone.QuorumChamberEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class ExodusCharactersTest extends FaqHarness {

    // "After the die is rolled either character's player may reroll the die. If both wish to, the current player ... decides
    // who has the first opportunity ... if one of the two players rerolls the die, the other will still have an opportunity to
    // reroll the die after that."
    @Test
    void gaetaMayRerollTheFtlRollHeloRerolled() {
        newGame(3);
        seat(1, KARL_HELO_AGATHON, FTL_CONTROL);
        seat(2, FELIX_GAETA, COMMAND);
        seat(3, SAUL_TIGH, COMMAND);
        admiral(3);
        setUp(ops -> {
            ops.galactica().increaseJumpPreparation();
            ops.galactica().increaseJumpPreparation();
            ops.galactica().increaseJumpPreparation();
        });
        rolls(1, 2, 7);

        run(new FTLControlEvent(1));

        submit(1, UseRollAbilityEvent.use(1, CharacterAbility.ECO_OFFICER));
        submit(2, UseRollAbilityEvent.use(2, CharacterAbility.FTL_OPERATOR));
        choose(1, new FirstRerollEvent(CharacterAbility.ECO_OFFICER));
        assertEquals(2, asked());
        submit(2, UseRollAbilityEvent.use(2, CharacterAbility.FTL_OPERATOR));

        assertEquals(0, rollsLeft());
        assertEquals(7, game().turn().dieRoll().result());
    }

    // "Each Quorum Card has an action listed on it. Anytime that action is resolved, Tory Foster may use her "Adaptable"
    // ability."
    @Test
    void adaptableFollowsAQuorumCardPlayedAtTheQuorumChamber() {
        toryAt(COMMAND);
        seat(1, LAURA_ROSLIN, QUORUM_CHAMBER);
        president(1);
        quorum(QuorumCard.INSPIRATIONAL_SPEECH);
        hand(1, card(1, REPAIR), card(1, REPAIR)); // for "Terminal Illness"
        rolls(8);

        run(new QuorumChamberEvent(1));
        submit(1, new DiscardSkillCardsEvent(1, List.of(card(1, REPAIR), card(1, REPAIR))));
        submit(1, new InspirationalSpeechEvent(1));
        passUntil(AdaptableEvent.class);

        assertEquals(2, asked());
    }

    @Test
    void adaptableFollowsSkilledPolitician() {
        toryAt(COMMAND);
        seat(1, LAURA_ROSLIN, ADMINISTRATION);
        setUp(ops -> ops.player(1).gainMiracleToken());
        stack(QUORUM, QuorumCard.INSPIRATIONAL_SPEECH, QuorumCard.FOOD_RATIONING, QuorumCard.ARREST_ORDER, QuorumCard.RELEASE_CYLON_MUGSHOTS);
        rolls(8);

        run(new SkilledPoliticianEvent(1));
        choose(1, new SkilledPoliticianChoiceEvent(1, QuorumCard.INSPIRATIONAL_SPEECH,
                List.of(QuorumCard.FOOD_RATIONING, QuorumCard.ARREST_ORDER, QuorumCard.RELEASE_CYLON_MUGSHOTS)));
        submit(1, new InspirationalSpeechEvent(1));
        passUntil(AdaptableEvent.class);

        assertEquals(2, asked());
    }

    @Test
    void adaptableFollowsAaronDoralsAlly() {
        newGame(3, ObjectiveCard.IONIAN_NEBULA);
        seat(1, SAUL_TIGH, ADMINISTRATION);
        seat(2, TORY_FOSTER, COMMAND);
        seat(3, CHIEF_GALEN_TYROL, HANGAR_DECK);
        stack(QUORUM, QuorumCard.INSPIRATIONAL_SPEECH, QuorumCard.FOOD_RATIONING, QuorumCard.ARREST_ORDER);
        rolls(8);

        run(new ConsiderQuorumCardsEvent(1));
        choose(1, options().stream()
                .filter(option -> option instanceof Followup.Single(TakeQuorumCardEvent take)
                        && take.card() == QuorumCard.INSPIRATIONAL_SPEECH)
                .findFirst().orElseThrow());
        submit(1, new InspirationalSpeechEvent(1));
        passUntil(AdaptableEvent.class);

        assertEquals(2, asked());
    }

    // "... only applies when the card is given to another player, not when that player uses it."
    @Test
    void adaptableFollowsAssignMissionSpecialistOnlyWhenItIsGiven() {
        toryAt(COMMAND);
        seat(1, LAURA_ROSLIN, ADMINISTRATION);
        president(1);
        admiral(3);
        quorum(QuorumCard.ASSIGN_MISSION_SPECIALIST);
        stack(DESTINATION, DestinationCard.TYLIUM_PLANET, DestinationCard.TYLIUM_PLANET, DestinationCard.TYLIUM_PLANET);

        run(new AssignMissionSpecialistEvent(1, 3));
        assertEquals(2, asked());
        assertAsksFor(AdaptableEvent.class);
        pass();
        assertIdle();

        run(new JumpingTheFleetEvent());
        assertAsksFor(ChooseDestinationEvent.class);
        assertEquals(3, asked());
        choose(3, new ChooseDestinationEvent(3, DestinationCard.TYLIUM_PLANET, List.of(DestinationCard.TYLIUM_PLANET, DestinationCard.TYLIUM_PLANET)));
        finish();
    }

    // "She is executed before she has the chance to draw."
    @Test
    void aToryExecutedByExecutePrisonerDrawsNothing() {
        toryAt(BRIG);
        seat(1, LAURA_ROSLIN, ADMINISTRATION);
        president(1);
        quorum(QuorumCard.EXECUTE_PRISONER);

        run(new ExecutePrisonerEvent(1, 2));
        passUntil(SelectCharacterEvent.class);
        submit(2, new SelectCharacterEvent(2, TOM_ZAREK));
        finish();

        assertEquals(List.of(), player(2).skillCards().cards());
    }

    // "You cannot use an ability that respond to effects that caused your previous character's execution."
    @Test
    void aToryChosenAfterExecutePrisonerDrawsNothing() {
        newGame(3);
        seat(1, LAURA_ROSLIN, ADMINISTRATION);
        seat(2, SAUL_TIGH, BRIG);
        seat(3, CHIEF_GALEN_TYROL, HANGAR_DECK);
        president(1);
        quorum(QuorumCard.EXECUTE_PRISONER);

        run(new ExecutePrisonerEvent(1, 2));
        passUntil(SelectCharacterEvent.class);
        submit(2, new SelectCharacterEvent(2, TORY_FOSTER));
        finish();

        assertEquals(List.of(), player(2).skillCards().cards());
    }

    // "Hot Dog chosen after Dee's drawback, when the trigger for Dee's drawback was the Pop + Morale ship; Hot Dog cannot now
    // use the Draw 3 Piloting/Keep 1 ability."
    @Test
    void aHotDogChosenAfterDeesDrawbackDrawsNothing() {
        newGame(3);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, ANASTASIA_DEE_DUALLA, COMMUNICATIONS);
        seat(3, CHIEF_GALEN_TYROL, HANGAR_DECK);
        setUp(ops -> ops.galactica().decreaseMorale(galactica().morale() - 3));

        run(new LoseResourceEvent(Resource.POPULATION, 1), new LoseResourceEvent(Resource.MORALE, 1));
        passUntil(SelectCharacterEvent.class);
        submit(2, new SelectCharacterEvent(2, BRENDAN_HOTDOG_COSTANZA));
        finish();

        assertEquals(List.of(), player(2).skillCards().cards());
    }

    private void toryAt(Location location) {
        newGame(3);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, TORY_FOSTER, location);
        seat(3, CHIEF_GALEN_TYROL, HANGAR_DECK);
    }

    // Tory is never offered "Adaptable" on the way.
    private void finish() {
        while (!idle()) {
            assertFalse(asksFor(AdaptableEvent.class) || asksFor(MementoEvent.class), () -> "It waits for " + pending());
            pass();
        }
    }
}
