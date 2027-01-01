package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.bot.BotMemory.RollCard;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.GiveOrder;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.OrderRequest;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Promise;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Promise.Kind;
import xyz.zlatanov.frakkintoasters.bot.talk.Line.Refusal;
import xyz.zlatanov.frakkintoasters.bot.talk.LineText;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ExecutiveOrderEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.PresidentTitleActionEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.CommandEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.MainBatteriesEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.RevealCylonEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.HumanFighter;
import xyz.zlatanov.frakkintoasters.state.ship.Raptor;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

/**
 * Who asks for an "Executive Order" or for "Strategic Planning" on his roll, what he promises, and what the others do.
 */
class OrderTalkTest {

    private static final SkillCard ORDER = card(1, EXECUTIVE_ORDER);

    private static SkillCard card(int value, SkillCardType type) {
        return new SkillCard(value, type);
    }

    // Dualla's turn. Starbuck flies beside two civilian ships with three raiders on them, and Cally, who plays next, stands
    // in the "Engine Room" with one card of the two its action takes.
    private static TalkTable dualla() {
        return dualla(GALACTICA_SPACE_2);
    }

    private static TalkTable dualla(Location starbuck) {
        val table = new TalkTable(CALLANDRA_CALLY_TYROL, KARA_STARBUCK_THRACE, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA);
        table.setUp(ops -> {
            ops.discardNuke();
            ops.discardNuke();
        });
        return table.at(CALLANDRA_CALLY_TYROL, ENGINE_ROOM).at(LOUIS_HOSHI, ADMIRALS_QUARTERS).at(ANASTASIA_DEE_DUALLA, RESEARCH_LAB)
                .population(2).civilianShips(GALACTICA_SPACE_2, 2).raiders(GALACTICA_SPACE_2, 3)
                .flies(KARA_STARBUCK_THRACE, starbuck)
                .hand(CALLANDRA_CALLY_TYROL, card(1, REPAIR))
                .hand(ANASTASIA_DEE_DUALLA, ORDER);
    }

    // what an order for the player is worth to Dualla
    private static double order(TalkTable table, Character target) {
        val situation = table.situation(ANASTASIA_DEE_DUALLA);
        return new ActionValues(situation, new Outcomes(situation)).of(new ExecutiveOrderEvent(1, ORDER, table.seat(target)));
    }

    // how much more once he asked for it
    private static double asked(TalkTable table, Character asker, Promise promise) {
        val before = order(table, asker);
        table.says(asker, new OrderRequest(promise)).hear();
        return order(table, asker) - before;
    }

    @Test
    void whoHasTwoGoodActionsAsksForAnOrderAndDoesWhatHePromised() {
        val table = dualla().human(CALLANDRA_CALLY_TYROL, KARA_STARBUCK_THRACE, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA).action();

        assertEquals(List.of("Kara \"Starbuck\" Thrace: Give me an Executive Order: I'll escort the civilian ships"), table.chat);
        assertEquals(table.seat(KARA_STARBUCK_THRACE), table.order().target());
        assertTrue(table.order().kept());
    }

    // The civilian ships next to Starbuck are in more danger than the raider beside her is worth: she flies there with the
    // first action and escorts one with the second.
    @Test
    void whoFliesToTheCivilianShipsFirstPromisesToEscortThem() {
        val table = dualla(GALACTICA_SPACE_4).raiders(GALACTICA_SPACE_4, 1)
                .human(CALLANDRA_CALLY_TYROL, KARA_STARBUCK_THRACE, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA).action();

        assertEquals(List.of("Kara \"Starbuck\" Thrace: Give me an Executive Order: I'll escort the civilian ships"), table.chat);
        assertTrue(table.order().kept());
    }

