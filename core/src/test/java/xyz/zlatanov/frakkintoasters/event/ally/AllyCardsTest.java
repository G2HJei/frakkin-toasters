package xyz.zlatanov.frakkintoasters.event.ally;

import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.ViperActivationRoundEvent;
import xyz.zlatanov.frakkintoasters.event.board.DecreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscards;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateCylonBasestarsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.OfferUnmannedViperActivationEvent;
import xyz.zlatanov.frakkintoasters.event.deck.LookAtTopCardEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.DealLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakeAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardAllSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardRandomSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsOfColorEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveFromBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DrawAndDestroyCivilianShipsEvent;
import xyz.zlatanov.frakkintoasters.event.ship.LaunchRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceShipsEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DiscardRandomTraumaEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DiscardTraumaEventProcessor;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.*;
import static xyz.zlatanov.frakkintoasters.state.ally.AllyCard.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.CRISIS;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.*;

/**
 * Both results of each Ally Card (rule 8.3.6.1), as {@link AllyCardFollowups} builds them. Kara "Starbuck" Thrace,
 * player 1, encounters them; Laura Roslin is the President, William Adama the Admiral, Gaius Baltar player 4.
 */
class AllyCardsTest extends TestHarness {

    private static final int YOU = 1;

    @BeforeEach
    void setUp() {
        setUpGame(4);
        player(1).character(Character.KARA_STARBUCK_THRACE);
        player(2).character(Character.LAURA_ROSLIN);
        player(3).character(Character.WILLIAM_ADAMA);
        player(4).character(Character.GAIUS_BALTAR);
        president(Character.LAURA_ROSLIN);
        admiral(Character.WILLIAM_ADAMA);
        cag(Character.KARA_STARBUCK_THRACE);
        moveTo(HANGAR_DECK, Character.KARA_STARBUCK_THRACE);
        moveTo(PRESIDENTS_OFFICE, Character.LAURA_ROSLIN);
        moveTo(ADMIRALS_QUARTERS, Character.WILLIAM_ADAMA);
        moveTo(RESEARCH_LAB, Character.GAIUS_BALTAR);
    }

    @ParameterizedTest
    @EnumSource(AllyCard.class)
    void everyResultBuilds(AllyCard card) {
        assertNotNull(results().benevolent(card));
        assertNotNull(results().antagonistic(card));
    }

    @Test
    void theResourceAndTrackResults() {
        assertEquals(single(gain(MORALE, 1)), results().benevolent(BILLY_KEIKEYA));
        assertEquals(single(gain(MORALE, 1)), results().benevolent(DANNA_BIERS));
        assertEquals(single(gain(FUEL, 1)), results().benevolent(MARGARET_RACETRACK_EDMONDSON));
        assertEquals(single(gain(FOOD, 1)), results().benevolent(SHARON_BOOMER_VALERII));
        assertEquals(single(new IncreaseJumpPreparationEvent()), results().benevolent(CAPRICA_SIX));
        assertEquals(single(new IncreaseJumpPreparationEvent()), results().benevolent(FELIX_GAETA));
        assertEquals(single(new DecreaseJumpPreparationEvent()), results().antagonistic(AllyCard.WILLIAM_ADAMA));
    }

    @Test
    void theSkillCardDraws() {
        assertEquals(draw(ENGINEERING), results().benevolent(CALLANDRA_CALLY_TYROL));
        assertEquals(draw(TACTICS), results().benevolent(KARL_HELO_AGATHON));
        assertEquals(draw(PILOTING), results().benevolent(LOUANNE_KAT_KATRAINE));
        assertEquals(draw(POLITICS), results().benevolent(TORY_FOSTER));
        assertEquals(draw(LEADERSHIP), results().benevolent(AllyCard.WILLIAM_ADAMA));
    }

