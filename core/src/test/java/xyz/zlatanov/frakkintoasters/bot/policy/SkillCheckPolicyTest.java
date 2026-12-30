package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.PlayerPile;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.bot.Bot;
import xyz.zlatanov.frakkintoasters.bot.BotMove;
import xyz.zlatanov.frakkintoasters.bot.BotTuning;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.CheckOdds;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.TiebreakCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.state.skill.PlayedCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

class SkillCheckPolicyTest extends PolicyHarness {

    private static final List<SkillCardColor> WATER_SABOTAGED_COLORS = SkillCheckType.WATER_SABOTAGED.skillCheckColors();

    private final SkillCheckPolicy policy = new SkillCheckPolicy();

    // "Water Sabotaged" (13: Politics, Leadership, Tactics) fails for 2 food. The seat is the current player, who
    // plays last: the others' cards and the Destiny cards are in.
    private void waterSabotaged(int food, int cardsIn) {
        food(food);
        val check = game.startSkillCheck(SkillCheckType.WATER_SABOTAGED);
        for (int i = 0; i < cardsIn; i++) {
            check.cards().addOnTop(new SkillCard(3, CONSOLIDATE_POWER));
        }
    }

    private Event answer(Situation situation) {
        val proposal = policy.propose(situation).getFirst();
        assertTrue(Bot.listed(situation, proposal.move()), proposal.toString());
        return ((BotMove.Submit) proposal.move()).event();
    }

    private List<SkillCard> cardsIn(Situation situation) {
        return ((PlayCardsIntoSkillCheckEvent) answer(situation)).skillCards();
    }

    // "Investigative Committee": the player's cards went into the check face up
    private void shownBy(int player, SkillCard... cards) {
        game.activeSkillCheck().cards().addOnTop(cards);
        game.activeSkillCheck().show(player, List.of(cards));
    }

    private static double committed(Situation situation) {
        return CheckOdds.of(situation.projection(), situation.memory(), situation.seat(), situation.tuning(),
                new Outcomes(situation)::cylon).orElseThrow().committed();
    }