    // The Admiral's second nuke would find nothing left where his first one went.
    @Test
    void aNukeCountsOnceForEachAreaWithCylonShips() {
        val last = admiral(1).raiders(GALACTICA_SPACE_5_6, 6);
        val nukes = admiral(2).raiders(GALACTICA_SPACE_5_6, 6);

        assertEquals(new Promise(Kind.ATTACK), use(last).promise());
        assertEquals(use(last).worth(), use(nukes).worth(), 1e-9);
        assertTrue(use(admiral(2).raiders(GALACTICA_SPACE_5_6, 6).raiders(GALACTICA_SPACE_7_8, 6)).worth()
                > use(admiral(1).raiders(GALACTICA_SPACE_5_6, 6).raiders(GALACTICA_SPACE_7_8, 6)).worth());
    }

    // Rule 14.4: the Cylon ships in space are out of reach meanwhile.
    @Test
    void theAdmiralPromisesNoNukeWhileGalacticaIsAwayFromNewCaprica() {
        val table = admiral(ObjectiveCard.NEW_CAPRICA, 2).raiders(GALACTICA_SPACE_5_6, 6);
        table.setUp(ops -> ops.newCaprica().start());
        table.at(ANASTASIA_DEE_DUALLA, RESISTANCE_HQ);

        val situation = table.situation(ANASTASIA_DEE_DUALLA);
        val outcomes = new Outcomes(situation);
        assertTrue(OrderUse.of(situation, outcomes).filter(use -> new Promise(Kind.ATTACK).equals(use.promise())).isEmpty());
        assertFalse(OrderUse.possible(new Promise(Kind.ATTACK), situation.me(), situation, new ActionValues(situation, outcomes)));
    }

    // Dualla, the Admiral, where she has no action
    private static TalkTable admiral(int nukes) {
        return admiral(ObjectiveCard.KOBOL, nukes);
    }

    private static TalkTable admiral(ObjectiveCard objective, int nukes) {
        val table = new TalkTable(objective, LOUIS_HOSHI, KARA_STARBUCK_THRACE, SAUL_TIGH, ANASTASIA_DEE_DUALLA)
                .human(LOUIS_HOSHI, KARA_STARBUCK_THRACE, SAUL_TIGH, ANASTASIA_DEE_DUALLA)
                .at(ANASTASIA_DEE_DUALLA, ADMIRALS_QUARTERS);
        table.setUp(ops -> IntStream.range(nukes, 2).forEach(gone -> ops.discardNuke()));
        return table;
    }

    private static OrderUse use(TalkTable table) {
        return use(table, ANASTASIA_DEE_DUALLA);
    }

    private static OrderUse use(TalkTable table, Character player) {
        return uses(table, player).orElseThrow();
    }

    @Test
    void anInjuredPlayerPromisesToLeaveThePlaceHeIsIn() {
        assertEquals(new Promise(Kind.LEAVE_SICKBAY), use(admiral(0).at(ANASTASIA_DEE_DUALLA, SICKBAY)).promise());

        val table = admiral(ObjectiveCard.NEW_CAPRICA, 0);
        table.setUp(ops -> ops.newCaprica().start());
        table.at(ANASTASIA_DEE_DUALLA, MEDICAL_CENTER);
        assertEquals(new Promise(Kind.LEAVE_MEDICAL_CENTER), use(table).promise());
        assertEquals("Give me an Executive Order: I'll leave the Medical Center",
                LineText.write(new OrderRequest(use(table).promise())));
    }

    @Test
    void whoCanScoutForFuelPromisesToPlayTheCard() {
        assertEquals(new Promise(Kind.PLAY_CARD),
                use(admiral(0).fuel(2).hand(ANASTASIA_DEE_DUALLA, card(6, SCOUTING_FOR_FUEL))).promise());
    }

    // Rule 13.5: a scout risks a raptor of the "Reserves". Cottle's "Specialized" forbids an Engineering Card's "Action:".
    @Test
    void whoMayNotPlayHisCardPromisesNothing() {
        val scout = admiral(0).fuel(2).hand(ANASTASIA_DEE_DUALLA, card(6, SCOUTING_FOR_FUEL));
        lose(scout, Raptor.class::isInstance);
        assertEquals(Optional.empty(), uses(scout, ANASTASIA_DEE_DUALLA));

        assertEquals(new Promise(Kind.PLAY_CARD), use(builds(SAUL_TIGH), SAUL_TIGH).promise());
        assertEquals(Optional.empty(), uses(builds(SHERMAN_DOC_COTTLE), SHERMAN_DOC_COTTLE));
    }