    @Test
    void theSkillCardDiscards() {
        assertEquals(all(new DrawTraumaEvent(YOU, 1), new DiscardRandomSkillCardsEvent(YOU, 1)),
                results().antagonistic(BILLY_KEIKEYA));
        assertEquals(all(new DrawTraumaEvent(YOU, 1), new DiscardRandomSkillCardsEvent(YOU, 1)),
                results().antagonistic(MARGARET_RACETRACK_EDMONDSON));
        assertEquals(all(new DiscardRandomSkillCardsEvent(YOU, 3), new TakeDestinyCardsEvent(YOU, 2)),
                results().antagonistic(AllyCard.CAPRICA_SIX));
        assertEquals(single(ForcedDiscards.discard(game, YOU, 3)), results().antagonistic(LOUANNE_KAT_KATRAINE));
        assertEquals(single(new DiscardAllSkillCardsEvent(YOU)), results().antagonistic(ROMO_LAMPKIN));
        assertEquals(single(new DiscardRandomSkillCardsEvent(YOU, 2)), results().antagonistic(TORY_FOSTER));
    }

    @Test
    void theTraumaResults() {
        for (val card : List.of(ANASTASIA_DEE_DUALLA, AllyCard.LAURA_ROSLIN, LEOBEN_CONOY, PRIESTESS_ELOSHA)) {
            assertEquals(single(new DrawTraumaEvent(YOU, 2)), results().antagonistic(card), card.name());
        }
        val drawOrDiscard = one(new DrawTraumaEvent(YOU, 2), ForcedDiscards.discard(game, YOU, 3));
        assertEquals(drawOrDiscard, results().antagonistic(DANNA_BIERS));
        assertEquals(drawOrDiscard, results().antagonistic(AllyCard.FELIX_GAETA));

        player(1).gainTrauma(TraumaToken.BENEVOLENT);
        player(1).gainTrauma(TraumaToken.ANTAGONISTIC);
        player(1).gainTrauma(TraumaToken.ANTAGONISTIC);
        assertEquals(DiscardTraumaEventProcessor.offer(game, YOU, 2), results().benevolent(AllyCard.LAURA_ROSLIN));
        assertEquals(allOf(DiscardTraumaEventProcessor.offer(game, YOU, 1), single(new DiscardRandomTraumaEvent(YOU, 1))),
                results().benevolent(BROTHER_CAVIL));
    }

    @Test
    void theShipResults() {
        assertEquals(damageGalactica(), results().antagonistic(AARON_DORAL));
        assertEquals(damageGalactica(), results().antagonistic(AARON_KELLY));
        assertEquals(damageGalactica(), results().antagonistic(AllyCard.SHARON_BOOMER_VALERII));
        assertEquals(single(new PlaceShipsEvent(1, 3, 1, null)), results().antagonistic(BROTHER_CAVIL));
        assertEquals(single(new ActivateRaidersEvent()), results().antagonistic(AllyCard.KARA_STARBUCK_THRACE));
        assertEquals(single(new LaunchRaidersEvent()), results().antagonistic(AllyCard.LEE_APOLLO_ADAMA));
        assertEquals(single(new ActivateCylonBasestarsEvent()), results().antagonistic(LOUIS_HOSHI));
        assertEquals(single(new DrawAndDestroyCivilianShipsEvent(1)), results().antagonistic(KENDRA_SHAW));
        assertEquals(single(new DamageVipersEvent(2, DamageVipersEvent.Area.UNMANNED_SPACE)),
                results().antagonistic(AllyCard.SAMUEL_T_ANDERS));
        assertEquals(all(new OfferUnmannedViperActivationEvent(YOU), new OfferUnmannedViperActivationEvent(YOU),
                new OfferUnmannedViperActivationEvent(YOU), new OfferUnmannedViperActivationEvent(YOU)),
                results().benevolent(AARON_KELLY));
    }

    @Test
    void theSickbayAndBrigResults() {
        assertEquals(single(new SendToSickbayEvent(YOU)), results().antagonistic(CHIEF_GALEN_TYROL));
        assertEquals(single(new SendToSickbayEvent(YOU)), results().antagonistic(DIANA_HARDBALL_SEELIX));
        assertEquals(single(new SendToBrigEvent(YOU)), results().antagonistic(AllyCard.ELLEN_TIGH));
        assertEquals(single(new SendToBrigEvent(YOU)), results().antagonistic(AllyCard.SAUL_TIGH));
        assertEquals(single(new SendToBrigEvent(YOU)), results().antagonistic(AllyCard.TOM_ZAREK));
        assertEquals(single(new SendToBrigEvent(3)), results().antagonistic(AllyCard.HELENA_CAIN)); // the Admiral
    }