    @Test
    void aHumanPutsHisMatchingCardsIntoACheckWhoseFailEmptiesAResource() {
        waterSabotaged(2, 6);
        hand(1, new SkillCard(5, CONSOLIDATE_POWER), new SkillCard(4, EXECUTIVE_ORDER), new SkillCard(5, LAUNCH_SCOUT),
                new SkillCard(5, REPAIR), new SkillCard(5, MAXIMUM_FIREPOWER));

        val cards = cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class));

        assertTrue(cards.size() >= 2, cards.toString());
        assertTrue(cards.stream().allMatch(card -> WATER_SABOTAGED_COLORS.contains(card.type().color())), cards.toString());
    }

    // What is in already reaches the difficulty, the Destiny cards counted: a human puts nothing more in, though a
    // fail would empty the food.
    @Test
    void aHumanStopsOnceTheCheckHoldsEnough() {
        waterSabotaged(1, 16);
        hand(1, new SkillCard(5, CONSOLIDATE_POWER), new SkillCard(5, EXECUTIVE_ORDER), new SkillCard(5, LAUNCH_SCOUT));
        val situation = decide(1, PlayCardsIntoSkillCheckEvent.class);
        assertTrue(committed(situation) >= SkillCheckType.WATER_SABOTAGED.difficulty(), "" + committed(situation));

        assertEquals(List.of(), cardsIn(situation));
    }

    @Test
    void aHiddenCylonStillSabotagesACheckThatHoldsEnough() {
        hiddenCylon(1);
        waterSabotaged(1, 16);
        hand(1, new SkillCard(5, REPAIR), new SkillCard(5, MAXIMUM_FIREPOWER));

        val cards = cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class));

        assertTrue(cards.stream().anyMatch(card -> !WATER_SABOTAGED_COLORS.contains(card.type().color())), cards.toString());
    }

    // Roslin's 9 went in face up: one 5 carries the check to 13, and a second would be more than it needs. Seen as the
    // check's whole strength, the 9 had kept his cards out.
    @Test
    void aHumanPutsInOnlyWhatTheCheckNeeds() {
        waterSabotaged(2, 2);
        game.activeSkillCheck().playedBefore(3, List.of(new SkillCard(1, INVESTIGATIVE_COMMITTEE))).revealPlayedBefore();
        shownBy(2, new SkillCard(5, CONSOLIDATE_POWER), new SkillCard(4, EXECUTIVE_ORDER));
        hand(1, new SkillCard(5, CONSOLIDATE_POWER), new SkillCard(5, EXECUTIVE_ORDER), new SkillCard(5, LAUNCH_SCOUT));

        assertEquals(1, cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class)).size());
    }

    // "A Second Chance": the 13 in passes, and he plays on to the 17 that gains him a miracle token, no further.
    @Test
    void aHumanPlaysOnForTheMiracleTokenOfASecondChance() {
        waterSabotaged(8, 2);
        game.activeSkillCheck().playedBefore(3, List.of(new SkillCard(1, INVESTIGATIVE_COMMITTEE))).revealPlayedBefore();
        shownBy(2, new SkillCard(5, CONSOLIDATE_POWER), new SkillCard(4, EXECUTIVE_ORDER),
                new SkillCard(4, LAUNCH_SCOUT));
        hand(1, new SkillCard(5, CONSOLIDATE_POWER), new SkillCard(5, EXECUTIVE_ORDER), new SkillCard(5, LAUNCH_SCOUT));
        assertEquals(List.of(), cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class)));

        game.activeSkillCheck().playedBefore(4, List.of(new SkillCard(1, A_SECOND_CHANCE)));
        assertEquals(1, cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class)).size());
    }

    @Test
    void aHumanKeepsHisCardsOutOfACheckHeCantPass() {
        waterSabotaged(8, 2);
        hand(1, new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(1, EXECUTIVE_ORDER), new SkillCard(5, REPAIR));

        assertEquals(List.of(), cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class)));
    }

    // Ten cards and a draw of five to come: the hand limit takes his weakest, not the 5 that can't carry the check.
    @Test
    void aFullHandKeepsItsStrongCardOutOfACheckItCantPass() {
        waterSabotaged(8, 2);
        hand(1, new SkillCard(5, CONSOLIDATE_POWER));
        for (int card = 0; card < 9; card++) {
            hand(1, new SkillCard(1, REPAIR));
        }

        assertEquals(List.of(), cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class)));
    }

    // Of ten cards the hand limit takes the five weakest after the next draw: those are free, and a 5 costs what it is
    // worth above the 1 he keeps in its place.
    @Test
    void aFullHandSpendsOnlyItsWeakestCardsForFree() {
        waterSabotaged(8, 2);
        val weak = new SkillCard(1, REPAIR);
        val strong = new SkillCard(5, CONSOLIDATE_POWER);
        for (int card = 0; card < 5; card++) {
            hand(1, weak, strong);
        }
        val full = new Outcomes(decide(1, PlayCardsIntoSkillCheckEvent.class));

        assertEquals(0, full.cost(List.of(weak, weak, weak, weak, weak)));
        val above = full.cost(List.of(strong));
        assertTrue(above > 0);
        assertEquals(2 * above, full.cost(List.of(weak, strong, strong)), 1e-9);
        // five free and one more
        assertTrue(full.cost(List.of(weak, weak, weak, weak, weak, strong)) > above);
    }

    // Food at 1, so a fail ends the game. What is in leaves the check a few short of 13, and his Engineering card
    // doesn't count: "Iron Will" keeps the fail effect off from 9.
    @Test
    void aHumanPutsIronWillIntoACheckLikelyToFallShort() {
        waterSabotaged(1, 5);
        hand(1, new SkillCard(0, IRON_WILL), new SkillCard(5, REPAIR));

        assertEquals(List.of(new SkillCard(0, IRON_WILL)), cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class)));
    }

    // What is in holds enough, so no more strength goes in, but "Install Upgrades" does: the current player draws 2
    // Engineering cards on a pass.
    @Test
    void aHumanPutsInstallUpgradesIntoACheckThatHoldsEnough() {
        waterSabotaged(8, 16);
        hand(1, new SkillCard(0, INSTALL_UPGRADES), new SkillCard(5, CONSOLIDATE_POWER));

        assertEquals(List.of(new SkillCard(0, INSTALL_UPGRADES)),
                cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class)));
    }

    // Only the Destiny cards are in and nobody is still to play: the check fails without him, so a hidden Cylon puts
    // nothing in, not even a card for cover.
    @Test
    void aHiddenCylonKeepsOutOfACheckThatFailsWithoutHim() {
        tuning = COVERING;
        hiddenCylon(1);
        waterSabotaged(8, 2);
        hand(1, new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(3, EXECUTIVE_ORDER), new SkillCard(5, REPAIR),
                new SkillCard(5, MAXIMUM_FIREPOWER));

        assertEquals(List.of(), cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class)));
    }

    @Test
    void aHiddenCylonPutsStrengthAgainstACheckWhoseFailEmptiesAResource() {
        hiddenCylon(1);
        waterSabotaged(2, 6);
        hand(1, new SkillCard(5, CONSOLIDATE_POWER), new SkillCard(5, REPAIR), new SkillCard(5, MAXIMUM_FIREPOWER));

        val cards = cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class));

        assertTrue(cards.stream().anyMatch(card -> !WATER_SABOTAGED_COLORS.contains(card.type().color())), cards.toString());
        assertTrue(cards.stream().noneMatch(card -> WATER_SABOTAGED_COLORS.contains(card.type().color())), cards.toString());
    }

    // "Investigative Committee": everyone sees the cards as they go in, so a card against the check gives him away.
    @Test
    void aHiddenCylonDoesntSabotageInSightOfEveryoneForLittle() {
        hiddenCylon(1);
        waterSabotaged(8, 6);
        game.activeSkillCheck().playedBefore(2, List.of(new SkillCard(1, INVESTIGATIVE_COMMITTEE))).revealPlayedBefore();
        hand(1, new SkillCard(5, REPAIR), new SkillCard(5, MAXIMUM_FIREPOWER));
        assertTrue(decide(1, PlayCardsIntoSkillCheckEvent.class).projection().skillCheck().investigated());

        assertEquals(List.of(), cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class)));
    }

    // Roslin plays after Gaeta, the current player: Gaeta saw her card, so she reveals at her Action step anyway.
    @Test
    void aHiddenCylonWhoRevealsNextTanksTheCheckWithTreachery() {
        hiddenCylon(2);
        looksAt(1, 2);
        waterSabotaged(4, 6);
        hand(2, new SkillCard(3, A_BETTER_MACHINE), new SkillCard(2, PERSONAL_VICES), new SkillCard(1, REPAIR));

        val cards = cardsIn(decide(2, PlayCardsIntoSkillCheckEvent.class));

        assertTrue(cards.stream().anyMatch(card -> card.type().color() == SkillCardColor.TREACHERY), cards.toString());
    }

    // "At Any Cost": the Treachery cards count for the check, and a human has no other use for them. The check passes
    // without them, and he puts every one in all the same.
    @Test
    void underAtAnyCostAHumanPutsInAllHisTreachery() {
        waterSabotaged(2, 6);
        game.activeSkillCheck().playedBefore(2, List.of(new SkillCard(1, AT_ANY_COST))).revealPlayedBefore();
        hand(1, new SkillCard(3, A_BETTER_MACHINE), new SkillCard(2, PERSONAL_VICES), new SkillCard(1, REPAIR));

        val cards = cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class));

        assertEquals(2, cards.stream().filter(card -> card.type().color() == SkillCardColor.TREACHERY).count(),
                cards.toString());
    }

    @Test
    void aHiddenCylonWhoPlaysLaterKeepsHisTreachery() {
        hiddenCylon(3);
        looksAt(1, 3);
        waterSabotaged(4, 6);
        hand(3, new SkillCard(3, A_BETTER_MACHINE), new SkillCard(2, PERSONAL_VICES), new SkillCard(1, REPAIR));

        val cards = cardsIn(decide(3, PlayCardsIntoSkillCheckEvent.class));

        assertTrue(cards.stream().noneMatch(card -> card.type().color() == SkillCardColor.TREACHERY), cards.toString());
    }

    // a stealth at which a hidden Cylon always covers
    private static final BotTuning COVERING = new BotTuning(0, 0.35, 1.0, 1.0, 1.0, 4.0, 0.6, 0.65);

    @Test
    void aHiddenCylonHelpsNoCheckThatDoesntPassYet() {
        tuning = COVERING;
        hiddenCylon(1);
        waterSabotaged(8, 6);
        hand(1, new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(3, EXECUTIVE_ORDER), new SkillCard(5, LAUNCH_SCOUT),
                new SkillCard(0, QUICK_THINKING));

        val cards = cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class));

        assertTrue(cards.stream().allMatch(card -> card.value() == 0), cards.toString());
    }

    @Test
    void aHiddenCylonPutsInTwoCardsAgainstACheckAtMostAndNoneForItBesides() {
        hiddenCylon(1);
        waterSabotaged(2, 8);
        hand(1, new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(1, REPAIR), new SkillCard(2, REPAIR),
                new SkillCard(1, MAXIMUM_FIREPOWER), new SkillCard(2, MAXIMUM_FIREPOWER));

        val cards = cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class));

        assertEquals(2, cards.size(), cards.toString());
        assertTrue(cards.stream().noneMatch(card -> WATER_SABOTAGED_COLORS.contains(card.type().color())), cards.toString());
    }

    // Face down, one card, his weakest: a stronger one would help the check more.
    @Test
    void aHiddenCylonHelpsACheckForCover() {
        tuning = COVERING;
        hiddenCylon(1);
        waterSabotaged(8, 16);
        hand(1, new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(3, EXECUTIVE_ORDER));

        val cards = cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class));

        assertEquals(List.of(new SkillCard(1, CONSOLIDATE_POWER)), cards);
    }

    // One card against a check of three colors may be a Destiny card, so he slips one in, and no second.
    @Test
    void aHiddenCylonHidesOneCardAmongTheDestinyCards() {
        tuning = COVERING;
        hiddenCylon(1);
        waterSabotaged(8, 6);
        hand(1, new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(5, REPAIR), new SkillCard(5, MAXIMUM_FIREPOWER));

        val cards = cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class));

        assertEquals(1, cards.stream().filter(card -> card.value() == 5).count(), cards.toString());
    }

    // 2 food of 12 cost the humans little.
    @Test
    void aHiddenCylonHelpsACheckThatCostsLittleWithAHumansShare() {
        tuning = COVERING;
        hiddenCylon(1);
        waterSabotaged(12, 16);
        hand(1, new SkillCard(1, CONSOLIDATE_POWER), new SkillCard(1, EXECUTIVE_ORDER), new SkillCard(1, LAUNCH_SCOUT),
                new SkillCard(5, REPAIR), new SkillCard(5, MAXIMUM_FIREPOWER));

        val cards = cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class));

        assertTrue(cards.size() >= 2, cards.toString());
        assertTrue(cards.stream().allMatch(card -> WATER_SABOTAGED_COLORS.contains(card.type().color())),
                cards.toString());
    }

    @Test
    void aHiddenCylonHelpsWithAHumansShareInSightOfEveryone() {
        tuning = COVERING;
        hiddenCylon(1);
        waterSabotaged(8, 2);
        game.activeSkillCheck().playedBefore(2, List.of(new SkillCard(1, INVESTIGATIVE_COMMITTEE)))
                .revealPlayedBefore();
        shownBy(2, new SkillCard(5, CONSOLIDATE_POWER), new SkillCard(5, EXECUTIVE_ORDER), new SkillCard(5, LAUNCH_SCOUT));
        hand(1, new SkillCard(2, CONSOLIDATE_POWER), new SkillCard(3, EXECUTIVE_ORDER), new SkillCard(1, LAUNCH_SCOUT),
                new SkillCard(5, REPAIR), new SkillCard(5, MAXIMUM_FIREPOWER));

        val cards = cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class));

        assertTrue(cards.size() >= 2, cards.toString());
        assertTrue(cards.stream().allMatch(card -> WATER_SABOTAGED_COLORS.contains(card.type().color())),
                cards.toString());
    }

    // "Jury Rigged" takes 4 off the difficulty, which carries a check close to passing; with the others' hands full,
    // "Support the People" would draw for the seat alone.
    @Test
    void aHumanPlaysJuryRiggedBeforeACheckItCarries() {
        waterSabotaged(2, 0);
        hand(1, new SkillCard(1, JURY_RIGGED), new SkillCard(1, SUPPORT_THE_PEOPLE));
        for (int player = 2; player <= 4; player++) {
            hand(player, new SkillCard(1, REPAIR), new SkillCard(1, REPAIR), new SkillCard(1, REPAIR),
                    new SkillCard(1, REPAIR), new SkillCard(1, REPAIR));
        }

        assertEquals(List.of(new SkillCard(1, JURY_RIGGED)), before(1));
    }

    // A player plays as many cards before a check as he likes, one Reckless card among them (rule 10.4.4).
    @Test
    void aHumanPlaysEveryCardThatHelpsBeforeACheck() {
        waterSabotaged(2, 0);
        hand(1, new SkillCard(1, INVESTIGATIVE_COMMITTEE), new SkillCard(1, JURY_RIGGED));
        for (int player = 2; player <= 4; player++) {
            hand(player, new SkillCard(1, REPAIR), new SkillCard(1, REPAIR), new SkillCard(1, REPAIR),
                    new SkillCard(1, REPAIR), new SkillCard(1, REPAIR));
        }

        assertEquals(List.of(new SkillCard(1, INVESTIGATIVE_COMMITTEE), new SkillCard(1, JURY_RIGGED)), before(1));
    }

    // Politics doesn't count for "Hangar Accident", so the card can't help the check itself; who puts in what tells the
    // sides apart, with nobody suspected too.
    @Test
    void aHumanShowsTheCardsOfACheckThatDoesntCountPolitics() {
        game.startSkillCheck(SkillCheckType.HANGAR_ACCIDENT);
        hand(1, new SkillCard(1, INVESTIGATIVE_COMMITTEE));

        assertEquals(List.of(new SkillCard(1, INVESTIGATIVE_COMMITTEE)), before(1));
    }

    // Each human with 4 cards or less draws 2.
    @Test
    void aHumanSupportsThePeopleWhenTheHumansHoldFewCards() {
        waterSabotaged(8, 0);
        hand(1, new SkillCard(1, SUPPORT_THE_PEOPLE));

        assertEquals(List.of(new SkillCard(1, SUPPORT_THE_PEOPLE)), before(1));
    }

    @Test
    void aHiddenCylonNeverHelpsBeforeACheck() {
        hiddenCylon(1);
        waterSabotaged(2, 0);
        hand(1, new SkillCard(1, JURY_RIGGED), new SkillCard(1, SUPPORT_THE_PEOPLE));

        assertEquals(List.of(), before(1));
    }

    // The "Admiral's Quarters" sends a human to the "Brig" when it passes: with the others' cards to come, "Jury
    // Rigged" helps it, and "Investigative Committee" would show his own cards.
    @Test
    void aHiddenCylonJuryRigsTheAdmiralsQuartersOnAHuman() {
        hiddenCylon(1);
        game.startSkillCheck(SkillCheckType.ADMIRALS_QUARTERS).targetPlayerNumber(2);
        hand(1, new SkillCard(1, INVESTIGATIVE_COMMITTEE), new SkillCard(1, JURY_RIGGED));
        for (int player = 2; player <= 4; player++) {
            hand(player, new SkillCard(1, REPAIR), new SkillCard(1, REPAIR), new SkillCard(1, REPAIR));
        }

        assertEquals(List.of(new SkillCard(1, JURY_RIGGED)), before(1));
    }

    // Two "Jury Rigged" conflict (rule 13.3): the current player keeps the one of the player he trusts.
    @Test
    void theTiebreakKeepsTheTrustedPlayersCard() {
        hiddenCylon(3);
        looksAt(1, 3);
        waterSabotaged(8, 0);
        game.activeSkillCheck().playedBefore(2, List.of(new SkillCard(1, JURY_RIGGED)))
                .playedBefore(3, List.of(new SkillCard(2, JURY_RIGGED))).revealPlayedBefore();

        val tiebreak = (TiebreakCardsBeforeSkillCheckEvent) answer(decide(1, TiebreakCardsBeforeSkillCheckEvent.class));

        assertEquals(List.of(new PlayedCard(2, new SkillCard(1, JURY_RIGGED))), tiebreak.keptCards());
    }

    private List<SkillCard> before(int seat) {
        val event = answer(decide(seat, PlayCardsBeforeSkillCheckEvent.class));
        return ((PlayCardsBeforeSkillCheckEvent) event).skillCards();
    }

    // the cards of strength 0 a seat would put into the active check for their abilities alone
    private boolean putsIn(int seat, SkillCardType type) {
        val situation = decide(seat, PlayCardsIntoSkillCheckEvent.class);
        return CheckAbilities.usable(situation, new Outcomes(situation), situation.projection().skillCheck(),
                new SkillCard(0, type));
    }

    // Raiders in front of Galactica hold the pursuit track back, but not with civilian ships there.
    @Test
    void aHumanPlaysDradisContactIntoClearSpace() {
        waterSabotaged(8, 0);
        assertTrue(putsIn(1, SkillCardType.DRADIS_CONTACT));

        civilianShipAt(Location.GALACTICA_SPACE_7_8);
        assertFalse(putsIn(1, SkillCardType.DRADIS_CONTACT));
    }

    // With both boards nearly empty the raiders it brings hold back a pursuit that isn't pressing.
    @Test
    void dradisContactIsWorthLessWithNoCylonShipsAnywhere() {
        waterSabotaged(8, 0);
        val quiet = worth(SkillCardType.DRADIS_CONTACT);
        basestarAt(Location.GALACTICA_SPACE_1);
        basestarAt(Location.GALACTICA_SPACE_2);

        assertEquals(2 * quiet, worth(SkillCardType.DRADIS_CONTACT), 1e-9);
    }

    // A Treachery card of strength 0 is worth its ability and no more: with no cards to spare, "Dradis Contact" brings
    // too little into a quiet game.
    @Test
    void dradisContactStaysInTheHandWhereItsRaidersBringLittle() {
        waterSabotaged(8, 0);
        hand(1, new SkillCard(0, SkillCardType.DRADIS_CONTACT));
        assertEquals(List.of(), cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class)));

        basestarAt(Location.GALACTICA_SPACE_1);
        basestarAt(Location.GALACTICA_SPACE_2);
        assertEquals(List.of(new SkillCard(0, SkillCardType.DRADIS_CONTACT)),
                cardsIn(decide(1, PlayCardsIntoSkillCheckEvent.class)));
    }

    private double worth(SkillCardType type) {
        val situation = decide(1, PlayCardsIntoSkillCheckEvent.class);
        return CheckAbilities.worth(situation, new Outcomes(situation), null, null, situation.projection().skillCheck(),
                List.of(new SkillCard(0, type)));
    }

    @Test
    void aCylonPlaysDradisContactOntoRaidersUntilTheFleetIsAboutToJump() {
        hiddenCylon(1);
        waterSabotaged(8, 0);
        assertFalse(putsIn(1, SkillCardType.DRADIS_CONTACT));

        raiderAt(Location.GALACTICA_SPACE_7_8);
        assertTrue(putsIn(1, SkillCardType.DRADIS_CONTACT));

        for (int space = 0; space < 4; space++) {
            galacticaBoard.advanceJumpPreparation();
        }
        assertFalse(putsIn(1, SkillCardType.DRADIS_CONTACT));
    }

    // A civilian ship behind Galactica draws the raiders off it, or into their reach.
    @Test
    void baitDrawsRaidersOffForAHumanAndIsLostToThemForACylon() {
        waterSabotaged(8, 0);
        for (int raider = 0; raider < 3; raider++) {
            raiderAt(Location.GALACTICA_SPACE_5_6);
        }
        assertTrue(putsIn(1, SkillCardType.BAIT));
        hiddenCylon(1);
        assertFalse(putsIn(1, SkillCardType.BAIT));

        raiderAt(Location.GALACTICA_SPACE_1);
        assertTrue(putsIn(1, SkillCardType.BAIT));
        assertFalse(putsIn(2, SkillCardType.BAIT));
    }

    // Gaeta, the current player, draws a Mutiny Card or lays a card: a human wants the first one, a Cylon the second.
    @Test
    void forceTheirHandIsForACurrentPlayerWithoutAMutinyCardOrACylonsForOneWithOne() {
        waterSabotaged(8, 0);
        hiddenCylon(3);
        assertTrue(putsIn(2, SkillCardType.FORCE_THEIR_HAND));
        assertFalse(putsIn(3, SkillCardType.FORCE_THEIR_HAND));

        player(1).<MutinyCard>pile(PlayerPile.MUTINY).addOnTop(MutinyCard.PANIC);
        assertFalse(putsIn(2, SkillCardType.FORCE_THEIR_HAND));
        assertTrue(putsIn(3, SkillCardType.FORCE_THEIR_HAND));
    }

    @Test
    void redTapeIsACylonsCard() {
        waterSabotaged(8, 0);
        assertFalse(putsIn(1, SkillCardType.RED_TAPE));
        hiddenCylon(1);
        assertTrue(putsIn(1, SkillCardType.RED_TAPE));
    }

    // It takes the 5s and 6s out, which are the check's own cards where it counts most colors.
    @Test
    void redTapeIsForChecksOfThreeColorsOrMore() {
        hiddenCylon(1);
        waterSabotaged(2, 6);
        assertTrue(sabotage(SkillCardType.RED_TAPE) > 0);

        game.endSkillCheck();
        val check = game.startSkillCheck(SkillCheckType.ADMIRALS_QUARTERS).targetPlayerNumber(2);
        for (int i = 0; i < 6; i++) {
            check.cards().addOnTop(new SkillCard(3, EXECUTIVE_ORDER));
        }
        assertEquals(0, sabotage(SkillCardType.RED_TAPE));
    }

    private double sabotage(SkillCardType type) {
        val situation = decide(1, PlayCardsIntoSkillCheckEvent.class);
        val outcomes = new Outcomes(situation);
        val odds = CheckOdds.of(situation.projection(), situation.memory(), 1, situation.tuning(), outcomes::cylon)
                .orElseThrow();
        return CheckAbilities.sabotage(situation, outcomes, odds, situation.projection().skillCheck(),
                List.of(new SkillCard(0, type)));
    }

    // "Water Sabotaged" counts three colors: Engineering added to them helps it less than the card is worth kept.
    @Test
    void scientificResearchIsKeptForAChecksOfTwoColors() {
        waterSabotaged(2, 0);
        hand(1, new SkillCard(1, SkillCardType.SCIENTIFIC_RESEARCH));
        for (int player = 1; player <= 4; player++) {
            hand(player, new SkillCard(4, REPAIR), new SkillCard(4, REPAIR), new SkillCard(4, REPAIR));
        }

        assertEquals(List.of(), before(1));
    }

    // Two colors, and everybody holds Engineering: the player who plays it needs some of his own to follow it.
    @Test
    void scientificResearchIsForThePlayerWithEngineeringToFollow() {
        val research = new SkillCard(1, SkillCardType.SCIENTIFIC_RESEARCH);
        game.startSkillCheck(SkillCheckType.CENTURION_ASSAULT);
        hand(1, research);
        for (int player = 2; player <= 4; player++) {
            hand(player, new SkillCard(3, REPAIR), new SkillCard(3, REPAIR));
        }
        assertEquals(List.of(), before(1));

        hand(1, new SkillCard(4, REPAIR), new SkillCard(4, REPAIR));
        assertEquals(List.of(research), before(1));
    }
}
