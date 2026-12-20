package xyz.zlatanov.frakkintoasters.event.newcaprica;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.engine.ProcessorRegistry;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.event.ActivateUnmannedViperEvent;
import xyz.zlatanov.frakkintoasters.event.ActivateViperEventProcessor;
import xyz.zlatanov.frakkintoasters.event.DamageHumanFighterEventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.LocationEvent;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.ViperActivation;
import xyz.zlatanov.frakkintoasters.event.action.MutinyCardPlays;
import xyz.zlatanov.frakkintoasters.event.action.QuorumCardPlays;
import xyz.zlatanov.frakkintoasters.event.action.SkillCardPlays;
import xyz.zlatanov.frakkintoasters.event.action.character.PrimacyEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.character.QuarantineEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.NecessaryRiskEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.PanicEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.ScavengingForPartsEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.SendAMessageEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AuthorizationOfBrutalForceEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.CivilianSelfDefenseEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ResourcesForGalacticaEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.RepairEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.LaunchNukeEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.LaunchNukeEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.title.PassCagTitleEventProcessor;
import xyz.zlatanov.frakkintoasters.event.board.AdvancePursuitTrackEvent;
import xyz.zlatanov.frakkintoasters.event.board.PlaceCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.character.ModificationsEventProcessor;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateCylonBasestarsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateHeavyRaidersAndCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.OfferPilotLaunchEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.OfferUnmannedViperActivationEvent;
import xyz.zlatanov.frakkintoasters.event.jump.DerelictBasestarEvent;
import xyz.zlatanov.frakkintoasters.event.jump.MoveCylonShipsToFleetBoardEvent;
import xyz.zlatanov.frakkintoasters.event.jump.RiskShipsEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.BasestarBridgeAbility;
import xyz.zlatanov.frakkintoasters.event.location.cylon.BasestarBridgeAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonRevealPowers;
import xyz.zlatanov.frakkintoasters.event.ship.*;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.BaitEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.DradisContactEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.CylonGenocidePassEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.NeedsOfThePeoplePassEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.NeedsOfThePeoplePassEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.SetATrapPassEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.StrangeBeaconPassEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.exception.InvalidActionException;
import xyz.zlatanov.frakkintoasters.state.ship.*;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Named.named;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.placeCivilianShips;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.skillCheckAbilityFollowup;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_CAN_PLACE_CENTURION;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.CYLON_DAMAGE_GALACTICA;
import static xyz.zlatanov.frakkintoasters.state.card.MutinyCard.*;
import static xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard.NEW_CAPRICA;
import static xyz.zlatanov.frakkintoasters.state.card.QuorumCard.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

/**
 * What is ignored while Galactica is away (rule 14.4): the ships in its space areas, the centurions on the Boarding
 * Party track, the damage and the repair of Galactica's and Pegasus' locations. Each effect and each offer is tried with
 * Galactica in place first, where it does something, then away, where it doesn't.
 * <p>
 * Kara "Starbuck" Thrace is player 1 and the CAG, William Adama player 2 and the Admiral, Laura Roslin player 3 and the
 * President. A basestar, a raider, a heavy raider, a civilian ship and an unmanned viper are in one space area, a
 * centurion on the track, "Research Lab" and a viper damaged, and Kara holds a "Repair" card.
 */
class GalacticaAwayTest extends TestHarness {

    private static final Location  AREA        = GALACTICA_SPACE_2;
    private static final SkillCard REPAIR_CARD = new SkillCard(1, REPAIR);

    private Viper        viper;
    private Viper        damagedViper;
    private Raider       raider;
    private CivilianShip civilianShip;
    private int          centurionId;