    @Test
    void theLooks() {
        assertEquals(single(new LookAtTopCardEvent(YOU, DESTINATION)), results().benevolent(ALEX_CRASHDOWN_QUARTARARO));
        assertEquals(single(new LookAtTopCardEvent(YOU, CRISIS)), results().benevolent(PRIESTESS_ELOSHA));
        assertEquals(single(new ConsiderQuorumCardsEvent(YOU)), results().benevolent(AllyCard.AARON_DORAL));
    }

    @Test
    void gaiusBaltarsLowerResultDealsALoyaltyCardOnlyUpToSevenDistance() {
        assertEquals(all(new ShuffleNotACylonInEvent(), new DealLoyaltyCardsEvent(YOU, 1, false)),
                results().antagonistic(AllyCard.GAIUS_BALTAR));

        while (game.distanceTraveled() <= 7) {
            game.reachDestination(DestinationCard.DEEP_SPACE);
        }
        assertEquals(NONE, results().antagonistic(AllyCard.GAIUS_BALTAR));
    }

    // "A Cylon Leader disregards any game effect that instructs him to add a "You Are Not a Cylon" card to the Loyalty deck
    // and draw a Loyalty Card." (rule 6.2.1.3)
    @Test
    void gaiusBaltarsLowerResultIsNothingForAnInfiltratingCylonLeader() {
        setUpGame(4);
        player(YOU).character(Character.CAVIL).infiltrateGalactica();

        assertEquals(NONE, results().antagonistic(AllyCard.GAIUS_BALTAR));
    }

    @Test
    void theRollsCostOnFourOrLess() {
        for (val card : List.of(ALEX_CRASHDOWN_QUARTARARO, BRENDAN_HOT_DOG_COSTANZA, CALLANDRA_CALLY_TYROL,
                AllyCard.KARL_HELO_AGATHON)) {
            assertEquals(rollDie(1, AllyCardFollowups.rollFor(card), new ResolveAllyRollEvent(card)),
                    results().antagonistic(card), card.name());
            assertEquals(NONE, AllyCardFollowups.rollResult(card, 5), card.name());
        }
        assertEquals(single(lose(POPULATION, 1)), AllyCardFollowups.rollResult(ALEX_CRASHDOWN_QUARTARARO, 4));
        assertEquals(single(lose(MORALE, 1)), AllyCardFollowups.rollResult(BRENDAN_HOT_DOG_COSTANZA, 1));
    }

    @Test
    void theTradesMayBeDeclined() {
        assertEquals(one(all(lose(MORALE, 1), gain(FUEL, 1)), all(lose(MORALE, 1), gain(FOOD, 1)),
                single(new NoOpEvent(YOU))), results().benevolent(KENDRA_SHAW));
        assertEquals(one(all(lose(POPULATION, 1), gain(FUEL, 1)), all(lose(POPULATION, 1), gain(FOOD, 1)),
                all(lose(POPULATION, 1), gain(MORALE, 1)), single(new NoOpEvent(YOU))),
                results().benevolent(AllyCard.TOM_ZAREK));
    }

    @Test
    void theRaiderDestructionsNeedATarget() {
        assertEquals(NONE, results().benevolent(BRENDAN_HOT_DOG_COSTANZA));
        assertEquals(NONE, results().benevolent(LEOBEN_CONOY));

        place(GALACTICA_SPACE_1, raider(), raider(), raider());
        place(GALACTICA_SPACE_2, basestar());

        assertEquals(one(new DestroyShipsInAreaEvent(YOU, BRENDAN_HOT_DOG_COSTANZA, GALACTICA_SPACE_1)),
                results().benevolent(BRENDAN_HOT_DOG_COSTANZA));
        assertEquals(one(new DestroyShipsInAreaEvent(YOU, LEOBEN_CONOY, GALACTICA_SPACE_1),
                new DestroyShipsInAreaEvent(YOU, LEOBEN_CONOY, GALACTICA_SPACE_2)), results().benevolent(LEOBEN_CONOY));
    }

