package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.FillTraumaPoolEvent;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.AllyFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.event.action.GrantEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ConsolidatePowerEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.CriticalSituationEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.StateOfEmergencyEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.OrderGalacticaToLeaveEvent;
import xyz.zlatanov.frakkintoasters.event.ally.AllyTargetEvent;
import xyz.zlatanov.frakkintoasters.event.character.ManipulativeEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateCylonBasestarsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateHeavyRaidersAndCenturionsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.crossroads.CrossroadsTargetEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.BasestarBridgeAbility;
import xyz.zlatanov.frakkintoasters.event.location.cylon.BasestarBridgeAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.BasestarBridgeEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.BasestarBridgeShipsEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.CapricaPlaySuperCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.CylonFleetEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.HumanFleetInfiltrateEvent;
import xyz.zlatanov.frakkintoasters.event.location.newcaprica.OccupationAuthorityCylonEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.MainBatteriesEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.PegasusCicEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.ActivateOccupationForceEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.MoveFromDetentionEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.NewCapricaPhaseEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextAdmiralEventProcessor;
import xyz.zlatanov.frakkintoasters.event.officials.DetermineNextCagEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.ReturnToResurrectionShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.sandbox.DamageLocationEvent;
import xyz.zlatanov.frakkintoasters.event.ship.LaunchRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceShipsEvent;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceShipsEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.BaitEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.event.turn.MovementStepEvent;
import xyz.zlatanov.frakkintoasters.projection.LiveUpdateProjection;
import xyz.zlatanov.frakkintoasters.projection.Viewer;
import xyz.zlatanov.frakkintoasters.state.Title;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;
import xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.CylonShip;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.track.Pursuit;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class ModulesTest extends FaqHarness {

    @BeforeEach
    void setUpGame() {
        newGame(4);
        seats();
    }

    private void seats() {
        seat(1, SAUL_TIGH, COMMAND);
        seat(2, LOUANNE_KAT_KATRAINE, RESEARCH_LAB);
        seat(3, KARL_HELO_AGATHON, HANGAR_DECK);
        seat(4, LAURA_ROSLIN, ADMIRALS_QUARTERS);
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
    }

    // "Does the "structural damage" token on a basestar affect shots made at it by Pegasus CIC?" "They affect die rolls and
    // therefore affect CIC rolls against it."
    @Test
    void structuralDamageAddsToTheRollOfPegasusCic() {
        seat(1, SAUL_TIGH, PEGASUS_CIC);
        stack(BASESTAR_DAMAGE, BasestarDamage.STRUCTURAL_DAMAGE, BasestarDamage.DISABLED_WEAPONS);
        setUp(ops -> ops.galactica().placeBasestar(GALACTICA_SPACE_1));
        setUp(ops -> ops.ship(basestar()).damage());
        rolls(2);

        run(new PegasusCicEvent(1, basestar()));

        assertIdle();
        assertEquals(List.of(BasestarDamage.STRUCTURAL_DAMAGE, BasestarDamage.DISABLED_WEAPONS), damageOfTheBasestar());
    }

    // "Hotshot" isn't a die roll, so the token adds nothing to it (as in PegasusCharactersTest).
    @Test
    void structuralDamageAddsNothingToAHotshotAtPegasusCic() {
        seat(2, SAUL_TIGH, COMMAND);
        seat(1, LOUANNE_KAT_KATRAINE, PEGASUS_CIC);
        stack(BASESTAR_DAMAGE, BasestarDamage.STRUCTURAL_DAMAGE, BasestarDamage.DISABLED_WEAPONS, BasestarDamage.DISABLED_HANGAR_BAY);
        setUp(ops -> ops.galactica().placeBasestar(GALACTICA_SPACE_1));
        setUp(ops -> ops.ship(basestar()).damage());
        hand(1, card(3, LAUNCH_SCOUT));

        run(new PegasusCicEvent(1, basestar()));
        submit(1, new UseRollAbilityEvent(1, CharacterAbility.HOTSHOT, card(3, LAUNCH_SCOUT), null)); // 5

        assertEquals(List.of(BasestarDamage.STRUCTURAL_DAMAGE, BasestarDamage.DISABLED_WEAPONS), damageOfTheBasestar());
    }

    private List<BasestarDamage> damageOfTheBasestar() {
        return galactica().shipsInSpace(Basestar.class).getFirst().damage();
    }

    // "Can Evasive Maneuvers be used to reroll the activation of Main Batteries if it caused damage to a viper?" "No, the
    // damage to the viper is not caused by an attack, it is collateral damage."
    @Test
    void evasiveManeuversRerollNoMainBatteries() {
        seat(1, SAUL_TIGH, MAIN_BATTERIES);
        hand(1, card(1, EVASIVE_MANOEUVRES));
        hand(2, card(1, EVASIVE_MANOEUVRES));
        val viper = viperIn(GALACTICA_SPACE_2);
        rolls(2);

        run(new MainBatteriesEvent(1, GALACTICA_SPACE_2));

        assertIdle();
        assertFalse(ids(HumanFighter.class).contains(viper));
    }

    // "could a Cylon still play "Bomb on Colonial One," even though Colonial One is not in play?" "Yes, the -2 morale would
    // still apply if the check fails."
    @Test
    void bombOnColonialOneCostsMoraleAfterGalacticasReturn() {
        newCaprica(SAUL_TIGH);
        setUp(ops -> ops.newCaprica().returnGalactica());
        reveal(2, LoyaltyCard.CYLON_REDUCE_MORALE);
        stack(SUPER_CRISIS, SuperCrisisCard.BOMB_ON_COLONIAL_1);
        setUp(ops -> {
            ops.player(2).drawSuperCrisisCard();
            ops.player(2).moveTo(CAPRICA);
        });
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
        val morale = galactica().morale();

        run(new CapricaPlaySuperCrisisCardEvent(2, SuperCrisisCard.BOMB_ON_COLONIAL_1));
        passAll();

        assertEquals(morale - 2, galactica().morale());
    }

    // "If a Cylon leader is in Detention when the Admiral ends the game by jumping away from New Caprica, is he executed? Does
    // this mean he no longer counts as being infiltrated": "Yes, he is executed, and therefore no longer infiltrating".
    @Test
    void aLeaderInDetentionNoLongerInfiltratesOnceGalacticaLeft() {
        newGame(4, ObjectiveCard.NEW_CAPRICA);
        seats();
        seat(2, CAVIL, RESURRECTION_SHIP);
        setUp(ops -> ops.player(2).infiltrateGalactica(WEAPONS_CONTROL));
        run(new NewCapricaPhaseEvent());
        assertAt(RESISTANCE_HQ, CAVIL);
        assertTrue(player(2).isInfiltrating());
        admiral(1);
        setUp(ops -> {
            ops.player(2).moveTo(DETENTION);
            ops.newCaprica().returnGalactica();
        });

        run(new OrderGalacticaToLeaveEvent(1));

        assertFalse(engine.view().player(2).isInfiltrating());
        assertNotEquals(DETENTION, engine.view().locate(CAVIL).orElse(null));
    }

    // "A leader who was NOT infiltrating is moved to Occupation Authority." "There is no way to START infiltrating if you did
    // not begin the NC phase infiltrating ... until Galactica returns."
    @Test
    void aLeaderInfiltratesAgainOnlyOnceGalacticaIsBack() {
        newCaprica(CAVIL);
        seat(1, CAVIL, OCCUPATION_AUTHORITY);
        assertInvalid(new MoveEvent(1, HUMAN_FLEET, null));
        assertInvalid(new HumanFleetInfiltrateEvent(1, COMMAND));
        setUp(ops -> ops.newCaprica().returnGalactica());
        seat(1, CAVIL, HUMAN_FLEET);

        run(new HumanFleetInfiltrateEvent(1, COMMAND));

        assertAt(COMMAND, CAVIL);
        assertTrue(player(1).isInfiltrating());
    }

    // "He may, as an action, stop infiltrating and go to the medical center (unless Galactica has returned, in which case he
    // goes to the Resurrection Ship)."
    @Test
    void aLeaderStopsInfiltratingAtTheMedicalCenter() {
        newCaprica(SAUL_TIGH);
        seat(2, CAVIL, RESURRECTION_SHIP);
        setUp(ops -> ops.player(2).infiltrateGalactica(WEAPONS_CONTROL));
        setUp(ops -> ops.player(2).moveTo(SHIPYARD));
        run(new ReturnToResurrectionShipEvent(2));
        assertAt(MEDICAL_CENTER, CAVIL);

        setUp(ops -> ops.newCaprica().returnGalactica());
        setUp(ops -> ops.player(2).infiltrateGalactica(WEAPONS_CONTROL));
        run(new ReturnToResurrectionShipEvent(2));
        assertAt(RESURRECTION_SHIP, CAVIL);
    }

    // "If you activate Occupation Authority (Cylon) when there are no forces on the board, what happens?" "Two are added to
    // the first location."
    @Test
    void occupationAuthorityAddsTwoForcesToAnEmptyBoard() {
        newCaprica(CAVIL);
        setUp(ops -> OCCUPATION.forEach(location -> {
            while (forces(location) > 0) {
                ops.newCaprica().destroyOccupationForce(location);
            }
        }));

        run(new OccupationAuthorityCylonEvent(1));

        assertIdle();
        assertEquals(List.of(2, 0, 0), OCCUPATION.stream().map(this::forces).toList());
    }

    // "The board overrides the rulebook here, and only 1 force is activated. One additional force is then placed on the
    // Occupation Authority square."
    @Test
    void occupationAuthorityActivatesOneForce() {
        newCaprica(CAVIL);
        setUp(ops -> {
            ops.newCaprica().placeOccupationForce(OCCUPATION_AUTHORITY);
            ops.newCaprica().placeOccupationForce(SHIPYARD);
        });
        val before = OCCUPATION.stream().map(this::forces).toList();
        assertEquals(List.of(1, 0, 1), before);
        val locked = engine.view().boards().newCaprica().lockedShips().size();

        run(new OccupationAuthorityCylonEvent(1));
        choose(1, new ActivateOccupationForceEvent(1, OCCUPATION_AUTHORITY));
        assertEquals(List.of(1, 1, 1), OCCUPATION.stream().map(this::forces).toList());
        assertEquals(locked, engine.view().boards().newCaprica().lockedShips().size());

        run(new OccupationAuthorityCylonEvent(1));
        choose(1, new ActivateOccupationForceEvent(1, SHIPYARD));
        assertEquals(List.of(2, 1, 0), OCCUPATION.stream().map(this::forces).toList());
        assertEquals(locked - 1, engine.view().boards().newCaprica().lockedShips().size());
    }

    private static final List<Location> OCCUPATION = List.of(OCCUPATION_AUTHORITY, BREEDERS_CANYON, SHIPYARD);

    private int forces(Location location) {
        return engine.view().boards().newCaprica().occupationForces(location);
    }

    // "All human players (and only humans can be in the Brig, Cylon leaders count as human players) go to Resistance HQ."
    @Test
    void thePrisonersStartAtResistanceHq() {
        newGame(4, ObjectiveCard.NEW_CAPRICA);
        seats();
        setUp(ops -> ops.player(1).moveTo(BRIG));

        run(new NewCapricaPhaseEvent());

        assertAt(RESISTANCE_HQ, SAUL_TIGH);
    }

    // "Where can a player who passes the check in Detention move to?" "Any location on New Caprica."
    @Test
    void aPassInDetentionLeadsToAnyLocationOnNewCaprica() {
        newCaprica(SAUL_TIGH);
        setUp(ops -> ops.newCaprica().returnGalactica());
        setUp(ops -> ops.player(1).moveTo(DETENTION));

        for (val location : List.of(RESISTANCE_HQ, OCCUPATION_AUTHORITY, BREEDERS_CANYON, SHIPYARD)) {
            run(new MoveFromDetentionEvent(1, location));
            assertAt(location, SAUL_TIGH);
            setUp(ops -> ops.player(1).moveTo(DETENTION));
        }
        assertInvalid(new MoveFromDetentionEvent(1, COMMAND));
    }

    // "If civilian ships would be put on the board after Galactica returns from a treachery card or Super Crisis, where do the
    // ships come from?" "The ships are in play, and subject to component limitations. They can't be moved."
    @Test
    void noCivilianShipIsPlacedWhileAllOfThemAreInTheStacks() {
        newCaprica(SAUL_TIGH);
        setUp(ops -> ops.newCaprica().returnGalactica());
        assertEquals(0, engine.view().decks().civilianShipsLeft());
        val locked = engine.view().boards().newCaprica().lockedShips();

        run(new BaitEvent(), new PlaceShipsEvent(0, 0, 2));
        passAll();

        assertTrue(ids(CivilianShip.class).isEmpty());
        assertEquals(locked, engine.view().boards().newCaprica().lockedShips());
    }

    // What a player in "Detention" can do: "use any character abilities, including Ellen's ..., except Apollo Alert Viper
    // Pilot", "play movement abilities", "take any action from your hand", and he can't "move from the spot".
    @Test
    void aPrisonerInDetentionActsButDoesNotMove() {
        newCaprica(ELLEN_TIGH);
        president(2);
        setUp(ops -> {
            ops.player(1).moveTo(DETENTION);
            ops.player(1).gainMiracleToken();
        });
        hand(1, card(3, CRITICAL_SITUATION), card(1, CONSOLIDATE_POWER));

        run(new ManipulativeEvent(1, Title.PRESIDENT));
        assertEquals(ELLEN_TIGH, game().president());
        assertInvalid(new MoveEvent(1, SHIPYARD, null));
        assertInvalid(new GrantEvent(1, GrantEvent.Grant.MOVE, null));
        run(new MovementStepEvent());
        assertFalse(asksFor(MoveEvent.class));
        submit(1, new CriticalSituationEvent(1, card(3, CRITICAL_SITUATION)));
        submit(1, new ConsolidatePowerEvent(1, card(1, CONSOLIDATE_POWER)));
        assertAsksFor(DrawSkillCardsEvent.class);
    }

    // "Can revealed Cylons be chosen by ally card/crossroads abilities that say "player" (not "human player")?" "Yes, but not
    // if the ability involves choosing someone to send to the Brig. ... you may only choose a human player to execute."
    @Test
    void aRevealedCylonIsAPlayerOfTheAlliesAndTheCrossroads() {
        ionianNebula();
        reveal(3, LoyaltyCard.CYLON_REDUCE_MORALE);

        assertInvalid(new AllyTargetEvent(1, AllyCard.SAUL_TIGH, 3));
        assertInvalid(new AllyTargetEvent(1, AllyCard.HELENA_CAIN, 3));
        run(new CrossroadsTargetEvent(1, CrossroadsCard.TESTIMONY, TraumaToken.BENEVOLENT, 3));
        passAll();
    }

    // "If a trauma token is discarded from a card without being resolved ... it is returned to the pool of unused trauma tokens
    // face down without being revealed".
    @Test
    void aDiscardedTraumaTokenIsNotRevealed() {
        ionianNebula();
        pool(3, 0, 0);
        setUp(ops -> {
            ops.allies().place(AllyCard.HELENA_CAIN, null);
            ops.trauma().placeOnAlly(AllyCard.HELENA_CAIN);
        });
        stack(ALLY, AllyCard.BILLY_KEIKEYA); // her replacement
        val location = AllyCard.HELENA_CAIN.location();
        assertEquals(TraumaToken.BENEVOLENT, game().allies().ally(AllyCard.HELENA_CAIN).orElseThrow().token());

        val before = engine.journal().entries().size();

        run(new DamageLocationEvent(location));

        assertTrue(game().allies().ally(AllyCard.HELENA_CAIN).isEmpty());
        // back in the pool, which gives the ally's replacement one
        assertEquals(3, game().trauma().poolSize() + game().allies().inPlay().size());
        for (int player = 1; player <= 4; player++) {
            val seen = LiveUpdateProjection.of(engine.journal().entries(), before, Viewer.player(player)).toString();
            assertTrue(seen.contains("HELENA_CAIN"), seen);
            assertFalse(seen.contains("BENEVOLENT"), seen);
        }
    }

    // "Critical Situation happens during the movement step; encountering allies happens at the end of that phase. Resolve any
    // action granted by Critical Situation fully ..., then check for allies present in the current player's (possibly new)
    // location."
    @Test
    void theAlliesWaitForTheActionOfACriticalSituation() {
        ionianNebula();
        pool(5, 5, 0);
        seat(1, SAUL_TIGH, HANGAR_DECK);
        setUp(ops -> {
            ops.allies().place(AllyCard.CHIEF_GALEN_TYROL, null);
            ops.trauma().placeOnAlly(AllyCard.CHIEF_GALEN_TYROL);
        });
        assertEquals(HANGAR_DECK, AllyCard.CHIEF_GALEN_TYROL.location());
        hand(1, card(3, CRITICAL_SITUATION), card(6, STATE_OF_EMERGENCY));

        run(new MovementStepEvent());
        submit(1, new CriticalSituationEvent(1, card(3, CRITICAL_SITUATION)));
        submit(1, new StateOfEmergencyEvent(1, card(6, STATE_OF_EMERGENCY)));
        submit(1, new MoveEvent(1, COMMAND, null));
        assertEquals(List.of(), facts(AllyFact.AllyEncountered.class));
        passAll();

        assertEquals(List.of(), facts(AllyFact.AllyEncountered.class));
        assertTrue(game().allies().ally(AllyCard.CHIEF_GALEN_TYROL).isPresent());
    }

    // "The human player will draw two trauma tokens at once (due to component restriction), resolve the inevitable execution,
    // and finally draw three new non-disaster trauma tokens for his/her newly chosen character."
    @Test
    void aDrawOfTwoDisastersExecutesOnce() {
        ionianNebula();
        pool(2, 1, 2);
        setUp(ops -> {
            ops.sandbox().giveTraumaToken(1, TraumaToken.BENEVOLENT);
            ops.sandbox().giveTraumaToken(1, TraumaToken.BENEVOLENT);
            ops.sandbox().giveTraumaToken(1, TraumaToken.ANTAGONISTIC);
        });

        run(new DrawTraumaEvent(1, 3));
        submit(1, new SelectCharacterEvent(1, WILLIAM_ADAMA));
        passAll();

        assertEquals(1, facts(PlayerFact.CharacterSelected.class).size());
        assertEquals(List.of(TraumaToken.BENEVOLENT, TraumaToken.BENEVOLENT, TraumaToken.ANTAGONISTIC),
                game().player(1).trauma().stream().sorted().toList());
        assertEquals(2, game().trauma().pool().get(TraumaToken.DISASTER));
    }

    // "If a Crisis or other game effect says to put a civilian ship in a specific location, does the CAG choose where to place
    // them instead?" "No. The CAG only chooses when there is no location specified."
    @Test
    void theCagPlacesOnlyTheShipsWithoutALocation() {
        cag(2);
        run(new PlaceShipsEvent(0, 0, 1));
        assertIdle();
        assertEquals(1, galactica().shipsIn(PlaceShipsEventProcessor.BEHIND, CivilianShip.class).size());

        run(new BasestarBridgeAbilityEvent(1, BasestarBridgeAbility.CAG_PLACES_CIVILIAN_SHIP));
        assertEquals(2, asked());
        assertAsksFor(PlaceCivilianShipEvent.class);
        submit(2, new PlaceCivilianShipEvent(2, GALACTICA_SPACE_3));
        assertEquals(1, galactica().shipsIn(GALACTICA_SPACE_3, CivilianShip.class).size());
    }

    // "If all humans are in the Brig, who gets the CAG title?" "follow the same rules as for the Admiral title."
    @Test
    void theHighestInLineOfTheBrigIsCagWhileEveryHumanIsInIt() {
        setUp(ops -> {
            for (int player = 1; player <= 4; player++) {
                ops.player(player).moveTo(BRIG);
            }
        });

        run(new DetermineNextCagEvent(), new DetermineNextAdmiralEvent());

        assertEquals(LOUANNE_KAT_KATRAINE, game().cag());
        assertEquals(DetermineNextAdmiralEventProcessor.LINE_OF_SUCCESSION.stream()
                .filter(Set.of(SAUL_TIGH, LOUANNE_KAT_KATRAINE, KARL_HELO_AGATHON, LAURA_ROSLIN)::contains)
                .findFirst().orElseThrow(), game().admiral());
    }

    // "If you activate Cylon ships by means other than an icon ..., do you follow all normal rules, including using the Reserve
    // Board and possibly advancing the pursuit marker, as if it were an icon?" "Yes."
    @Test
    void theCylonFleetActivatesLikeAnIcon() {
        cylonAt(CYLON_FLEET);
        rolls(4);

        run(new CylonFleetEvent(1, ShipType.RAIDER));

        assertAsksFor(PlaceCivilianShipEvent.class);
        assertEquals(1, fleet(CYLON_FLEET_SPACE_4, Raider.class));
        assertEquals(Pursuit.ONE_CIVILIAN_SHIP, engine.view().boards().cylonFleet().pursuitTrack());
    }

    // "to launch 2 raiders and 1 heavy raider from each basestar, while no basestars are in play": "Absolutely nothing. The
    // pursuit marker does not advance."
    @Test
    void theCylonFleetLaunchesNothingWithoutABasestar() {
        cylonAt(CYLON_FLEET);

        run(new CylonFleetEvent(1, null));

        assertIdle();
        assertTrue(raiders().isEmpty());
        assertEquals(Pursuit.START, engine.view().boards().cylonFleet().pursuitTrack());
    }

    // "You choose both actions at the same time and then resolve them one at a time."
    @Test
    void bothAbilitiesOfTheBasestarBridgeAreChosenFirst() {
        cylonAt(BASESTAR_BRIDGE);
        rolls(8);
        val jumpOrPursuit = new BasestarBridgeAbilityEvent(1, BasestarBridgeAbility.JUMP_OR_PURSUIT);
        val ships = new BasestarBridgeAbilityEvent(1, BasestarBridgeAbility.BASESTAR_OR_RAIDERS);

        run(new BasestarBridgeEvent(1, BasestarBridgeAbility.JUMP_OR_PURSUIT));
        assertEquals(1, rollsLeft());
        choose(1, all(jumpOrPursuit, ships));

        assertEquals(0, rollsLeft());
        submit(2, new PlaceCivilianShipEvent(2, GALACTICA_SPACE_3)); // the pursuit track's
        assertAsksFor(BasestarBridgeShipsEvent.class);
    }

    // "If activating raiders (or heavy raiders) and there are none on the main board and none in supply (i.e., all are on the
    // reserve board), and there is at least one launch-capable basestar on the main board": "pull ships one-at-a-time from the
    // lowest-numbered sector on the reserve board until enough ships have been placed. Do not advance the pursuit track."
    @Test
    void aLaunchTakesTheRaidersOfTheCylonFleetWhenTheSupplyIsEmpty() {
        setUp(ops -> {
            ops.cylonFleet().place(ShipType.RAIDER, CYLON_FLEET_SPACE_2);
            while (game().cylonShips().available(ShipType.RAIDER) > 0) {
                ops.cylonFleet().place(ShipType.RAIDER, CYLON_FLEET_SPACE_5_6);
            }
            ops.galactica().placeBasestar(GALACTICA_SPACE_1);
        });
        val others = fleet(CYLON_FLEET_SPACE_5_6, Raider.class);

        run(new ActivateRaidersEvent());

        assertIdle();
        assertEquals(2, galactica().shipsIn(GALACTICA_SPACE_1, Raider.class).size());
        assertEquals(0, fleet(CYLON_FLEET_SPACE_2, Raider.class));
        assertEquals(others - 1, fleet(CYLON_FLEET_SPACE_5_6, Raider.class));
        assertEquals(Pursuit.START, engine.view().boards().cylonFleet().pursuitTrack());
    }

    // "there being only one basestar on the main game board and it having damaged weapons (Activate Basestars) or hangars
    // (Activate Raiders ..., Activate Heavy Raiders ..., Launch Raiders)": "Nothing happens."
    @Test
    void aLoneDamagedBasestarDoesNothing() {
        stack(BASESTAR_DAMAGE, BasestarDamage.DISABLED_WEAPONS, BasestarDamage.DISABLED_HANGAR_BAY);
        setUp(ops -> ops.galactica().placeBasestar(GALACTICA_SPACE_1));
        setUp(ops -> {
            ops.ship(basestar()).damage();
            ops.ship(basestar()).damage();
        });

        run(new ActivateCylonBasestarsEvent(), new ActivateRaidersEvent(), new ActivateHeavyRaidersAndCenturionsEvent(),
                new LaunchRaidersEvent(3, true));

        assertIdle();
        assertEquals(1, ids(CylonShip.class).size());
        assertEquals(Pursuit.START, engine.view().boards().cylonFleet().pursuitTrack());
    }

    private void ionianNebula() {
        newGame(4, ObjectiveCard.IONIAN_NEBULA);
        seats();
    }

    private void pool(int benevolent, int antagonistic, int disaster) {
        val pool = game().trauma().pool();
        run(new FillTraumaPoolEvent(benevolent - pool.get(TraumaToken.BENEVOLENT),
                antagonistic - pool.get(TraumaToken.ANTAGONISTIC), disaster - pool.get(TraumaToken.DISASTER)));
    }

    private void cylonAt(Location location) {
        cag(2);
        seat(1, CAVIL, location);
    }

    private int fleet(Location area, Class<? extends Ship> type) {
        return engine.view().boards().cylonFleet().shipsIn(area, type).size();
    }
}