    private static TalkTable builds(Character builder) {
        val table = new TalkTable(LOUIS_HOSHI, builder, ANASTASIA_DEE_DUALLA)
                .human(LOUIS_HOSHI, builder, ANASTASIA_DEE_DUALLA)
                .at(builder, ADMIRALS_QUARTERS).hand(builder, card(6, BUILD_NUKE));
        table.setUp(ops -> {
            ops.discardNuke();
            ops.discardNuke();
        });
        return table;
    }

    @Test
    void aPilotPromisesTheHangarDeckOnlyWithAFighterLeftToLaunch() {
        val table = new TalkTable(KARA_STARBUCK_THRACE, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA)
                .human(KARA_STARBUCK_THRACE, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA)
                .at(KARA_STARBUCK_THRACE, HANGAR_DECK).civilianShips(GALACTICA_SPACE_4, 2).raiders(GALACTICA_SPACE_4, 3);
        assertEquals(new Promise(Kind.USE_LOCATION, HANGAR_DECK), use(table, KARA_STARBUCK_THRACE).promise());

        lose(table, HumanFighter.class::isInstance);

        assertEquals(Optional.empty(), uses(table, KARA_STARBUCK_THRACE));
    }

    // takes them out of the "Reserves" and out of space for good
    private static void lose(TalkTable table, Predicate<Ship> ships) {
        val galactica = table.engine.view().boards().galactica();
        table.setUp(ops -> Stream.concat(galactica.reserves().stream(), galactica.shipsInSpace(Ship.class).stream())
                .filter(ships).map(Ship::id).toList().forEach(ship -> ops.ship(ship).destroy()));
    }

    private static Optional<OrderUse> uses(TalkTable table, Character player) {
        val situation = table.situation(player);
        return OrderUse.of(situation, new Outcomes(situation));
    }

    // "Command" activates unmanned vipers: Starbuck's fighter beside the civilian ships isn't one, and one that has yet to
    // fly there may be left behind for a launch.
    @Test
    void fromCommandHePromisesAnEscortOnlyWithAnUnmannedViperBesideACivilianShip() {
        val table = new TalkTable(KARA_STARBUCK_THRACE, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA)
                .human(KARA_STARBUCK_THRACE, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA)
                .at(LOUIS_HOSHI, COMMAND).civilianShips(GALACTICA_SPACE_2, 2).raiders(GALACTICA_SPACE_1, 3);
        table.setUp(ops -> table.engine.view().boards().galactica().shipsInSpace(HumanFighter.class).stream()
                .map(Ship::id).toList().forEach(viper -> ops.ship(viper).returnToReserves()));
        table.flies(KARA_STARBUCK_THRACE, GALACTICA_SPACE_2);
        table.setUp(ops -> ops.galactica().launchHumanFighter(ShipType.VIPER, GALACTICA_SPACE_4, null));
        assertEquals(new Promise(Kind.USE_LOCATION, COMMAND), use(table, LOUIS_HOSHI).promise());
        assertFalse(keeps(table, LOUIS_HOSHI, Kind.ESCORT, new CommandEvent(table.seat(LOUIS_HOSHI), false)));

        table.setUp(ops -> ops.galactica().launchHumanFighter(ShipType.VIPER, GALACTICA_SPACE_2, null));

        assertEquals(new Promise(Kind.ESCORT), use(table, LOUIS_HOSHI).promise());
        assertTrue(keeps(table, LOUIS_HOSHI, Kind.ESCORT, new CommandEvent(table.seat(LOUIS_HOSHI), false)));
        assertFalse(keeps(table, LOUIS_HOSHI, Kind.ATTACK, new CommandEvent(table.seat(LOUIS_HOSHI), false)));
    }

