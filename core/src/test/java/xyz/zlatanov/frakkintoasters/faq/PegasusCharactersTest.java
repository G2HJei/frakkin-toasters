package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.OpsEvent;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.AllyFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.BoardFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.GameFact;
import xyz.zlatanov.frakkintoasters.event.ActionEvent;
import xyz.zlatanov.frakkintoasters.event.AttackCylonShipEvent;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.ResolveCapricaCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.AggressiveTacticsEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.BlindJumpEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.PrimacyEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.SkilledPoliticianChoiceEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.SkilledPoliticianEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AcceptProphecyEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.LaunchScoutEvent;
import xyz.zlatanov.frakkintoasters.event.ally.OfferAllyEncounterEvent;
import xyz.zlatanov.frakkintoasters.event.character.CommandAuthorityEvent;
import xyz.zlatanov.frakkintoasters.event.character.FastLearnerEvent;
import xyz.zlatanov.frakkintoasters.event.character.FastLearnerIntoCheckEvent;
import xyz.zlatanov.frakkintoasters.event.character.HumanDelusionEvent;
import xyz.zlatanov.frakkintoasters.event.character.IntolerantEvent;
import xyz.zlatanov.frakkintoasters.event.character.ManipulativeEvent;
import xyz.zlatanov.frakkintoasters.event.character.PoliticallyAdroitEvent;
import xyz.zlatanov.frakkintoasters.event.character.ReligiousVisionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.jump.ChooseDestinationEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.CapricaDrawAndResolveCrisisCardsEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HumanFleetInfiltrateEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.ResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.CommandEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.CommunicationsEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.FTLControlEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.EngineRoomEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.AttackOccupationForcesEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.NewCapricaPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.ExecuteEvent;
import xyz.zlatanov.frakkintoasters.event.player.LookAtLoyaltyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.ReturnToResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.MakeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.turn.CrisisStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.EndOfMovementAbilitiesEvent;
import xyz.zlatanov.frakkintoasters.event.turn.EndOfMovementStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.EndTurnEvent;
import xyz.zlatanov.frakkintoasters.event.turn.PrepareForJumpStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.StartTurnEvent;
import xyz.zlatanov.frakkintoasters.state.GameStep;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;
import xyz.zlatanov.frakkintoasters.state.view.BasestarView;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class PegasusCharactersTest extends FaqHarness {

    @BeforeEach
    void setUpGame() {
        newGame(4);
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, ARMORY);
        seat(3, TOM_ZAREK, ADMINISTRATION);
        seat(4, CHIEF_GALEN_TYROL, HANGAR_DECK);
        admiral(1);
        president(3);
        cag(2);
        destiny(card(1, REPAIR), card(1, REPAIR), card(1, REPAIR), card(1, REPAIR), card(1, REPAIR), card(1, REPAIR));
    }

    // "If a human player is executed with the Airlock and comes back as Adama, can he use his OPG to take the Airlock skill
    // check cards?" "With Daybreak, this answer no longer applies, as Daybreak introduces Miracle tokens and characters
    // lose their Miracle tokens when they are executed."
    @Test
    void anAdamaChosenAfterTheAirlockTakesNoneOfItsCards() {
        setUp(ops -> ops.player(4).gainMiracleToken());
        hand(3, card(5, INVESTIGATIVE_COMMITTEE), card(5, SUPPORT_THE_PEOPLE), card(5, SUPPORT_THE_PEOPLE));

        check(SkillCheckType.AIRLOCK, 4);
        playIn(3);
        submit(4, new SelectCharacterEvent(4, WILLIAM_ADAMA));

        assertFalse(asksFor(CommandAuthorityEvent.class));
        assertEquals(0, player(4).miracleTokens());
        passAll();
        assertEquals(List.of(), player(4).skillCards().cards());
    }

    // "Can Cain use Blind Jump while the FTL marker is on the first space (which is arguably not a red space)?" "Yes."
    @Test
    void blindJumpFromTheFirstSpace() {
        seat(1, HELENA_CAIN, COMMAND);
        admiral(1);
        setUp(ops -> ops.player(1).gainMiracleToken());
        assertEquals(JumpPreparation.START, galactica().jumpPreparation());

        run(new BlindJumpEvent(1));

        assertTrue(game().distanceTraveled() > 0);
    }

    // "Which happens first, Caprica Six's once-per-game ability to add cards to a skill check, or Declare Emergency?"
    // "Caprica Six's ability."
    @Test
    void humanDelusionComesBeforeDeclareEmergency() {
        seat(4, CAPRICA_SIX, CAPRICA);
        setUp(ops -> {
            ops.player(4).infiltrateGalactica(ARMORY);
            ops.player(4).gainMiracleToken();
        });
        hand(4, card(4, REPAIR), card(3, REPAIR));
        hand(3, card(3, DECLARE_EMERGENCY), card(5, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT));

        check(SkillCheckType.CRASH_LANDING);
        passUntil(PlayCardsIntoSkillCheckEvent.class);
        while (!asksFor(HumanDelusionEvent.class)) {
            assertFalse(asksFor(PlayInterruptCardEvent.class));
            if (asked() == 3) {
                submit(3, new PlayCardsIntoSkillCheckEvent(3, List.of(card(5, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT))));
            } else {
                pass();
            }
        }
        pass();
        assertAsksFor(PlayInterruptCardEvent.class);
    }

    // "Can Caprica Six and/or Dee use their once-per-game abilities to add additional cards to a crisis above the limits
    // normally imposed by being in the Brig or Detention, or by being a Cylon leader (Six only)?" "Yes"
    @Test
    void humanDelusionAddsMoreThanTheLimitOfTheBrig() {
        seat(4, CAPRICA_SIX, CAPRICA);
        setUp(ops -> {
            ops.player(4).infiltrateGalactica(ARMORY);
            ops.player(4).gainMiracleToken();
            ops.player(4).sendTo(BRIG);
        });
        hand(4, card(4, REPAIR), card(3, REPAIR), card(2, REPAIR));

        check(SkillCheckType.CRASH_LANDING);
        passUntil(HumanDelusionEvent.class);
        submit(4, new HumanDelusionEvent(4, player(4).skillCards().cards()));

        assertEquals(List.of(), player(4).skillCards().cards());
    }

    @Test
    void fastLearnerAddsMoreThanTheLimitOfTheBrig() {
        seat(4, ANASTASIA_DEE_DUALLA, BRIG);
        setUp(ops -> ops.player(4).gainMiracleToken());
        stack(TACTICS, card(1, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT), card(3, STRATEGIC_PLANNING));

        check(SkillCheckType.CRASH_LANDING);
        passUntil(FastLearnerEvent.class);
        choose(4, new FastLearnerEvent(4, SkillCardColor.TACTICS));
        choose(4, new FastLearnerIntoCheckEvent(4, List.of(card(1, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT), card(3, STRATEGIC_PLANNING))));

        assertEquals(List.of(), player(4).skillCards().cards());
    }

    // "Can Dee use interrupts drawn from her Fast Learner ability?" "If any of those cards are playable before adding cards
    // to a skill check, she would be able to use them on that same skill check."
    @Test
    void aCardOfFastLearnerMayBePlayedBeforeTheSameCheck() {
        seat(4, ANASTASIA_DEE_DUALLA, COMMUNICATIONS);
        setUp(ops -> ops.player(4).gainMiracleToken());
        stack(TACTICS, card(1, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT), card(3, GUTS_AND_INITIATIVE));

        check(SkillCheckType.CRASH_LANDING);
        passUntil(FastLearnerEvent.class);
        choose(4, new FastLearnerEvent(4, SkillCardColor.TACTICS));
        pass();

        passUntil(PlayCardsBeforeSkillCheckEvent.class);
        submit(4, new PlayCardsBeforeSkillCheckEvent(4, List.of(card(3, GUTS_AND_INITIATIVE))));
    }

    // "Can Cavil use his OPG to infiltrate Galactica and take actions as a human player?" "The actions Cavil gains by using
    // his once-per-game ability are not lost when he uses one of them to infiltrate or stop infiltrating."
    @Test
    void cavilInfiltratesAndActsWithinAggressiveTactics() {
        seat(1, CAVIL, HUMAN_FLEET);
        setUp(ops -> ops.player(1).gainMiracleToken());

        run(new AggressiveTacticsEvent(1));
        submit(1, new HumanFleetInfiltrateEvent(1, COMMAND));
        submit(1, new CommandEvent(1, false));
        passAll();

        assertAt(COMMAND, CAVIL);
    }

    // "Or uninfiltrate and take actions as a Cylon?"
    @Test
    void cavilStopsInfiltratingAndActsWithinAggressiveTactics() {
        seat(1, CAVIL, CYLON_FLEET);
        setUp(ops -> {
            ops.player(1).infiltrateGalactica(COMMAND);
            ops.player(1).gainMiracleToken();
        });

        run(new AggressiveTacticsEvent(1));
        submit(1, new ReturnToResurrectionShipEvent(1));
        assertAt(RESURRECTION_SHIP, CAVIL);
        submit(1, new ResurrectionShipEvent(1));
        passAll();
    }

    // "If Cavil needs to place a basestar and none are in supply, he takes the one from the lowest-numbered reserve board
    // space"
    @Test
    void primacyTakesTheBasestarOfTheLowestNumberedAreaOfTheCylonFleet() {
        seat(1, CAVIL, CYLON_FLEET);
        setUp(ops -> {
            while (game().cylonShips().available(ShipType.BASESTAR) > 1) {
                ops.cylonFleet().place(ShipType.BASESTAR, CYLON_FLEET_SPACE_4);
            }
            ops.cylonFleet().place(ShipType.BASESTAR, CYLON_FLEET_SPACE_2);
        });

        run(new PrimacyEvent(1, null, false));

        assertEquals(1, ids(Basestar.class).size());
        assertEquals(List.of(), fleet(CYLON_FLEET_SPACE_2));
        assertFalse(fleet(CYLON_FLEET_SPACE_4).isEmpty());
    }

    // "Cavil's ability can't be used to add or remove basestars to the reserve board."
    @Test
    void primacyRemovesNoBasestarFromTheCylonFleet() {
        seat(1, CAVIL, CYLON_FLEET);
        setUp(ops -> {
            while (game().cylonShips().available(ShipType.BASESTAR) > 0) {
                ops.cylonFleet().place(ShipType.BASESTAR, CYLON_FLEET_SPACE_4);
            }
        });

        fleet(CYLON_FLEET_SPACE_4).forEach(id -> assertInvalid(new PrimacyEvent(1, id, false)));
    }

    // "If both basestars are on the board, can Cavil use his Primacy ability to add raiders and a civilian ship WITHOUT
    // removing a basestar first?" "Yes. Adding or removing basestars is optional."
    @Test
    void primacyPlacesTheRaidersWithoutRemovingABasestar() {
        seat(1, CAVIL, CYLON_FLEET);
        setUp(ops -> {
            var area = 0;
            while (game().cylonShips().available(ShipType.BASESTAR) > 0) {
                ops.galactica().placeBasestar(List.of(GALACTICA_SPACE_1, GALACTICA_SPACE_2, GALACTICA_SPACE_3, GALACTICA_SPACE_4).get(area++));
            }
        });
        val basestars = ids(Basestar.class);

        run(new PrimacyEvent(1, null, true));

        assertEquals(basestars, ids(Basestar.class));
        assertEquals(3, raiders().size());
        assertEquals(1, ids(CivilianShip.class).size());
    }

    // "In order to use her ability, they must reach at least 10 for the check. This is unaffected by abilities like Jury
    // Rigged and Declare Emergency."
    @Test
    void intolerantNeedsAStrengthOf10() {
        seat(1, HELENA_CAIN, COMMAND);
        setUp(ops -> ops.player(1).gainMiracleToken());
        hand(3, card(2, EXECUTIVE_ORDER), card(5, EXECUTIVE_ORDER), card(3, DECLARE_EMERGENCY));

        assertFalse(intolerantAt(List.of(card(2, EXECUTIVE_ORDER), card(5, EXECUTIVE_ORDER)), true));
        hand(3, card(3, EXECUTIVE_ORDER), card(5, EXECUTIVE_ORDER));
        assertTrue(intolerantAt(List.of(card(3, EXECUTIVE_ORDER), card(5, EXECUTIVE_ORDER)), false));
    }

    private boolean intolerantAt(List<SkillCard> cards, boolean declareEmergency) {
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
        run(new OpsEvent(ops -> ops.skillCheck().start(SkillCheckType.ADMIRALS_QUARTERS, 4)), new MakeSkillCheckEvent());
        var offered = false;
        while (!idle()) {
            offered |= asksFor(IntolerantEvent.class);
            if (asksFor(PlayCardsIntoSkillCheckEvent.class) && asked() == 3) {
                submit(3, new PlayCardsIntoSkillCheckEvent(3, cards));
            } else if (declareEmergency && asksFor(PlayInterruptCardEvent.class) && asked() == 3) {
                submit(3, PlayInterruptCardEvent.play(3, card(3, DECLARE_EMERGENCY)));
            } else if (asksFor(IntolerantEvent.class)) {
                choose(1, new IntolerantEvent(1, 4));
                submit(4, new SelectCharacterEvent(4, GAIUS_BALTAR));
            } else {
                pass();
            }
        }
        return offered;
    }

    // "If the "Code Blue" crisis fails, Dee is the current player, she's human, and morale is 3" "At the loss of this
    // morale, Dee is executed, the new character is placed on the board, titles are passed, the new character is still the
    // current player and therefore is moved to the brig."
    @Test
    void codeBlueSendsTheCharacterChosenAfterDeeToTheBrig() {
        seat(1, ANASTASIA_DEE_DUALLA, COMMUNICATIONS);
        setUp(ops -> {
            ops.playCrisisCard(CrisisCard.CODE_BLUE);
            ops.galactica().decreaseMorale(game().boards().galactica().morale() - 3);
        });

        run(new ResolveCrisisCardEvent(CrisisCard.CODE_BLUE));
        choose(1, new ChooseCrisisSectionEvent(1, CrisisCard.CODE_BLUE, TOP));
        passUntil(SelectCharacterEvent.class);
        submit(1, new SelectCharacterEvent(1, GAIUS_BALTAR));
        passAll();

        assertAt(BRIG, GAIUS_BALTAR);
    }

    // "If Dee is chosen as a character after execution, and morale is already 2 or less, what happens?" "She is immediately
    // executed."
    @Test
    void aDeeChosenAtAMoraleOf2IsExecutedAtOnce() {
        setUp(ops -> ops.galactica().decreaseMorale(game().boards().galactica().morale() - 2));

        run(new ExecuteEvent(4));
        submit(4, new SelectCharacterEvent(4, ANASTASIA_DEE_DUALLA));

        assertTrue(game().removedComponents().contains(ANASTASIA_DEE_DUALLA));
        submit(4, new SelectCharacterEvent(4, GAIUS_BALTAR));
        assertIdle();
        assertAt(RESEARCH_LAB, GAIUS_BALTAR);
    }

    // "If morale is reduced to 2 by means of a human's execution, fully resolve that execution first, then resolve Dee's
    // execution."
    @Test
    void anExecutionIsResolvedInFullBeforeDees() {
        seat(3, ANASTASIA_DEE_DUALLA, COMMUNICATIONS);
        stack(LOYALTY, NOT_CYLON, NOT_CYLON, NOT_CYLON, NOT_CYLON);
        setUp(ops -> ops.galactica().decreaseMorale(game().boards().galactica().morale() - 3));

        run(new ExecuteEvent(4));
        assertEquals(4, asked());
        submit(4, new SelectCharacterEvent(4, GAIUS_BALTAR));

        assertEquals(2, player(4).loyaltyCards().size());
        assertEquals(3, asked());
        submit(3, new SelectCharacterEvent(3, SHARON_BOOMER_VALERII));
        assertIdle();
        assertEquals(2, galactica().morale()); // "do not lose 1 morale"
    }

    // "When Ellen Tigh draws her extra cards from her movement ability, do they have to come from her skill set?" "Yes."
    // "Could Ellen draw 2 treachery?" "Skill set ONLY includes type for this, not number."
    @Test
    void ellenDrawsHer2CardsFromHerSkillSetInAnyNumber() {
        seat(1, ELLEN_TIGH, ARMORY);
        hand(1, card(1, EXECUTIVE_ORDER));

        run(new PoliticallyAdroitEvent(1, 2, card(1, EXECUTIVE_ORDER)));
        assertRefused(1, new DrawSkillCardsEvent(1, Map.of(SkillCardColor.TACTICS, 1, SkillCardColor.POLITICS, 1)));
        submit(1, new DrawSkillCardsEvent(1, Map.of(SkillCardColor.TREACHERY, 2)));

        assertEquals(2, player(1).skillCards().size());
    }

    // "Can Ellen Tigh use her OPG ability to take the Admiral title while in the Brig?" "No."
    @Test
    void manipulativeTakesNoAdmiralTitleInTheBrig() {
        seat(1, ELLEN_TIGH, BRIG);
        admiral(2);
        setUp(ops -> ops.player(1).gainMiracleToken());

        run(new StartTurnEvent());

        assertTrue(options().contains(single(new ManipulativeEvent(1, Title.PRESIDENT))));
        assertFalse(options().contains(single(new ManipulativeEvent(1, Title.ADMIRAL))));
    }

    // "When Ellen has used Manipulative to take the Presidency, and she becomes President that turn in another way (e.g.,
    // by using Administration), must she hand the title to the previous owner when her turn ends?" "Yes."
    @Test
    void ellenHandsThePresidencyBackEvenIfAdministrationGaveItToHer() {
        seat(1, ELLEN_TIGH, ADMINISTRATION);
        setUp(ops -> ops.player(1).gainMiracleToken());

        run(new ManipulativeEvent(1, Title.PRESIDENT), new OpsEvent(ops -> ops.titles().assignPresident(TOM_ZAREK)),
                new OpsEvent(ops -> ops.titles().assignPresident(ELLEN_TIGH)));
        assertEquals(ELLEN_TIGH, game().president());
        run(new EndTurnEvent());

        assertEquals(TOM_ZAREK, game().president());
    }

    // "If Helo uses his reroll ability after "Calculations" has been played, does the modifier carry over to the reroll?"
    // "Yes."
    @Test
    void calculationsCarriesOverToHelosReroll() {
        seat(1, KARL_HELO_AGATHON, COMMAND);
        hand(2, card(4, CALCULATIONS));
        rolls(1, 4);

        run(rollDie(1, RollFor.OTHER, new NoOpEvent(1)));
        submit(2, PlayInterruptCardEvent.play(2, 1, card(4, CALCULATIONS)));
        submit(1, new UseRollAbilityEvent(1, CharacterAbility.ECO_OFFICER, null, null));

        assertIdle();
        assertEquals(5, game().turn().dieRoll().result());
    }

    // "Can Helo be executed while he is "Stranded"?" "Yes. (He cannot be brigged or be sent to Sickbay while Stranded,
    // though.)"
    @Test
    void aStrandedHeloIsExecutedButNotSentAnywhere() {
        setUp(ops -> {
            ops.player(4).removeCharacter();
            ops.player(4).selectCharacter(KARL_HELO_AGATHON);
        });

        run(new SendToBrigEvent(4, null), new SendToSickbayEvent(4));
        assertAt(null, KARL_HELO_AGATHON);

        run(new ExecuteEvent(4));
        assertAsksFor(SelectCharacterEvent.class);
    }

    // "If Kat uses her "Hot shot" ability to discard a skill card instead of rolling a die, when shooting at a basestar with
    // structural damage, does the +2 from structural damage apply?" "No, because this is not a die roll."
    @Test
    void hotshotGetsNoBonusOfStructuralDamage() {
        seat(2, SAUL_TIGH, COMMAND);
        seat(1, LOUANNE_KAT_KATRAINE, ARMORY);
        val viper = pilot(1, GALACTICA_SPACE_1);
        stack(BASESTAR_DAMAGE, BasestarDamage.STRUCTURAL_DAMAGE);
        setUp(ops -> {
            ops.changeStep(GameStep.ACTION);
            ops.galactica().placeBasestar(GALACTICA_SPACE_1);
            ops.ship(basestar()).damage();
        });
        hand(1, card(4, LAUNCH_SCOUT));

        run(new AttackCylonShipEvent(viper, basestar(), 1));
        submit(1, new UseRollAbilityEvent(1, CharacterAbility.HOTSHOT, card(4, LAUNCH_SCOUT), null));
        passAll();
        assertEquals(List.of(BasestarDamage.STRUCTURAL_DAMAGE), damageOfTheBasestar());

        rolls(6);
        run(new AttackCylonShipEvent(viper, basestar(), 1));
        passAll();
        assertEquals(2, damageOfTheBasestar().size());
    }

    private List<BasestarDamage> damageOfTheBasestar() {
        return galactica().shipInSpace(basestar(), BasestarView.class).damage();
    }

    // "Kat can use her Hot shot ability when someone else activates FTL on an XO by her": "for FTL activation the current
    // player rolls the die."
    @Test
    void theCurrentPlayerRollsForFtlControl() {
        seat(1, LOUANNE_KAT_KATRAINE, ARMORY);
        seat(2, SAUL_TIGH, FTL_CONTROL);
        setUp(ops -> {
            ops.changeStep(GameStep.ACTION);
            ops.galactica().increaseJumpPreparation();
            ops.galactica().increaseJumpPreparation();
            ops.galactica().increaseJumpPreparation();
            ops.actingPlayer(2);
        });
        hand(1, card(5, LAUNCH_SCOUT));

        run(new FTLControlEvent(2));

        assertEquals(1, asked());
        submit(1, new UseRollAbilityEvent(1, CharacterAbility.HOTSHOT, card(5, LAUNCH_SCOUT), null));
        passUntil(ChooseDestinationEvent.class);
        assertEquals(List.of(), facts(GameFact.DieRolled.class));
    }

    // "Basically, this means that if Kat gives a player an Executive order, she cannot use her Hot shot ability"
    @Test
    void thePlayerOfASkillCardRollsForIt() {
        seat(1, LOUANNE_KAT_KATRAINE, ARMORY);
        seat(2, SAUL_TIGH, COMMAND);
        setUp(ops -> {
            ops.changeStep(GameStep.ACTION);
            ops.actingPlayer(2);
        });
        hand(1, card(5, LAUNCH_SCOUT));
        hand(2, card(1, LAUNCH_SCOUT));
        rolls(1);

        run(new LaunchScoutEvent(2, card(1, LAUNCH_SCOUT)));

        while (!idle()) {
            assertFalse(asksFor(UseRollAbilityEvent.class));
            pass();
        }
    }

    // "When Laura Roslin attacks occupation forces on New Caprica, does this count as activating the location she's currently
    // in?" "No"
    @Test
    void roslinAttacksOccupationForcesWithoutTerminalIllness() {
        newCaprica(LAURA_ROSLIN);
        setUp(ops -> {
            ops.player(1).moveTo(SHIPYARD);
            ops.newCaprica().placeOccupationForce(SHIPYARD);
        });
        rolls(8);

        assertEquals(List.of(), player(1).skillCards().cards());
        run(new AttackOccupationForcesEvent(1));
        passAll();

        assertEquals(0, engine.view().boards().newCaprica().occupationForces(SHIPYARD));
    }

    // "If Roslin uses her once-per-game ability to resolve a Quorum Card while on New Caprica, does she risk going to
    // Detention?" "No, she is not in danger of being placed in Detention. This ability is not the same as playing a Quorum
    // card from her hand"
    @Test
    void skilledPoliticianIsNoRiskOfDetention() {
        newCaprica(LAURA_ROSLIN);
        president(1);
        setUp(ops -> ops.player(1).gainMiracleToken());
        stack(QUORUM, ACCEPT_PROPHECY, FOOD_RATIONING, FOOD_RATIONING, FOOD_RATIONING);

        run(new SkilledPoliticianEvent(1));
        choose(1, new SkilledPoliticianChoiceEvent(1, ACCEPT_PROPHECY, List.of(FOOD_RATIONING, FOOD_RATIONING, FOOD_RATIONING)));
        submit(1, new AcceptProphecyEvent(1));
        submit(1, new DrawSkillCardsEvent(1, Map.of(SkillCardColor.POLITICS, 1)));

        assertIdle();
        assertEquals(List.of(), facts(GameFact.DieRolled.class));
        assertAt(RESISTANCE_HQ, LAURA_ROSLIN);
    }

    // "Does Zarek's drawback include Cylon characters while on New Caprica?" "Zarek cannot [activate] locations containing
    // any character (whether human or Cylon)."
    @Test
    void convictedCriminalCountsTheCylonsOfNewCaprica() {
        newCaprica(TOM_ZAREK);
        setUp(ops -> {
            ops.player(1).moveTo(SHIPYARD);
            ops.galactica().increaseJumpPreparation();
        });
        assertTrue(LocationEvent.canAct(game(), player(1), RESISTANCE_HQ));
        reveal(4, CYLON_REDUCE_MORALE);
        setUp(ops -> ops.player(4).moveTo(RESISTANCE_HQ));

        assertFalse(LocationEvent.canAct(game(), player(1), RESISTANCE_HQ));
    }

    // "If Dee uses Communications during the New Caprica phase, can she look at the civilian ships that are locked and/or
    // prepared?" "Dee can only look at ships in space areas."
    @Test
    void efficientSeesNoLockedOrPreparedShip() {
        newCaprica(ANASTASIA_DEE_DUALLA);
        setUp(ops -> {
            ops.newCaprica().prepareShip();
            ops.newCaprica().prepareShip();
            ops.newCaprica().returnGalactica();
            ops.newCaprica().evacuateShip(GALACTICA_SPACE_2);
            ops.player(1).moveTo(COMMUNICATIONS);
        });

        run(new CommunicationsEvent(1, null, null, false));
        passAll();

        assertEquals(Set.copyOf(ids(CivilianShip.class)), player(1).revealedCivilianShipIds());
    }

    // "Are both the crises she draws treated as having a jump icon, or only the first one she draws?" "Whichever card
    // Roslin chooses to resolve is treated as "the next Crisis Card drawn.""
    @Test
    void theEngineRoomGivesItsIconToTheCardRoslinResolves() {
        seat(1, LAURA_ROSLIN, ENGINE_ROOM);
        admiral(2);
        hand(1, card(1, REPAIR), card(1, REPAIR), card(1, REPAIR), card(1, REPAIR)); // 2 of them for "Terminal Illness"
        assertFalse(CrisisCard.CYLON_SCREENINGS.prepareForJump());
        stack(CRISIS, CrisisCard.ADMIRAL_GRILLED, CrisisCard.CYLON_SCREENINGS);

        run(new EngineRoomEvent(1, card(1, REPAIR), card(1, REPAIR)), new CrisisStepEvent());
        submit(1, new DiscardSkillCardsEvent(1, List.of(card(1, REPAIR), card(1, REPAIR))));
        choose(1, new ReligiousVisionsEvent(1, CrisisCard.CYLON_SCREENINGS, CrisisCard.ADMIRAL_GRILLED));
        choose(1, new ChooseCrisisSectionEvent(1, CrisisCard.CYLON_SCREENINGS, TOP));
        passUntil(LookAtLoyaltyCardEvent.class);
        choose(1, new LookAtLoyaltyCardEvent(1, 2));
        assertEquals(Optional.of(CrisisCard.CYLON_SCREENINGS), game().turn().jumpIconGiven());
        run(new PrepareForJumpStepEvent());

        assertEquals(1, facts(BoardFact.JumpPreparationIncreased.class).size());
    }

    // "Any limit of the Prepare for Jump Step if Cavil uses his once-per-game ability on Caprica": "When a crisis is played
    // during a player's action step, resolve the prepare for jump after the other crisis effects" (Zach, January 23, 2016)
    @Test
    void theJumpIconOfACrisisPlayedInTheActionStepResolvesAfterTheCard() {
        seat(1, CAVIL, CAPRICA);
        setUp(ops -> {
            ops.player(1).gainMiracleToken();
        });
        stack(CRISIS, CrisisCard.WATER_SABOTAGED, CrisisCard.WATER_SABOTAGED, CrisisCard.WATER_SABOTAGED, CrisisCard.WATER_SABOTAGED);

        run(new AggressiveTacticsEvent(1));
        submit(1, new CapricaDrawAndResolveCrisisCardsEvent(1));
        choose(1, new ResolveCapricaCrisisCardEvent(1, CrisisCard.WATER_SABOTAGED, CrisisCard.WATER_SABOTAGED));
        choose(1, new ChooseCrisisSectionEvent(1, CrisisCard.WATER_SABOTAGED, BOTTOM));
        passUntil(ActionEvent.class);
        assertEquals(JumpPreparation.POSITION_1, galactica().jumpPreparation());
    }

    // "Because both effects happen at the same time, the current player chooses the order." (Ellen, Ionian Nebula)
    @Test
    void ellenChoosesTheOrderOfPoliticallyAdroitAndTheEncounter() {
        ellenWithAnAlly();

        run(new EndOfMovementStepEvent());

        assertEquals(Set.of(all(new EndOfMovementAbilitiesEvent(), new OfferAllyEncounterEvent()),
                all(new OfferAllyEncounterEvent(), new EndOfMovementAbilitiesEvent())), options());
        choose(1, all(new EndOfMovementAbilitiesEvent(), new OfferAllyEncounterEvent()));
        assertEquals(List.of(), facts(AllyFact.AllyEncountered.class));
        submit(1, new PoliticallyAdroitEvent(1, 2, card(1, SkillCardType.EXECUTIVE_ORDER)));
    }

    @Test
    void ellenMayMeetTheAllyBeforePoliticallyAdroit() {
        ellenWithAnAlly();

        run(new EndOfMovementStepEvent());
        choose(1, all(new OfferAllyEncounterEvent(), new EndOfMovementAbilitiesEvent()));
        passUntil(PoliticallyAdroitEvent.class);

        assertEquals(1, facts(AllyFact.AllyEncountered.class).size());
        submit(1, new PoliticallyAdroitEvent(1, 2, card(1, SkillCardType.EXECUTIVE_ORDER)));
    }

    private void ellenWithAnAlly() {
        newGame(3, ObjectiveCard.IONIAN_NEBULA);
        seat(1, ELLEN_TIGH, ADMIRALS_QUARTERS);
        seat(2, KARL_HELO_AGATHON, ADMIRALS_QUARTERS);
        seat(3, SAUL_TIGH, COMMAND);
        hand(1, card(1, SkillCardType.EXECUTIVE_ORDER));
        setUp(ops -> ops.allies().place(AllyCard.WILLIAM_ADAMA, null));
    }

    // Player 1's character on New Caprica, every other one at the same place
    private void newCaprica(Character character) {
        newGame(4, ObjectiveCard.NEW_CAPRICA);
        seat(1, character, ARMORY);
        seat(2, LOUANNE_KAT_KATRAINE, ARMORY);
        seat(3, SAUL_TIGH, COMMAND);
        seat(4, CHIEF_GALEN_TYROL, HANGAR_DECK);
        run(new NewCapricaPhaseEvent());
        assertAt(RESISTANCE_HQ, character);
        setUp(ops -> {
            for (int other = 2; other <= 4; other++) {
                ops.player(other).moveTo(MEDICAL_CENTER);
            }
        });
    }

    private List<Integer> fleet(Location area) {
        return engine.view().boards().cylonFleet().shipsIn(area).stream().filter(BasestarView.class::isInstance).map(Ship::id).toList();
    }

    private void assertInvalid(Event event) {
        assertThrows(FrakCallTheAdmiralException.class, () -> run(event));
    }

    // Passes, the player playing his whole hand into the check.
    private void playIn(int playerNumber) {
        passUntil(PlayCardsIntoSkillCheckEvent.class);
        while (asked() != playerNumber) {
            pass();
            passUntil(PlayCardsIntoSkillCheckEvent.class);
        }
        submit(playerNumber, new PlayCardsIntoSkillCheckEvent(playerNumber, player(playerNumber).skillCards().cards()));
        passUntil(SelectCharacterEvent.class);
    }
}