    @BeforeEach
    void layOut() {
        setUpGame(Game.builder(3).objective(NEW_CAPRICA).build());
        player(1).character(KARA_STARBUCK_THRACE);
        player(2).character(WILLIAM_ADAMA);
        player(3).character(LAURA_ROSLIN);
        moveTo(RESEARCH_LAB, KARA_STARBUCK_THRACE);
        moveTo(COMMAND, WILLIAM_ADAMA);
        moveTo(PRESIDENTS_OFFICE, LAURA_ROSLIN);
        cag(KARA_STARBUCK_THRACE);
        admiral(WILLIAM_ADAMA);
        president(LAURA_ROSLIN);
        basestarAt(AREA);
        raider = raiderAt(AREA);
        heavyRaiderAt(AREA);
        civilianShip = civilianShipAt(AREA);
        viper = viperAt(AREA);
        damagedViper = viper();
        place(AREA, damagedViper);
        ops.ship(damagedViper.id()).damage();
        ops.galactica().placeCenturion();
        centurionId = galacticaBoard.boardingPartyTrack().keySet().iterator().next().id();
        ops.sandbox().damage(RESEARCH_LAB);
        player(1).skillCards().addOnTop(REPAIR_CARD);
    }

    static Stream<Event> ignoredEffects() {
        return Stream.of(
                // the Cylon ship activation icons (rule 14.4.1), and with them the Cylon Fleet board (choices.md)
                new LaunchRaidersEvent(),
                new ActivateRaidersEvent(),
                new ActivateHeavyRaidersAndCenturionsEvent(),
                new ActivateCylonBasestarsEvent(),
                new AdvancePursuitTrackEvent(),
                new BasestarBridgeAbilityEvent(3, BasestarBridgeAbility.BASESTAR_OR_RAIDERS),
                // ships placed in space, civilian ones too (rule 14.4.4)
                new PlaceShipsEvent(1, 3, 1),
                new PlaceRaidersBehindEvent(2),
                new PlaceCivilianShipsInFrontEvent(1),
                new BaitEvent(),
                new DradisContactEvent(),
                new DerelictBasestarEvent(),
                new BasestarBridgeAbilityEvent(3, BasestarBridgeAbility.CAG_PLACES_CIVILIAN_SHIP),
                // ships in space moved, damaged or destroyed
                new ReturnVipersToReservesEvent(),
                new MoveCylonShipsToFleetBoardEvent(),
                new DestroyCivilianShipsEvent(1),
                new DamageVipersEvent(1, DamageVipersEvent.Area.SPACE),
                new CylonGenocidePassEvent(),
                new StrangeBeaconPassEvent(),
                // vipers launched or activated
                new OfferPilotLaunchEvent(1),
                new OfferUnmannedViperActivationEvent(1),
                // the centurions on the Boarding Party track
                new PlaceCenturionsEvent(1),
                new SetATrapPassEvent(),
                // Galactica's and Pegasus' locations
                new DamageBattlestarEvent(),
                new BasestarBridgeAbilityEvent(3, BasestarBridgeAbility.GALACTICA_DAMAGE));
    }

    @ParameterizedTest
    @MethodSource("ignoredEffects")
    void theEffectIsIgnored(Event effect) {
        if (effect instanceof OfferPilotLaunchEvent) {
            moveTo(HANGAR_DECK, KARA_STARBUCK_THRACE);
        }
        val here = GameSnapshot.of(game);
        assertTrue(run(effect) != NONE || !here.equals(GameSnapshot.of(game)), "It does nothing with Galactica in place");

        layOut();
        ops.newCaprica().start();
        val away = GameSnapshot.of(game);
        assertEquals(NONE, run(effect));
        assertEquals(away, GameSnapshot.of(game));
    }