    @Test
    void theCivilianShipResultsNeedAShipInSpace() {
        assertEquals(NONE, results().benevolent(ANASTASIA_DEE_DUALLA));
        assertEquals(NONE, results().benevolent(LOUIS_HOSHI));

        val ship = civilianShipAt(GALACTICA_SPACE_4);

        assertEquals(single(new ArrangeCivilianShipsEvent(YOU, List.of())), results().benevolent(ANASTASIA_DEE_DUALLA));
        assertEquals(one(new ReturnCivilianShipEvent(YOU, ship.id())), results().benevolent(LOUIS_HOSHI));
    }

    @Test
    void theRepairsNeedSomethingDamaged() {
        galacticaBoard.damagedShips().forEach(ship -> galacticaBoard.removeFromDamagedShips(ship).addToReserves(ship));
        assertEquals(NONE, results().benevolent(AllyCard.CHIEF_GALEN_TYROL));
        assertEquals(NONE, results().benevolent(DIANA_HARDBALL_SEELIX));

        galacticaBoard.damage(ARMORY);
        galacticaBoard.damage(COMMAND);
        galacticaBoard.addToDamagedShips(viper());

        val damaged = List.of(ARMORY, COMMAND).stream().sorted(Comparator.naturalOrder()).toList();
        assertEquals(one(new RepairLocationsEvent(YOU, List.of(damaged.get(0))),
                new RepairLocationsEvent(YOU, damaged),
                new RepairLocationsEvent(YOU, List.of(damaged.get(1))),
                new RepairDamagedVipersEvent(YOU, 4),
                new NoOpEvent(YOU)), results().benevolent(AllyCard.CHIEF_GALEN_TYROL));
        assertEquals(single(new RepairDamagedVipersEvent(YOU, 3)), results().benevolent(DIANA_HARDBALL_SEELIX));
    }

    @Test
    void theMovesAnywhere() {
        val move = single(new OfferMoveAnywhereEvent(YOU));
        assertEquals(allOf(move), results().benevolent(SHERMAN_COTTLE)); // no trauma to discard
        assertEquals(allOf(single(ForcedDiscards.discard(game, YOU, 3)), move), results().antagonistic(SHERMAN_COTTLE));
        assertEquals(allOf(single(new DrawTraumaEvent(YOU, 2)), move), results().antagonistic(SIMON_ONEILL));
        val upper = results().benevolent(SIMON_ONEILL);
        assertInstanceOf(AllOf.class, upper);
        assertEquals(3, ((AllOf) upper).followups().size()); // a color, another color, the move
    }

    @Test
    void ellenTighGivesATitleToAHumanWhoDoesntHoldIt() {
        val options = ((OneOf) results().benevolent(AllyCard.ELLEN_TIGH)).options();

        assertTrue(options.contains(single(new MakePresidentEvent(Character.KARA_STARBUCK_THRACE))), options.toString());
        assertTrue(options.contains(single(new MakeAdmiralEvent(Character.GAIUS_BALTAR))), options.toString());
        assertTrue(options.contains(single(new NoOpEvent(YOU))));
        assertFalse(options.contains(single(new MakePresidentEvent(Character.LAURA_ROSLIN))));
        assertFalse(options.contains(single(new MakeAdmiralEvent(Character.WILLIAM_ADAMA))));
    }

    @Test
    void thePicksOfAnotherPlayer() {
        assertEquals(one(new AllyTargetEvent(YOU, AllyCard.HELENA_CAIN, 2), new AllyTargetEvent(YOU, AllyCard.HELENA_CAIN, 3),
                new AllyTargetEvent(YOU, AllyCard.HELENA_CAIN, 4), new NoOpEvent(YOU)), results().benevolent(AllyCard.HELENA_CAIN));
        assertEquals(NONE, results().benevolent(AllyCard.GAIUS_BALTAR)); // nobody holds a Loyalty Card yet
    }