    private static boolean keeps(TalkTable table, Character player, Kind promise, Event event) {
        val situation = table.situation(player);
        return OrderUse.keeps(new Promise(promise), event, situation, new ActionValues(situation, new Outcomes(situation)));
    }

    // "Convicted Criminal": Zarek may not activate a location another character is in, whoever went there last.
    @Test
    void aLocationHisSheetKeepsHimFromIsAPromiseHeCannotKeep() {
        val promise = new Promise(Kind.USE_LOCATION, RESEARCH_LAB);
        val table = new TalkTable(LOUIS_HOSHI, TOM_ZAREK, KARA_STARBUCK_THRACE, ANASTASIA_DEE_DUALLA)
                .human(LOUIS_HOSHI, TOM_ZAREK, KARA_STARBUCK_THRACE, ANASTASIA_DEE_DUALLA)
                .at(TOM_ZAREK, RESEARCH_LAB).hand(ANASTASIA_DEE_DUALLA, ORDER);
        assertTrue(asked(table, TOM_ZAREK, promise) > 0);

        table.at(ANASTASIA_DEE_DUALLA, RESEARCH_LAB);

        val situation = table.situation(ANASTASIA_DEE_DUALLA);
        assertFalse(OrderUse.possible(promise, situation.player(table.seat(TOM_ZAREK)), situation,
                new ActionValues(situation, new Outcomes(situation))));
    }

    // On another's order what guards the civilian ships counts more to him than its worth, and more than the nuke.
    @Test
    void hePromisesWhatHeWillChooseToDo() {
        val table = new TalkTable(LOUIS_HOSHI, SAUL_TIGH, KARA_STARBUCK_THRACE, ANASTASIA_DEE_DUALLA)
                .human(LOUIS_HOSHI, SAUL_TIGH, KARA_STARBUCK_THRACE, ANASTASIA_DEE_DUALLA)
                .at(SAUL_TIGH, COMMAND).civilianShips(GALACTICA_SPACE_1, 1).raiders(GALACTICA_SPACE_7_8, 6)
                .hand(ANASTASIA_DEE_DUALLA, ORDER);
        table.setUp(ops -> ops.titles().assignAdmiral(SAUL_TIGH));
        val situation = table.situation(SAUL_TIGH);
        val values = new ActionValues(situation, new Outcomes(situation));
        assertTrue(values.nuke(GALACTICA_SPACE_7_8) > values.location(COMMAND, situation.me()));
        assertEquals(new Promise(Kind.USE_LOCATION, COMMAND), use(table, SAUL_TIGH).promise());

        table.plays(ANASTASIA_DEE_DUALLA, new ExecutiveOrderEvent(table.seat(ANASTASIA_DEE_DUALLA), ORDER, table.seat(SAUL_TIGH)))
                .action();

        assertEquals(CommandEvent.class, table.actions(SAUL_TIGH).getFirst());
    }

    // Dualla answers as she takes her action: only then she has decided.
    @Test
    void aPersonWhoAsksForAnOrderHearsWhetherHeGetsIt() {
        val given = fuel().at(KARA_STARBUCK_THRACE, RESEARCH_LAB)
                .says(SAUL_TIGH, new OrderRequest(new Promise(Kind.PLAY_CARD))).action();
        assertEquals(List.of("Saul Tigh: Give me an Executive Order: I'll play a card",
                "Anastasia \"Dee\" Dualla: I'll give Saul Tigh an Executive Order"), given.chat);
        assertEquals(given.seat(SAUL_TIGH), given.order().target());

        val another = dualla().human(CALLANDRA_CALLY_TYROL, KARA_STARBUCK_THRACE, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA)
                .says(LOUIS_HOSHI, new OrderRequest(null)).action();
        assertEquals("Anastasia \"Dee\" Dualla: I'll give Kara \"Starbuck\" Thrace an Executive Order", another.chat.getLast());
    }