    static Stream<Named<Predicate<GalacticaAwayTest>>> withdrawnOffers() {
        return Stream.of(
                named("an unmanned viper's activation", t -> ActivateViperEventProcessor.canActivateUnmanned(t.game)),
                named("Combat Veteran", t -> SkillCardPlays.canPlay(t.game, t.player(1), COMBAT_VETERAN)),
                named("Unorthodox Plan", t -> SkillCardPlays.canPlay(t.game, t.player(1), UNORTHODOX_PLAN)),
                named("Protect the Fleet", t -> skillCheckAbilityFollowup(t.game, PROTECT_THE_FLEET) != NONE),
                named("the nuke", t -> LaunchNukeEventProcessor.canAct(t.game, t.player(2))),
                named("the CAG's title", t -> PassCagTitleEventProcessor.canAct(t.game, t.player(1))),
                named("Panic", t -> t.canPlay(PANIC)),
                named("Scavenging for Parts", t -> t.canPlay(SCAVENGING_FOR_PARTS)),
                named("Send a Message", t -> t.canPlay(SEND_A_MESSAGE)),
                named("Unauthorized Usage", t -> t.canPlay(UNAUTHORIZED_USAGE)),
                named("Authorization of Brutal Force", t -> t.canPlay(AUTHORIZATION_OF_BRUTAL_FORCE)),
                named("Civilian Self Defense", t -> t.canPlay(CIVILIAN_SELF_DEFENSE)),
                named("Needs of the People", t -> NeedsOfThePeoplePassEventProcessor.canRepair(t.game)),
                named("Primacy", t -> PrimacyEventProcessor.canUse(t.game, t.player(1))),
                named("Quarantine", t -> QuarantineEventProcessor.canUse(t.game, t.player(1))),
                named("the CAG's civilian ships", t -> placeCivilianShips(t.game, 1) != NONE),
                named("a revealed Cylon's centurion", t -> t.hasPower(CYLON_CAN_PLACE_CENTURION)),
                named("a revealed Cylon's damage", t -> t.hasPower(CYLON_DAMAGE_GALACTICA)));
    }

    @ParameterizedTest
    @MethodSource("withdrawnOffers")
    void theOfferIsWithdrawn(Predicate<GalacticaAwayTest> offer) {
        assertTrue(offer.test(this), "It isn't offered with Galactica in place");

        ops.newCaprica().start();

        assertFalse(offer.test(this));
    }

    // Also from afar, e.g. through "Organized" or "Unorthodox Plan".
    @ParameterizedTest
    @EnumSource(value = Location.class, names = {"COMMAND", "COMMUNICATIONS", "HANGAR_DECK", "ARMORY", "WEAPONS_CONTROL",
            "PEGASUS_CIC", "MAIN_BATTERIES"})
    void theLocationHasNoAction(Location location) {
        assertTrue(LocationEvent.canAct(game, player(1), location));

        ops.newCaprica().start();

        assertFalse(LocationEvent.canAct(game, player(1), location));
    }

    @Test
    void theCylonFleetHasNoAction() {
        assertTrue(LocationEvent.canAct(game, player(2), CYLON_FLEET));

        ops.newCaprica().start();

        assertFalse(LocationEvent.canAct(game, player(2), CYLON_FLEET));
        assertTrue(LocationEvent.canAct(game, player(2), CAPRICA));
    }

    // A client may send what isn't offered.
    @Test
    void whatIsWithdrawnIsRefused() {
        hold(PANIC, SCAVENGING_FOR_PARTS, SEND_A_MESSAGE);
        presidentHand.addOnTop(AUTHORIZATION_OF_BRUTAL_FORCE).addOnTop(CIVILIAN_SELF_DEFENSE);
        val inputs = List.of(
                new ActivateUnmannedViperEvent(1, ViperActivation.launch(ShipType.VIPER, GALACTICA_SPACE_4)),
                new ActivateUnmannedViperEvent(1, ViperActivation.move(viper.id(), GALACTICA_SPACE_1)),
                new ActivateUnmannedViperEvent(1, ViperActivation.attack(viper.id(), raider.id())),
                new ActivateUnmannedViperEvent(1, ViperActivation.escort(viper.id(), civilianShip.id())),
                new LaunchNukeEvent(2, AREA),
                new PanicEvent(1),
                new ScavengingForPartsEvent(1, civilianShip.id()),
                new SendAMessageEvent(1, centurionId),
                new AuthorizationOfBrutalForceEvent(3, List.of(raider.id())),
                new CivilianSelfDefenseEvent(3, civilianShip.id(), ShipType.RAIDER));
        inputs.forEach(input -> assertDoesNotThrow(() -> prepare(input), input.toString()));

        ops.newCaprica().start();

        inputs.forEach(this::assertRefused);
    }

