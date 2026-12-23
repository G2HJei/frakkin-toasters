package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.OpsEvent;
import xyz.zlatanov.frakkintoasters.engine.RunEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.PeacefulResistanceEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.RuinedReputationEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.SendAMessageEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.UnauthorizedUsageEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.ViolentProtestEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.BuildNukeEvent;
import xyz.zlatanov.frakkintoasters.event.character.ModificationsEvent;
import xyz.zlatanov.frakkintoasters.event.deck.Discard1MutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.UseRollAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.BridgeEvent;
import xyz.zlatanov.frakkintoasters.event.location.demetrius.CaptainsCabinEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.EngineRoomEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawMutinyCardEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageGalacticaEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.ExploitAWeaknessEvent;
import xyz.zlatanov.frakkintoasters.event.turn.ActivateCylonShipsStepEvent;
import xyz.zlatanov.frakkintoasters.event.turn.PrepareForJumpStepEvent;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionOutcome;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CylonActivation;
import xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class MutinyAndDemetriusTest extends FaqHarness {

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
        president(4);
        admiral(1);
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
    }

    // "What happens if original Helo receives too many Mutiny cards while Stranded?" "He discards down to one Mutiny Card (or
    // two, if he's the Mutineer), but does not move to the "Brig.""
    @Test
    void aStrandedHeloDiscardsAndDoesNotMove() {
        setUp(ops -> ops.player(3).removeCharacter());
        setUp(ops -> ops.player(3).selectCharacter(KARL_HELO_AGATHON));
        mutiny(3, MutinyCard.WEAPONS_ARMED);
        stack(DeckId.MUTINY, MutinyCard.ASSUME_COMMAND);

        run(new DrawMutinyCardEvent(3));
        submit(3, new Discard1MutinyCardEvent(3, MutinyCard.WEAPONS_ARMED));

        assertIdle();
        assertEquals(List.of(MutinyCard.ASSUME_COMMAND), player(3).mutinyCards().cards());
        assertTrue(engine.view().locate(KARL_HELO_AGATHON).isEmpty());

        deal(3, LoyaltyCard.MUTINEER);
        stack(DeckId.MUTINY, MutinyCard.WEAPONS_ARMED);
        run(new DrawMutinyCardEvent(3));
        assertIdle();
        assertEquals(2, player(3).mutinyCards().size());
    }

    // "Can Build Nuke be played after Unauthorized Usages?" "Yes."
    // "How does Unauthorized Usage work with the Cylon Fleet Board?" "Target a space area using the rules on the Exodus Admiral
    // card."
    @Test
    void aNukeIsBuiltAfterUnauthorizedUsage() {
        mutiny(1, MutinyCard.UNAUTHORIZED_USAGE);
        setUp(ops -> ops.galactica().placeBasestar(GALACTICA_SPACE_2));
        hand(2, card(6, BUILD_NUKE));
        rolls(4);

        run(new UnauthorizedUsageEvent(1, GALACTICA_SPACE_2));
        passAll();
        assertEquals(0, game().nukes());
        assertTrue(ids(Basestar.class).isEmpty());

        run(new BuildNukeEvent(2, card(6, BUILD_NUKE)));
        assertEquals(1, game().nukes());

        mutiny(1, MutinyCard.UNAUTHORIZED_USAGE);
        assertInvalid(new UnauthorizedUsageEvent(1, CYLON_FLEET_SPACE_2));
    }

    // "Can a player play Peaceful Resistance while in the Brig, or while the Admiral is in the Brig?" "Yes to both, but in both
    // cases the player who played the card remains in the "Brig.""
    @Test
    void peacefulResistanceIsPlayedFromTheBrig() {
        mutiny(2, MutinyCard.PEACEFUL_RESISTANCE);
        setUp(ops -> ops.player(2).moveTo(BRIG));
        rolls(1);

        run(new PeacefulResistanceEvent(2));

        assertIdle();
        assertAt(BRIG, LOUANNE_KAT_KATRAINE);
        assertAt(BRIG, SAUL_TIGH);
    }

    @Test
    void theAdmiralOfPeacefulResistanceIsInTheBrig() {
        mutiny(1, MutinyCard.PEACEFUL_RESISTANCE);
        setUp(ops -> {
            for (int player = 1; player <= 4; player++) {
                ops.player(player).moveTo(BRIG);
            }
        });
        rolls(1);

        run(new PeacefulResistanceEvent(1));

        assertIdle();
        assertEquals(SAUL_TIGH, game().admiral());
        assertAt(BRIG, SAUL_TIGH);
    }

    // "Can Violent Protests be played while the President is in Sickbay or the Brig?" "Yes. If the President is in the "Brig,"
    // he does not move."
    @Test
    void violentProtestLeavesThePresidentInTheBrig() {
        for (val location : List.of(BRIG, SICKBAY)) {
            mutiny(1, MutinyCard.VIOLENT_PROTEST);
            setUp(ops -> ops.player(4).moveTo(location));
            stack(DeckId.POLITICS, card(1, CONSOLIDATE_POWER), card(1, CONSOLIDATE_POWER));
            val before = player(1).skillCards().size();

            run(new ViolentProtestEvent(1));

            assertIdle();
            assertAt(location, LAURA_ROSLIN);
            assertEquals(before + 2, player(1).skillCards().size());
        }
    }

    // "Can Kat use both her Hot shot ability and the bonus from "Send a Message"?" "No. The bonus on "Send a Message" only
    // applies if she makes a die roll."
    @Test
    void hotshotTakesNoBonusFromSendAMessage() {
        seat(1, LOUANNE_KAT_KATRAINE, RESEARCH_LAB);
        mutiny(1, MutinyCard.SEND_A_MESSAGE);
        hand(1, card(3, LAUNCH_SCOUT));
        stack(DeckId.GALACTICA_DAMAGE, GalacticaDamage.FOOD);
        setUp(ops -> ops.galactica().placeCenturion());
        val centurion = galactica().boardingPartyTrack().keySet().iterator().next();

        run(new SendAMessageEvent(1, centurion.id()));
        choose(1, new DamageGalacticaEvent());
        // its strength and 2 more, 5
        submit(1, new UseRollAbilityEvent(1, CharacterAbility.HOTSHOT, card(3, LAUNCH_SCOUT), null));

        assertIdle();
        assertEquals(1, galactica().boardingPartyTrack().size());
    }

    @Test
    void sendAMessageAddsTwoToARoll() {
        mutiny(2, MutinyCard.SEND_A_MESSAGE);
        stack(DeckId.GALACTICA_DAMAGE, GalacticaDamage.FOOD);
        setUp(ops -> ops.galactica().placeCenturion());
        val centurion = galactica().boardingPartyTrack().keySet().iterator().next();
        rolls(5);

        run(new SendAMessageEvent(2, centurion.id()));
        choose(1, new DamageGalacticaEvent());

        assertTrue(galactica().boardingPartyTrack().isEmpty());
    }

    // "Does the Mutineer draw a Mutiny card if the Engine Room is used?" "Yes."
    @Test
    void theMutineerDrawsForTheEngineRoomsIcon() {
        deal(1, LoyaltyCard.MUTINEER);
        seat(1, SAUL_TIGH, ENGINE_ROOM);
        hand(1, card(1, REPAIR), card(2, REPAIR));
        stack(CRISIS, CrisisCard.DETENTE);

        run(new EngineRoomEvent(1, card(1, REPAIR), card(2, REPAIR)));
        setUp(ops -> ops.playCrisisCard(CrisisCard.DETENTE));
        run(new PrepareForJumpStepEvent());

        assertEquals(1, player(1).mutinyCards().size());
        assertEquals(1, galactica().jumpPreparation().ordinal());
    }

    // "What happens if there are multiple crisis cards with a jump symbol on the Mutineer's turn?" "He draws one Mutiny Card."
    @Test
    void severalJumpIconsGiveTheMutineerOneCard() {
        deal(1, LoyaltyCard.MUTINEER);
        setUp(ops -> {
            ops.playCrisisCard(CrisisCard.ABANDON_GALACTICA);
            ops.playCrisisCard(CrisisCard.DANGEROUS_PLOTS);
        });

        run(new PrepareForJumpStepEvent());

        assertEquals(1, player(1).mutinyCards().size());
        assertEquals(2, galactica().jumpPreparation().ordinal());
    }

    // "What happens if a player targetted by the Airlock draws a Mutiny card and is sent to the Brig before the check
    // resolves?" "The difficulty is lowered."
    // 8 strength for a difficulty of 12, 4 less in the "Brig"
    @Test
    void theAirlockIsEasierOnceItsTargetIsInTheBrig() {
        for (val drawer : List.of(2, 3)) {
            newGame(4);
            seats();
            mutiny(2, MutinyCard.WEAPONS_ARMED);
            stack(DeckId.MUTINY, MutinyCard.ASSUME_COMMAND);
            hand(4, card(5, LAUNCH_SCOUT), card(5, CONSOLIDATE_POWER), card(0, EXPLOIT_A_WEAKNESS));

            check(SkillCheckType.AIRLOCK, 2);
            passUntil(PlayCardsIntoSkillCheckEvent.class);
            while (asksFor(PlayCardsIntoSkillCheckEvent.class)) {
                submit(asked(), new PlayCardsIntoSkillCheckEvent(asked(), asked() == 4
                        ? List.of(card(5, LAUNCH_SCOUT), card(5, CONSOLIDATE_POWER), card(0, EXPLOIT_A_WEAKNESS))
                        : List.of()));
            }
            submit(1, new ExploitAWeaknessEvent(1, drawer));
            if (drawer == 2) {
                submit(2, new Discard1MutinyCardEvent(2, MutinyCard.WEAPONS_ARMED));
            }
            passUntil(drawer == 2 ? SelectCharacterEvent.class : RunEvent.class);

            assertEquals(drawer == 2, player(2).character() == null);
        }
    }

    // "Who gets to pick the cards drawn when "Ruined Reputation" is played?" "The targeted player."
    @Test
    void theTargetOfRuinedReputationPicksHisCards() {
        mutiny(1, MutinyCard.RUINED_REPUTATION);

        run(new RuinedReputationEvent(1, 3));

        assertEquals(3, asked());
        assertAsksFor(DrawSkillCardsEvent.class);
    }

    // "What happens if there are too few cards left when activating the Captain's Cabin?" "Start with the player who activated
    // the location and proceed clockwise."
    @Test
    void theCaptainsCabinDealsFromThePlayerWhoActivatedIt() {
        earth();
        seat(3, KARL_HELO_AGATHON, CAPTAINS_CABIN);
        piles(DeckId.LEADERSHIP, List.of(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER)), List.of());
        val before = cards();

        run(new OpsEvent(ops -> ops.actingPlayer(3)), new CaptainsCabinEvent(3, SkillCardColor.LEADERSHIP));

        assertEquals(List.of(before.get(0), before.get(1), before.get(2) + 1, before.get(3) + 1), cards());
    }

    private List<Integer> cards() {
        return game().players().stream().map(player -> player.skillCards().size()).toList();
    }

    // "What happens to the "Activate Cylon Ships" step on turns when a Mission was attempted?" "The step still occurs, so Simon
    // can use his OPG. The same is true for a player's turn while he's in the Brig."
    @Test
    void simonModifiesAStepWithoutACrisisCard() {
        earth();
        seat(2, SIMON_ONEIL, RESEARCH_LAB);
        setUp(ops -> {
            ops.player(2).infiltrateGalactica(RESEARCH_LAB);
            ops.player(2).gainMiracleToken();
        });
        setUp(ops -> ops.player(1).moveTo(BRIG));
        cag(3);
        rolls(4);

        run(new ActivateCylonShipsStepEvent());

        assertEquals(2, asked());
        choose(2, new ModificationsEvent(2, CylonActivation.ACTIVATE_BASESTARS));
        assertAsksFor(PlaceCivilianShipEvent.class); // the Cylon Fleet board's pursuit
        assertEquals(0, player(2).miracleTokens());
    }

    // "Can Support the People or Character Abilities that don't affect the ability of a check be used on Missions?" "No
    // character abilities that interact with skill checks can be used while resolving the check on a Mission Card (except those
    // negative abilities that restrict the number of cards that may be played ...)."
    @Test
    void noCardOrAbilityInteractsWithAMission() {
        earth();
        seat(1, SAUL_TIGH, BRIDGE);
        seat(2, CALLANDRA_CALLY_TYROL, RESEARCH_LAB);
        seat(3, CHIEF_GALEN_TYROL, HANGAR_DECK);
        seat(4, SHARON_BOOMER_VALERII, ADMIRALS_QUARTERS);
        hand(1, card(2, SUPPORT_THE_PEOPLE), card(1, INVESTIGATIVE_COMMITTEE));
        hand(2, card(1, REPAIR), card(2, REPAIR));
        stack(MISSION, MissionCard.DIGGING_UP_THE_PAST);

        run(new BridgeEvent(1));

        assertAsksFor(PlayCardsIntoSkillCheckEvent.class);
        assertEquals(2, asked());
        assertRefused(2, new PlayCardsIntoSkillCheckEvent(2, List.of(card(1, REPAIR))));
        submit(2, new PlayCardsIntoSkillCheckEvent(2, List.of(card(1, REPAIR), card(2, REPAIR))));
        submit(3, new PlayCardsIntoSkillCheckEvent(3, List.of()));
        submit(4, new PlayCardsIntoSkillCheckEvent(4, List.of()));
        submit(1, new PlayCardsIntoSkillCheckEvent(1, List.of()));

        assertIdle();
        assertEquals(MissionOutcome.FAILED, game().missions().outcome());
    }

    // "When does the distance from a passed Mission take effect?" "Immediately ... and may trigger the sleeper agent phase."
    @Test
    void theDistanceOfAPassedMissionStartsTheSleeperAgentPhase() {
        earth();
        seat(1, SAUL_TIGH, BRIDGE);
        setUp(ops -> ops.sandbox().reachDestination(DestinationCard.CYLON_RAIDERS));
        assertEquals(3, game().distanceTraveled());
        val strong = IntStream.range(0, 5).mapToObj(i -> card(5, CONSOLIDATE_POWER)).toArray(SkillCard[]::new);
        hand(1, strong);
        stack(MISSION, MissionCard.DIGGING_UP_THE_PAST);
        stack(LOYALTY, LoyaltyCard.NOT_CYLON, LoyaltyCard.NOT_CYLON, LoyaltyCard.NOT_CYLON, LoyaltyCard.NOT_CYLON);
        assertEquals(0, player(2).loyaltyCards().size());

        run(new BridgeEvent(1));
        while (asksFor(PlayCardsIntoSkillCheckEvent.class)) {
            submit(asked(), new PlayCardsIntoSkillCheckEvent(asked(), asked() == 1 ? List.of(strong) : List.of()));
        }

        assertEquals(4, game().distanceTraveled());
        assertEquals(1, player(2).loyaltyCards().size());
    }

    private void earth() {
        newGame(4, ObjectiveCard.EARTH);
        seats();
    }
}