    // Tyrol has had his action when Tigh asks.
    @Test
    void theNextPlayerGivesTheOrderAPersonAskedForTooLate() {
        val table = fuel().at(KARA_STARBUCK_THRACE, RESEARCH_LAB);
        table.setUp(ops -> {
            ops.changeCurrentPlayer(table.seat(CALLANDRA_CALLY_TYROL));
            ops.startTurn();
        });
        table.says(SAUL_TIGH, new OrderRequest(new Promise(Kind.PLAY_CARD))).hear();
        table.setUp(ops -> {
            ops.changeCurrentPlayer(table.seat(ANASTASIA_DEE_DUALLA));
            ops.startTurn();
        });
        table.action();

        assertEquals(List.of("Saul Tigh: Give me an Executive Order: I'll play a card",
                "Anastasia \"Dee\" Dualla: I'll give Saul Tigh an Executive Order"), table.chat);
        assertEquals(table.seat(SAUL_TIGH), table.order().target());
    }

    @Test
    void whoGivesNoOrderRefusesIt() {
        val table = new TalkTable(LOUIS_HOSHI, KARA_STARBUCK_THRACE, ANASTASIA_DEE_DUALLA)
                .human(LOUIS_HOSHI, KARA_STARBUCK_THRACE, ANASTASIA_DEE_DUALLA)
                .at(ANASTASIA_DEE_DUALLA, RESEARCH_LAB).hand(ANASTASIA_DEE_DUALLA, card(1, REPAIR))
                .says(LOUIS_HOSHI, new OrderRequest(null)).action();

        assertEquals(List.of("Louis Hoshi: Give me an Executive Order",
                "Anastasia \"Dee\" Dualla: I won't give an Executive Order"), table.chat);
    }

    @Test
    void onceTheOrderIsSpokenForNobodyElseAsksForIt() {
        for (val said : List.of(new Refusal(Refusal.Asked.ORDER), new GiveOrder(LOUIS_HOSHI))) {
            val table = dualla().human(CALLANDRA_CALLY_TYROL, KARA_STARBUCK_THRACE, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA)
                    .says(ANASTASIA_DEE_DUALLA, said).action();

            assertEquals(List.of("Anastasia \"Dee\" Dualla: " + LineText.write(said)), table.chat);
        }
    }

    // The giver may have escorted the last one himself before he gives the order.
    @Test
    void communicationsWithoutACivilianShipIsAPromiseNobodyCanKeep() {
        val promise = new Promise(Kind.USE_LOCATION, COMMUNICATIONS);
        val table = dualla().human(CALLANDRA_CALLY_TYROL, KARA_STARBUCK_THRACE, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA)
                .at(LOUIS_HOSHI, COMMUNICATIONS);
        assertTrue(asked(table, LOUIS_HOSHI, promise) > 0);
        table.setUp(ops -> table.engine.view().boards().galactica().shipsInSpace(CivilianShip.class).stream()
                .map(Ship::id).toList().forEach(ship -> ops.ship(ship).escort()));

        assertFalse(OrderUse.possible(promise, table.situation(LOUIS_HOSHI).me(), table.situation(LOUIS_HOSHI),
                new ActionValues(table.situation(LOUIS_HOSHI), new Outcomes(table.situation(LOUIS_HOSHI)))));
        table.plays(ANASTASIA_DEE_DUALLA, new ExecutiveOrderEvent(table.seat(ANASTASIA_DEE_DUALLA), ORDER, table.seat(LOUIS_HOSHI)))
                .action();
        assertFalse(table.order().possible());
    }