    // "Locations on Galactica and Pegasus may neither be damaged nor repaired" (rule 14.4): the damaged vipers are.
    @Test
    void onlyVipersAreRepaired() {
        presidentHand.addOnTop(RESOURCES_FOR_GALACTICA);
        assertDoesNotThrow(() -> prepare(new RepairEvent(1, REPAIR_CARD, List.of())));

        ops.newCaprica().start();

        assertRefused(new RepairEvent(1, REPAIR_CARD, List.of()));
        assertRefused(new NeedsOfThePeoplePassEvent(3, RESEARCH_LAB));
        assertRefused(new ResourcesForGalacticaEvent(3, RESEARCH_LAB, List.of(damagedViper.id())));
        run(new ResourcesForGalacticaEvent(3, null, List.of(damagedViper.id())));
        assertTrue(galacticaBoard.reserves().contains(damagedViper));
        assertTrue(galacticaBoard.isDamaged(RESEARCH_LAB));
    }

    // The vipers in the "Reserves" aren't in a space area.
    @Test
    void onlyVipersInTheReservesAreDamaged() {
        val inReserves = galacticaBoard.reserves().stream().filter(Viper.class::isInstance).findFirst().orElseThrow();
        assertTrue(DamageHumanFighterEventProcessor.canBeDamaged(game, viper.id()));

        ops.newCaprica().start();

        assertFalse(DamageHumanFighterEventProcessor.canBeDamaged(game, viper.id()));
        assertTrue(DamageHumanFighterEventProcessor.canBeDamaged(game, inReserves.id()));
        val candidates = DamageVipersEventProcessor.candidates(game, DamageVipersEvent.Area.SPACE_OR_RESERVES);
        assertFalse(candidates.isEmpty());
        assertTrue(candidates.stream().allMatch(fighter -> galacticaBoard.reserves().contains(fighter)));
    }

    // "Raptors may still be risked as normal" (rule 14.4.5).
    @Test
    void raptorsAreStillRisked() {
        ops.newCaprica().start();

        assertDoesNotThrow(() -> prepare(new RiskShipsEvent(2, RiskShipsEvent.Risk.ICY_MOON)));
        assertTrue(SkillCardPlays.canPlay(game, player(1), LAUNCH_SCOUT));
        assertTrue(SkillCardPlays.canPlay(game, player(1), SCOUTING_FOR_FUEL));
    }

    // A larger effect goes on without its ignored part (choices.md): "Necessary Risk" gains its food and asks for no
    // space area, "Clipped Wings" repairs the damaged vipers and leaves the one in space.
    @Test
    void theRestOfALargerEffectStays() {
        hold(NECESSARY_RISK, CLIPPED_WINGS);
        ops.newCaprica().start();

        assertTrue(canPlay(NECESSARY_RISK));
        assertRefused(new NecessaryRiskEvent(1, AREA));
        assertNotEquals(NONE, run(new NecessaryRiskEvent(1, null)));
        assertTrue(canPlay(CLIPPED_WINGS));
    }

    // Simon's pick of an activation would do nothing, so the Activate Cylon Ships step doesn't ask him.
    @Test
    void modificationsIsNotOffered() {
        ops.player(3).removeCharacter();
        player(3).character(SIMON_ONEIL);
        val activation = new NoOpEvent(1);
        assertNotEquals(Followup.single(activation), ModificationsEventProcessor.offer(game, activation));

        ops.newCaprica().start();

        assertEquals(Followup.single(activation), ModificationsEventProcessor.offer(game, activation));
        assertEquals(NONE, ModificationsEventProcessor.offerWithoutCard(game));
    }

    private boolean canPlay(MutinyCard card) {
        return MutinyCardPlays.canPlay(game, player(1), card);
    }

    private boolean canPlay(QuorumCard card) {
        return QuorumCardPlays.canPlay(game, player(3), card);
    }

    private boolean hasPower(LoyaltyCard card) {
        return CylonRevealPowers.power(game, 1, card) != NONE;
    }

    private void hold(MutinyCard... cards) {
        for (val card : cards) {
            player(1).mutinyCards().addOnTop(card);
        }
    }

    private void prepare(Event event) {
        ProcessorRegistry.create(event).prepare(game, event);
    }

    private Followup run(Event event) {
        return ProcessorRegistry.create(event).prepare(game, event).run(ops);
    }

    private void assertRefused(Event event) {
        assertThrows(InvalidActionException.class, () -> prepare(event), event.toString());
    }
}