    @Test
    void starbuckActivatesAViperInSpaceOrLaunchesOne() {
        val viper = viperAt(GALACTICA_SPACE_3);
        val options = ((OneOf) results().benevolent(AllyCard.KARA_STARBUCK_THRACE)).options();

        assertTrue(options.contains(single(new ViperActivationRoundEvent(YOU, viper.id(), 4, false))), options.toString());
        val reserve = galacticaBoard.reserves().stream()
                .filter(Viper.class::isInstance)
                .mapToInt(ship -> ship.id())
                .min()
                .orElseThrow();
        assertTrue(options.stream().anyMatch(option -> option instanceof AllOf launch
                && launch.followups().contains(single(new ViperActivationRoundEvent(YOU, reserve, 3, false)))
                && launch.followups().getFirst() instanceof Single(LaunchViperEvent l) && l.shipType() == ShipType.VIPER),
                options.toString());
    }

    // "Assault raptors are treated as vipers, not raptors, for all game effects." (rule 11.3.2.2)
    @Test
    void starbuckMayTakeAnAssaultRaptor() {
        val inSpace = assaultRaptorAt(GALACTICA_SPACE_3);
        place(GALACTICA_SPACE_3, raider());
        val options = ((OneOf) results().benevolent(AllyCard.KARA_STARBUCK_THRACE)).options();

        assertTrue(options.contains(single(new ViperActivationRoundEvent(YOU, inSpace.id(), 4, false))), options.toString());

        ops.ship(inSpace.id()).returnToReserves();
        val launches = ((OneOf) results().benevolent(AllyCard.KARA_STARBUCK_THRACE)).options();

        assertTrue(launches.contains(all(new LaunchViperEvent(YOU, ShipType.ASSAULT_RAPTOR, GALACTICA_SPACE_2),
                new ViperActivationRoundEvent(YOU, inSpace.id(), 3, false))), launches.toString());
    }

    @Test
    void leeAdamasStrikeNeedsAnUnmannedViperWithARaider() {
        viperAt(GALACTICA_SPACE_3);
        assertEquals(NONE, results().benevolent(AllyCard.LEE_APOLLO_ADAMA));

        place(GALACTICA_SPACE_3, raider());
        assertEquals(one(new UnmannedVipersStrikeEvent(YOU), new NoOpEvent(YOU)), results().benevolent(AllyCard.LEE_APOLLO_ADAMA));
    }

    @Test
    void romoLampkinTakesYouOutOfTheBrig() {
        assertEquals(NONE, results().benevolent(ROMO_LAMPKIN));

        moveTo(BRIG, Character.KARA_STARBUCK_THRACE);
        val options = ((OneOf) results().benevolent(ROMO_LAMPKIN)).options();

        assertTrue(options.contains(single(new MoveFromBrigEvent(YOU, COMMAND))), options.toString());
        assertTrue(options.contains(single(new NoOpEvent(YOU))));
        assertFalse(options.contains(single(new MoveFromBrigEvent(YOU, BRIG))));
    }

    @Test
    void andersPushesBackOnlyCenturionsPastTheStart() {
        assertEquals(NONE, results().benevolent(AllyCard.SAMUEL_T_ANDERS));

        galacticaBoard.boardGalactica(centurion());
        assertEquals(NONE, results().benevolent(AllyCard.SAMUEL_T_ANDERS));

        galacticaBoard.advanceBoardingParty();
        assertEquals(single(new PushCenturionsBackEvent()), results().benevolent(AllyCard.SAMUEL_T_ANDERS));
    }

    private Followup draw(SkillCardColor color) {
        return single(new DrawSkillCardsOfColorEvent(YOU, color, 3));
    }

    private AllyCardFollowups results() {
        return new AllyCardFollowups(game, YOU);
    }

    // "You may choose another character to be executed. You may not choose a revealed Cylon." (rule A2.3.15.1)
    @Test
    void helenaCainDoesNotChooseARevealedCylon() {
        player(4).loyaltyCards().addOnTop(LoyaltyCard.CYLON_SEND_TO_BRIG).reveal(LoyaltyCard.CYLON_SEND_TO_BRIG);

        assertEquals(one(new AllyTargetEvent(YOU, AllyCard.HELENA_CAIN, 2), new AllyTargetEvent(YOU, AllyCard.HELENA_CAIN, 3),
                new NoOpEvent(YOU)), results().benevolent(AllyCard.HELENA_CAIN));
    }
}