    // Tigh stands where nobody has an action. Only he knows that he can scout for fuel with a card.
    private static TalkTable fuel() {
        val table = new TalkTable(CALLANDRA_CALLY_TYROL, KARA_STARBUCK_THRACE, SAUL_TIGH, ANASTASIA_DEE_DUALLA)
                .human(CALLANDRA_CALLY_TYROL, KARA_STARBUCK_THRACE, SAUL_TIGH, ANASTASIA_DEE_DUALLA);
        table.setUp(ops -> {
            ops.discardNuke();
            ops.discardNuke();
        });
        return table.at(CALLANDRA_CALLY_TYROL, RESEARCH_LAB).at(SAUL_TIGH, ADMIRALS_QUARTERS)
                .at(ANASTASIA_DEE_DUALLA, RESEARCH_LAB)
                .fuel(4).hand(SAUL_TIGH, card(6, SCOUTING_FOR_FUEL)).hand(ANASTASIA_DEE_DUALLA, ORDER);
    }

    @Test
    void whoHasAGoodActionNobodySeesAsksForAnOrderAndGetsIt() {
        val table = fuel().at(KARA_STARBUCK_THRACE, RESEARCH_LAB);
        table.action();

        assertEquals(List.of("Saul Tigh: Give me an Executive Order: I'll play a card"), table.chat);
        assertEquals(table.seat(SAUL_TIGH), table.order().target());
        assertTrue(table.order().kept());
    }

    // Everyone sees the raider beside Starbuck, and nobody what Tigh could do.
    @Test
    void theWordOfATrustedAskerCountsMoreThanTheLittleTheTableSeesOfHim() {
        val table = fuel().raiders(GALACTICA_SPACE_2, 1).flies(KARA_STARBUCK_THRACE, GALACTICA_SPACE_2);
        assertTrue(order(table, SAUL_TIGH) < order(table, KARA_STARBUCK_THRACE));

        table.says(SAUL_TIGH, new OrderRequest(new Promise(Kind.PLAY_CARD))).hear();

        assertTrue(order(table, SAUL_TIGH) > order(table, KARA_STARBUCK_THRACE));
    }

    @Test
    void whoSeesThatAnotherIsTheBetterChoiceAnywayKeepsQuiet() {
        val table = fuel().civilianShips(GALACTICA_SPACE_2, 2).raiders(GALACTICA_SPACE_2, 6)
                .flies(KARA_STARBUCK_THRACE, GALACTICA_SPACE_2).action();

        assertTrue(table.chat.stream().noneMatch(line -> line.startsWith("Saul Tigh")));
        assertEquals(table.seat(KARA_STARBUCK_THRACE), table.order().target());
    }

    @Test
    void aRequestCountsByHowFarTheAskerIsTrusted() {
        val table = dualla().cylon(KARA_STARBUCK_THRACE).human(CALLANDRA_CALLY_TYROL, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA);
        assertTrue(asked(table, KARA_STARBUCK_THRACE, new Promise(Kind.ESCORT)) > 0.3);

        val suspected = dualla().cylon(KARA_STARBUCK_THRACE).human(CALLANDRA_CALLY_TYROL, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA);
        suspected.setUp(ops -> ops.player(suspected.seat(ANASTASIA_DEE_DUALLA))
                .lookAtAllLoyaltyCards(suspected.seat(KARA_STARBUCK_THRACE)));
        assertEquals(0, asked(suspected, KARA_STARBUCK_THRACE, new Promise(Kind.ESCORT)), 1e-9);
    }

    // Whoever plays next may turn the order against the humans and reveal before anyone answers it.
    @Test
    void theRequestOfWhoPlaysNextTakesMoreTrust() {
        val table = dualla().human(CALLANDRA_CALLY_TYROL, KARA_STARBUCK_THRACE, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA);

        assertTrue(asked(table, CALLANDRA_CALLY_TYROL, null) < asked(table, LOUIS_HOSHI, null));
    }

    // No Cylon ship is in reach of Hoshi in the "Admiral's Quarters".
    @Test
    void aPromiseThatCannotBeKeptAddsNothing() {
        val table = dualla().human(CALLANDRA_CALLY_TYROL, KARA_STARBUCK_THRACE, LOUIS_HOSHI, ANASTASIA_DEE_DUALLA);

        assertEquals(0, asked(table, LOUIS_HOSHI, new Promise(Kind.ATTACK)), 1e-9);
    }

    // Laura Roslin's turn, with civilian ships in space and the Cylon ships far from them. Louis Hoshi, secretly a Cylon,
    // plays next.
    private static TalkTable roslin(int morale) {
        val table = new TalkTable(LOUIS_HOSHI, KARA_STARBUCK_THRACE, SAUL_TIGH, LAURA_ROSLIN)
                .cylon(LOUIS_HOSHI).human(KARA_STARBUCK_THRACE, SAUL_TIGH, LAURA_ROSLIN)
                .at(LOUIS_HOSHI, MAIN_BATTERIES).at(KARA_STARBUCK_THRACE, RESEARCH_LAB).at(SAUL_TIGH, RESEARCH_LAB)
                .at(LAURA_ROSLIN, PRESIDENTS_OFFICE)
                .civilianShips(GALACTICA_SPACE_2, 2).civilianShips(GALACTICA_SPACE_1, 2)
                .morale(morale).hand(LAURA_ROSLIN, ORDER);
        return table.plays(LAURA_ROSLIN, new ExecutiveOrderEvent(table.seat(LAURA_ROSLIN), ORDER, table.seat(LOUIS_HOSHI)));
    }

    // With morale nearly gone Hoshi means to reveal in his turn. "Main Batteries" fire on the civilian ships first, and the
    // order's last action does less than the turn he then has as a revealed Cylon.
    @Test
    void aHiddenCylonAsksForTheOrderBeforeTheTurnHeRevealsInAndTurnsItAgainstTheHumans() {
        val table = roslin(2).action();

        assertEquals(List.of("Louis Hoshi: Give me an Executive Order: I'll use Main Batteries"), table.chat);
        assertEquals(List.of(MainBatteriesEvent.class, RevealCylonEvent.class), table.actions(LOUIS_HOSHI));
    }

    @Test
    void aHiddenCylonWhoStaysHiddenAsksForNothingAndUsesTheOrderWithoutHarm() {
        val table = roslin(10).action();

        assertEquals(List.of(), table.chat);
        assertEquals(List.of(PresidentTitleActionEvent.class, PresidentTitleActionEvent.class), table.actions(LOUIS_HOSHI));
    }

    // Louis Hoshi, the Admiral, has a nuke for the basestar and the raiders beside it. Romo Lampkin and Felix Gaeta hold a
    // "Strategic Planning" each.
    private static TalkTable hoshi() {
        return new TalkTable(ROMO_LAMPKIN, FELIX_GAETA, KARA_STARBUCK_THRACE, LOUIS_HOSHI)
                .raiders(GALACTICA_SPACE_7_8, 6)
                .draws(ROMO_LAMPKIN, card(3, STRATEGIC_PLANNING), card(1, LAUNCH_SCOUT))
                .draws(FELIX_GAETA, card(4, STRATEGIC_PLANNING), card(1, LAUNCH_SCOUT));
    }

    @Test
    void whoRollsForALotAsksForStrategicPlanningAndGetsOne() {
        val table = hoshi().human(ROMO_LAMPKIN, FELIX_GAETA, KARA_STARBUCK_THRACE, LOUIS_HOSHI).action();

        assertEquals(List.of("Louis Hoshi: Can somebody play Strategic Planning on my roll?",
                "Felix Gaeta: I'll play Strategic Planning"), table.chat);
        assertEquals(List.of(table.seat(FELIX_GAETA)),
                table.situation(LOUIS_HOSHI).memory().rollCards().stream().map(RollCard::player).toList());
    }

    // Felix Gaeta, a hidden Cylon, holds his back in silence.
    @Test
    void theNextWhoHoldsStrategicPlanningAnswersForAHiddenCylon() {
        val table = hoshi().cylon(FELIX_GAETA).human(ROMO_LAMPKIN, KARA_STARBUCK_THRACE, LOUIS_HOSHI).action();

        assertEquals("Romo Lampkin: I'll play Strategic Planning", table.chat.getLast());
        assertEquals(2, table.chat.size());
    }
}
