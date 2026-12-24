package xyz.zlatanov.frakkintoasters.faq;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.Fact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.PlayerFact;
import xyz.zlatanov.frakkintoasters.engine.journal.fact.SkillCheckFact;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.character.BlindDevotionEvent;
import xyz.zlatanov.frakkintoasters.event.character.ChooseADifferentPathEvent;
import xyz.zlatanov.frakkintoasters.event.character.CommandAuthorityEvent;
import xyz.zlatanov.frakkintoasters.event.character.CylonHatredEvent;
import xyz.zlatanov.frakkintoasters.event.character.FastLearnerEvent;
import xyz.zlatanov.frakkintoasters.event.character.FastLearnerIntoCheckEvent;
import xyz.zlatanov.frakkintoasters.event.character.FriendsInLowPlacesEvent;
import xyz.zlatanov.frakkintoasters.event.character.HumanDelusionEvent;
import xyz.zlatanov.frakkintoasters.event.character.LogicBoundEvent;
import xyz.zlatanov.frakkintoasters.event.character.MoralCompassEvent;
import xyz.zlatanov.frakkintoasters.event.character.MysteriousIntuitionEvent;
import xyz.zlatanov.frakkintoasters.event.character.QuickFixEvent;
import xyz.zlatanov.frakkintoasters.event.character.ReligiousVisionsEvent;
import xyz.zlatanov.frakkintoasters.event.character.SecretDestinyEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.AdmiralsQuartersEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.BrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickDrawEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsIntoSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PoliticalProwessEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ResolveSkillCheckAbilityEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.TiebreakCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.UseArbitratorEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.UseChiefOfStaffEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.UseProbationEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.QuickThinkingEvent;
import xyz.zlatanov.frakkintoasters.event.turn.CrisisStepEvent;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.*;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

/**
 * "How exactly is the timing of the interactions of character abilities, skill check abilities, and interrupts during the
 * handling of a crisis?" The FAQ answers with a sequence of 33 steps, collated from its other answers, and the numbers
 * here are its steps.
 */
class SkillCheckSequenceTest extends FaqHarness {

    @BeforeEach
    void setUpGame() {
        newGame(5);
        seat(1, SAUL_TIGH, ADMIRALS_QUARTERS);
        seat(2, LOUANNE_KAT_KATRAINE, RESEARCH_LAB);
        seat(3, HELENA_CAIN, HANGAR_DECK);
        seat(4, SAMUEL_T_ANDERS, ARMORY);
        seat(5, FELIX_GAETA, FTL_CONTROL);
        president(3);
        admiral(3);
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
    }

    // 1. "Religious Visions", 3. "Secret Destiny". "If Starbuck uses her "Secret Destiny" OPG on Roslin's turn, does Roslin
    // get two new crisis cards to choose from?" "No": "when Starbuck uses her OPG, SHE draws a new crisis card."
    @Test
    void secretDestinyFollowsReligiousVisionsAndDrawsOneCard() {
        gifted(1, LAURA_ROSLIN);
        gifted(2, KARA_STARBUCK_THRACE);
        stack(CRISIS, CrisisCard.THE_CIRCLE, CrisisCard.AMBUSHED_BY_THE_PRESS, CrisisCard.FOOD_SHORTAGE, CrisisCard.LABOR_DISPUTE);
        president(1);

        run(new CrisisStepEvent());
        choose(1, new ReligiousVisionsEvent(1, CrisisCard.THE_CIRCLE, CrisisCard.AMBUSHED_BY_THE_PRESS));
        choose(2, new SecretDestinyEvent(2, CrisisCard.THE_CIRCLE));

        assertAsksFor(ChooseCrisisSectionEvent.class);
        assertEquals(CrisisCard.FOOD_SHORTAGE, game().turn().crisisCards().getLast());
        assertEquals(1, used(CharacterAbility.RELIGIOUS_VISIONS));
    }

    // 3. "Secret Destiny", 4. "Delusional Intuition". "And what if she uses it on Baltar's turn: does he get an extra
    // Delusional Intuition draw?" "No"
    @Test
    void delusionalIntuitionFollowsSecretDestinyAndDrawsOnce() {
        baltarAndStarbuck();

        run(new CrisisStepEvent());
        choose(2, new SecretDestinyEvent(2, CrisisCard.AMBUSHED_BY_THE_PRESS));
        assertAsksFor(DrawSkillCardsEvent.class);
        submit(1, new DrawSkillCardsEvent(1, Map.of(SkillCardColor.PILOTING, 1)));

        assertAsksFor(ChooseCrisisSectionEvent.class);
        assertEquals(CrisisCard.FOOD_SHORTAGE, game().turn().crisisCards().getLast());
        assertEquals(1, used(CharacterAbility.DELUSIONAL_INTUITION));
    }

    @Test
    void delusionalIntuitionDrawsAfterStarbuckLetTheCardStand() {
        baltarAndStarbuck();

        run(new CrisisStepEvent());
        assertAsksFor(SecretDestinyEvent.class);
        choose(2, options().stream().filter(option -> !asksForSecretDestiny(option)).findFirst().orElseThrow());
        submit(1, new DrawSkillCardsEvent(1, Map.of(SkillCardColor.PILOTING, 1)));

        assertAsksFor(ChooseCrisisSectionEvent.class);
        assertEquals(CrisisCard.AMBUSHED_BY_THE_PRESS, game().turn().crisisCards().getLast());
    }

    private void baltarAndStarbuck() {
        gifted(1, GAIUS_BALTAR);
        gifted(2, KARA_STARBUCK_THRACE);
        stack(CRISIS, CrisisCard.AMBUSHED_BY_THE_PRESS, CrisisCard.FOOD_SHORTAGE);
        president(3);
    }

    private static boolean asksForSecretDestiny(Followup option) {
        return option instanceof Followup.Single(SecretDestinyEvent ignored);
    }

    // 5. the choice, "taking into account Tory's "Amoral""
    @Test
    void amoralLeavesToryOneChoice() {
        gifted(1, TORY_FOSTER);
        stack(CRISIS, CrisisCard.INFORMING_THE_PUBLIC);

        run(new CrisisStepEvent());

        assertAsksFor(PlayCardsBeforeSkillCheckEvent.class); // no choice to make: the skill check
        assertEquals(SkillCheckType.INFORMING_THE_PUBLIC, game().activeSkillCheck().type());
    }

    // 6. "Choose a Different Path", 7. "Moral Compass", 8. "Mysterious Intuition"
    @Test
    void moralCompassFollowsChooseADifferentPathAndComesBeforeMysteriousIntuition() {
        gifted(1, LEE_ADAMA);
        gifted(2, KARL_HELO_AGATHON);
        gifted(3, SHARON_BOOMER_VALERII);
        stack(CRISIS, CrisisCard.INFORMING_THE_PUBLIC);

        run(new CrisisStepEvent());
        assertAsksFor(ChooseADifferentPathEvent.class);
        choose(1, new ChooseCrisisSectionEvent(1, CrisisCard.INFORMING_THE_PUBLIC, BOTTOM));
        assertAsksFor(MoralCompassEvent.class);
        assertFalse(asksFor(ChooseADifferentPathEvent.class));
        choose(2, new MoralCompassEvent(2, CrisisCard.INFORMING_THE_PUBLIC, TOP));

        assertAsksFor(MysteriousIntuitionEvent.class);
    }

    // 8. "Mysterious Intuition", 10. the abilities and cards before the check, which it leaves nothing to do
    @Test
    void mysteriousIntuitionComesBeforeFastLearnerAndTheCardsPlayedBefore() {
        gifted(1, SHARON_BOOMER_VALERII);
        gifted(2, ANASTASIA_DEE_DUALLA);
        hand(3, card(3, GUTS_AND_INITIATIVE));
        stack(CRISIS, CrisisCard.CRASH_LANDING);

        run(new CrisisStepEvent());
        assertAsksFor(MysteriousIntuitionEvent.class);
        pass();
        assertAsksFor(FastLearnerEvent.class);
        pass();
        assertAsksFor(PlayCardsBeforeSkillCheckEvent.class);
    }

    // 9. "Political Prowess", 10. the Arbitrator and "Cylon Hatred"
    @Test
    void politicalProwessComesBeforeTheArbitratorAndCylonHatred() {
        setUp(ops -> ops.titles().putInPlay(QuorumCard.ASSIGN_ARBITRATOR, 3));
        hand(2, card(4, POLITICAL_PROWESS));

        run(new AdmiralsQuartersEvent(1, 4));
        assertFalse(asksFor(UseArbitratorEvent.class));
        assertAsksFor(PlayInterruptCardEvent.class);
        pass();
        assertAsksFor(UseArbitratorEvent.class);
        pass();
        assertAsksFor(CylonHatredEvent.class);
    }

    @Test
    void politicalProwessLeavesTheArbitratorHisCard() {
        setUp(ops -> ops.titles().putInPlay(QuorumCard.ASSIGN_ARBITRATOR, 3));
        hand(2, card(4, POLITICAL_PROWESS));

        run(new AdmiralsQuartersEvent(1, 4));
        submit(2, PlayInterruptCardEvent.play(2, card(4, POLITICAL_PROWESS)));
        choose(2, new PoliticalProwessEvent(2, true));
        passToTheEnd();

        assertAt(BRIG, SAMUEL_T_ANDERS);
        assertTrue(game().inPlay(QuorumCard.ASSIGN_ARBITRATOR));
    }

    // 9. "Political Prowess", 10. "Friends in Low Places"
    @Test
    void politicalProwessComesBeforeFriendsInLowPlaces() {
        seat(1, SAUL_TIGH, BRIG);
        gifted(3, TOM_ZAREK);
        hand(2, card(4, POLITICAL_PROWESS));

        run(new BrigEvent(1));
        assertAsksFor(PlayInterruptCardEvent.class);
        pass();
        assertAsksFor(FriendsInLowPlacesEvent.class);
    }

    // "Naturally, Step 9 (Political Prowess) is only used for location activations."
    @Test
    void politicalProwessIsNotAskedInACrisis() {
        hand(2, card(4, POLITICAL_PROWESS));
        stack(CRISIS, CrisisCard.CRASH_LANDING);

        run(new CrisisStepEvent());

        assertAsksFor(PlayCardsBeforeSkillCheckEvent.class);
    }

    // 10. "If Restore Order is played, none of the reckless interrupts can be played and vice versa. [...] If there is a
    // conflict (e.g., two players want to play a reckless interrupt, or two players want to play an Investigative
    // Committee), the current player decides which card gets played (the rejected card remains in its owner's hand)"
    @Test
    void theCurrentPlayerSettlesTheConflictsOfTheCardsPlayedBefore() {
        hand(2, card(3, GUTS_AND_INITIATIVE));
        hand(3, card(3, RESTORE_ORDER), card(3, INVESTIGATIVE_COMMITTEE));
        hand(4, card(4, INVESTIGATIVE_COMMITTEE));

        check(SkillCheckType.CRASH_LANDING);
        submit(2, new PlayCardsBeforeSkillCheckEvent(2, List.of(card(3, GUTS_AND_INITIATIVE))));
        submit(3, new PlayCardsBeforeSkillCheckEvent(3, List.of(card(3, RESTORE_ORDER), card(3, INVESTIGATIVE_COMMITTEE))));
        submit(4, new PlayCardsBeforeSkillCheckEvent(4, List.of(card(4, INVESTIGATIVE_COMMITTEE))));
        passUntil(TiebreakCardsBeforeSkillCheckEvent.class);
        val conflicts = game().activeSkillCheck().playedBeforeConflicts();
        submit(1, new TiebreakCardsBeforeSkillCheckEvent(conflicts.stream().map(List::getFirst).toList()));

        assertEquals(2, game().activeSkillCheck().playedBeforeSkillCheck().size());
        assertEquals(2, IntStream.of(2, 3, 4).map(player -> player(player).skillCards().size()).sum());
    }

    // The FAQ goes on: "If Support the People is played, eligible players receive two cards and then more interrupts can be
    // played". We ignore that: it asks everyone once more, and names no designer (choices.md).
    @Test
    void noMoreCardsArePlayedOnceSupportThePeopleDrew() {
        supportThePeople();

        assertAsksFor(PlayCardsIntoSkillCheckEvent.class);
        assertTrue(player(3).skillCards().cards().contains(card(3, INVESTIGATIVE_COMMITTEE)));
        assertFalse(game().activeSkillCheck().investigated());
    }

    // Everyone who may draw picks at once and in the open. Whoever has his cards may choose the ones to play ahead at
    // once, and nobody before that.
    @Test
    void supportThePeopleAsksEveryoneAtOnceAndThenForTheirCardsAhead() {
        hand(3, card(3, GUTS_AND_INITIATIVE));
        playSupportThePeople();

        val asked = assertInstanceOf(PendingInput.AwaitingDecisions.class, pending());
        assertFalse(asked.secret());
        assertTrue(asked.players().size() > 1);
        assertEquals(Optional.empty(), engine.cardsAhead(3));

        submit(3, new PickDrawEvent(3, Map.of(SkillCardColor.LEADERSHIP, 2), null));
        assertEquals(3, player(3).skillCards().size());
        assertAsksFor(PickDrawEvent.class);
        assertTrue(engine.cardsAhead(3).isPresent());
        asked.players().stream()
                .filter(player -> player != 3)
                .forEach(player -> assertEquals(Optional.empty(), engine.cardsAhead(player)));
        while (asksFor(PickDrawEvent.class)) {
            pass();
        }

        assertAsksFor(PlayCardsIntoSkillCheckEvent.class);
        assertTrue(engine.cardsAhead(3).isPresent());
    }

    // Two Leadership cards are left, which player 3 and 1 both want: the current player's turn comes first, and player 3,
    // who has no cards yet, can't choose any ahead.
    @Test
    void supportThePeopleHoldsTheCardsOfADeckThatMayRunOut() {
        hand(3, card(3, GUTS_AND_INITIATIVE));
        piles(LEADERSHIP, List.of(card(1, EXECUTIVE_ORDER)), List.of(card(2, EXECUTIVE_ORDER)));
        playSupportThePeople();

        submit(3, new PickDrawEvent(3, Map.of(SkillCardColor.LEADERSHIP, 2), null));
        assertEquals(1, player(3).skillCards().size());
        assertEquals(Optional.empty(), engine.cardsAhead(3));
        val current = game().turn().currentPlayerNumber();
        val held = player(current).skillCards().size();
        submit(current, new PickDrawEvent(current, Map.of(SkillCardColor.LEADERSHIP, 2), null));
        while (asksFor(PickDrawEvent.class)) {
            pass();
        }

        assertAsksFor(DrawSkillCardsEvent.class);
        assertEquals(3, asked());
        assertEquals(held + 2, player(current).skillCards().size());
        assertEquals(Optional.empty(), engine.cardsAhead(3));
        assertTrue(engine.cardsAhead(current).isPresent());
    }

    // Player 3 holds more than 4 cards, so the card gives him none: he chooses his cards ahead while the others still pick,
    // and they go in without asking him.
    @Test
    void supportThePeopleLetsWhoDrawsNoneChooseHisCardsAheadAtOnce() {
        hand(3, card(3, GUTS_AND_INITIATIVE), card(1, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT), card(1, REPAIR), card(2, REPAIR));
        playSupportThePeople();

        assertEquals(Optional.empty(), engine.pendingInput(3));
        assertTrue(engine.cardsAhead(3).isPresent());
        engine.chooseCardsAhead(3, List.of(card(1, REPAIR)));
        while (asksFor(PickDrawEvent.class)) {
            pass();
        }

        assertEquals(List.of(card(1, REPAIR)), engine.cardsAhead(3).orElseThrow().cards());
        assertEquals(5, player(3).skillCards().size());
        assertAsksFor(PlayCardsIntoSkillCheckEvent.class);
        assertEquals(2, asked());
        pass();
        assertEquals(4, player(3).skillCards().size());
    }

    private void playSupportThePeople() {
        hand(2, card(1, SUPPORT_THE_PEOPLE), card(1, LAUNCH_SCOUT));
        check(SkillCheckType.CRASH_LANDING);
        submit(2, new PlayCardsBeforeSkillCheckEvent(2, List.of(card(1, SUPPORT_THE_PEOPLE))));
        passUntil(PickDrawEvent.class);
    }

    // Player 3 draws 2 cards of the "Support the People" that player 2 plays.
    private void supportThePeople() {
        hand(2, card(1, SUPPORT_THE_PEOPLE));
        hand(3, card(3, GUTS_AND_INITIATIVE), card(3, RESTORE_ORDER));
        stack(LEADERSHIP, card(1, EXECUTIVE_ORDER));
        stack(TACTICS, card(1, LAUNCH_SCOUT));
        seat(3, TOM_ZAREK, HANGAR_DECK);
        stack(POLITICS, card(3, INVESTIGATIVE_COMMITTEE), card(1, CONSOLIDATE_POWER));

        check(SkillCheckType.CRASH_LANDING);
        submit(2, new PlayCardsBeforeSkillCheckEvent(2, List.of(card(1, SUPPORT_THE_PEOPLE))));
        passUntil(PickDrawEvent.class);
        submit(3, new PickDrawEvent(3, Map.of(SkillCardColor.POLITICS, 2), null));
        while (asksFor(PickDrawEvent.class)) {
            pass();
        }
    }

    // 11. Destiny, 12. "Add Dee's "Fast Learner" cards to the skill check": her cards lie with the Destiny cards before
    // anyone plays in
    @Test
    void theCardsOfFastLearnerAndDestinyLieInTheCheckBeforeAnyonePlays() {
        gifted(2, ANASTASIA_DEE_DUALLA);
        stack(TACTICS, card(1, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT), card(3, STRATEGIC_PLANNING));

        check(SkillCheckType.CRASH_LANDING);
        choose(2, new FastLearnerEvent(2, SkillCardColor.TACTICS));
        choose(2, new FastLearnerIntoCheckEvent(2, List.of(card(1, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT), card(3, STRATEGIC_PLANNING))));
        passUntil(PlayCardsIntoSkillCheckEvent.class);

        assertEquals(5, game().activeSkillCheck().cards().size());
    }

    // 10. the Chief of Staff, 13. "All players play skill cards into the check, in player order, starting left of the
    // current player (Probation may be triggered by the President)", 14. "Blind Devotion"
    @Test
    void theCardsGoInFromTheLeftWithProbationAndBlindDevotionAfterThem() {
        gifted(3, CHIEF_GALEN_TYROL);
        president(1);
        setUp(ops -> {
            ops.titles().putInPlay(QuorumCard.ASSIGN_CHIEF_OF_STAFF, 4);
            ops.titles().putInPlay(QuorumCard.PROBATION, 2);
        });
        for (int player = 1; player <= 5; player++) {
            hand(player, card(1, REPAIR));
        }

        check(SkillCheckType.CRASH_LANDING);
        passUntil(UseChiefOfStaffEvent.class);
        pass();
        playIn(2);
        assertAsksFor(UseProbationEvent.class);
        pass();
        for (int player : new int[]{3, 4, 5, 1}) {
            playIn(player);
        }
        assertAsksFor(BlindDevotionEvent.class);
        assertFalse(game().activeSkillCheck().cardsDivided());
    }

    // 15. Shuffle, 16. Reveal, 17. "Human Delusion", 18. "Quick Fix", which may discard one of Caprica Six's cards then
    @Test
    void quickFixFollowsHumanDelusion() {
        gifted(1, CALLANDRA_CALLY_TYROL);
        capricaSix(4);
        hand(4, card(4, REPAIR));

        check(SkillCheckType.CRASH_LANDING);
        passUntil(HumanDelusionEvent.class);
        assertTrue(game().activeSkillCheck().cardsDivided());
        submit(4, new HumanDelusionEvent(4, List.of(card(4, REPAIR))));
        choose(1, new QuickFixEvent(1, card(4, REPAIR)));

        assertEquals(-2, totalStrength());
    }

    // 17. "Human Delusion", 19. the skill check abilities, those on her cards too, and 21. the consequences they trigger
    @Test
    void theAbilitiesOnTheCardsOfHumanDelusionResolve() {
        capricaSix(4);
        hand(4, card(0, INSTALL_UPGRADES));
        // one more than the check takes, as a new Destiny deck would take the card drawn for "Install Upgrades"
        destiny(card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER), card(1, EXECUTIVE_ORDER));
        stack(ENGINEERING, card(1, REPAIR));

        check(SkillCheckType.POWER_FAILURE);
        passUntil(HumanDelusionEvent.class);
        submit(4, new HumanDelusionEvent(4, List.of(card(0, INSTALL_UPGRADES))));
        passToTheEnd();

        assertEquals(List.of(new SkillCheckFact.AbilityResolved(INSTALL_UPGRADES)), facts(SkillCheckFact.AbilityResolved.class));
        assertEquals(List.of(card(1, REPAIR)), player(1).skillCards().cards());
        assertTrue(facts(Fact.class).stream().anyMatch(fact -> fact.toString().contains("GALACTICA_DAMAGE"))); // the consequence
    }

    // 19. "Order decided by current player, and only one of each. [...] Once they are activated, they WILL have the effect
    // later, even if they are removed from the check by another skill check ability"
    @Test
    void anAbilityResolvesOnceAndKeepsItsEffectWhenItsCardIsTaken() {
        destiny(card(0, IRON_WILL), card(0, IRON_WILL));
        hand(2, card(0, QUICK_THINKING), card(3, LAUNCH_SCOUT));

        check(SkillCheckType.CRASH_LANDING);
        playIn(2);
        passUntil(ResolveSkillCheckAbilityEvent.class);
        assertEquals(1, asked());
        choose(1, new ResolveSkillCheckAbilityEvent(IRON_WILL));
        submit(1, new QuickThinkingEvent(card(0, IRON_WILL)));
        passToTheEnd();

        assertEquals(1, facts(SkillCheckFact.AbilityResolved.class).stream().filter(fact -> fact.type() == IRON_WILL).count());
        assertEquals(List.of(new SkillCheckFact.FailResultPrevented()), facts(SkillCheckFact.FailResultPrevented.class));
    }

    // 20. "Daybreak reckless resolution", 21. "Trigger Consequences": the rulebook has them the other way around, and
    // stands: "Then, [...] resolve the "consequence" result [...]. Finally, after resolving all skill abilities during a
    // Reckless skill check follow the procedure for Reckless skill checks" (rule 10.3.1 step 5)
    @Test
    void theConsequencesComeBeforeTheRecklessTreacheryCards() {
        destiny(card(0, INSTALL_UPGRADES), card(1, EXECUTIVE_ORDER));
        hand(2, card(3, GUTS_AND_INITIATIVE), card(0, INSTALL_UPGRADES));
        stack(TREACHERY, card(3, BAIT));

        check(SkillCheckType.POWER_FAILURE);
        submit(2, new PlayCardsBeforeSkillCheckEvent(2, List.of(card(3, GUTS_AND_INITIATIVE))));
        playIn(2);
        passToTheEnd();

        val facts = facts(Fact.class);
        val damage = index(facts, fact -> fact.toString().contains("GALACTICA_DAMAGE"));
        val treachery = index(facts, fact -> fact.toString().contains("BAIT"));
        assertTrue(damage < treachery, () -> damage + " and " + treachery);
    }

    // 22. "Total Strength, taking into account All Hands on Deck, Establish Network and Adama's "Inspirational Leader"":
    // 2 cards of strength 0 count 1 each, the Engineering 3 counts 6, and the Destiny cards of strength 1 count positive
    @Test
    void theTotalCountsTheAbilitiesThatChangeTheStrength() {
        gifted(1, WILLIAM_ADAMA);
        hand(2, card(0, ALL_HANDS_ON_DECK), card(0, ESTABLISH_NETWORK), card(3, REPAIR));
        stack(CRISIS, CrisisCard.AIRLOCK_LEAK);

        run(new CrisisStepEvent());
        playIn(2);
        passToTheEnd();

        assertEquals(List.of(new SkillCheckFact.TotalStrengthDetermined(1 + 1 + 6 + 1 + 1)), facts(SkillCheckFact.TotalStrengthDetermined.class));
    }

    // 22. the total, 23. "Declare Emergency", 24. the outcome, 26. "Change of Plans", 29. "Command Authority"
    @Test
    void declareEmergencyThenChangeOfPlansThenCommandAuthority() {
        gifted(5, WILLIAM_ADAMA);
        hand(2, card(5, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT), card(3, DECLARE_EMERGENCY));
        hand(3, card(3, CHANGE_OF_PLANS));

        check(SkillCheckType.CRASH_LANDING);
        passUntil(PlayCardsIntoSkillCheckEvent.class);
        submit(2, new PlayCardsIntoSkillCheckEvent(2, List.of(card(5, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT))));
        passUntil(PlayInterruptCardEvent.class);
        assertEquals(5, game().activeSkillCheck().totalStrength());
        assertNull(game().activeSkillCheck().result());
        submit(2, PlayInterruptCardEvent.play(2, card(3, DECLARE_EMERGENCY)));

        assertEquals(SkillCheckResult.PASS, game().activeSkillCheck().result());
        submit(3, PlayInterruptCardEvent.play(3, card(3, CHANGE_OF_PLANS)));
        while (asksFor(PickDrawEvent.class)) {
            submit(asked(), new PickDrawEvent(asked(), Map.of(SkillCardColor.TACTICS, 2), null));
        }
        assertAsksFor(CommandAuthorityEvent.class);
        assertEquals(1, facts(SkillCheckFact.PassResultReplaced.class).size());
    }

    // 25. "Receive Miracle token from A Second Chance (if the current player is eligible for that)", 26. "Change of Plans"
    @Test
    void theMiracleTokenOfASecondChanceComesBeforeChangeOfPlans() {
        setUp(ops -> ops.player(1).loseMiracleTokens());
        hand(2, card(5, A_SECOND_CHANCE), card(5, LAUNCH_SCOUT), card(5, STRATEGIC_PLANNING), card(3, LAUNCH_SCOUT));
        hand(3, card(3, CHANGE_OF_PLANS));

        check(SkillCheckType.CRASH_LANDING);
        submit(2, new PlayCardsBeforeSkillCheckEvent(2, List.of(card(5, A_SECOND_CHANCE))));
        passUntil(PlayCardsIntoSkillCheckEvent.class);
        playIn(2);
        passUntil(PlayInterruptCardEvent.class);

        assertEquals(1, player(1).miracleTokens());
    }

    // 27. the outcome, 28. "Process Install Upgrades": the cards the fail result takes aren't those it draws
    @Test
    void installUpgradesDrawsAfterTheOutcome() {
        destiny(card(0, INSTALL_UPGRADES), card(1, EXECUTIVE_ORDER));
        hand(1, card(1, LAUNCH_SCOUT), card(2, LAUNCH_SCOUT));
        stack(ENGINEERING, card(2, REPAIR));

        check(SkillCheckType.LOSS_OF_A_FRIEND);
        passUntil(DiscardSkillCardsEvent.class);
        assertEquals(2, player(1).skillCards().size());
        submit(1, new DiscardSkillCardsEvent(1, player(1).skillCards().cards()));
        passToTheEnd();

        assertEquals(List.of(card(2, REPAIR)), player(1).skillCards().cards());
    }

    // 28. "Install Upgrades", 29. "Command Authority", 30. the cards are discarded
    @Test
    void commandAuthorityComesAfterInstallUpgradesAndBeforeTheDiscard() {
        gifted(5, WILLIAM_ADAMA);
        destiny(card(0, INSTALL_UPGRADES), card(1, EXECUTIVE_ORDER));
        stack(ENGINEERING, card(2, REPAIR));

        check(SkillCheckType.CRASH_LANDING);
        while (!asksFor(CommandAuthorityEvent.class)) {
            passOrChooseTheFirst();
        }

        assertEquals(List.of(card(2, REPAIR)), player(1).skillCards().cards());
        assertEquals(2, game().activeSkillCheck().dividedCards().size());
    }

    // Notes (1) to (3): "A player who is in a Cylon location or in the Brig cannot play more than 1 card; an infiltrating
    // player (except Simon) cannot play more than 2 cards; Gaeta cannot play more than 3 cards"
    @Test
    void theBrigCylonsLeadersAndGaetaPlayAFewCardsOnly() {
        setUp(ops -> ops.player(2).sendTo(BRIG));
        reveal(3, LoyaltyCard.CYLON_REDUCE_MORALE);
        seat(4, CAVIL, CYLON_FLEET);
        setUp(ops -> ops.player(4).infiltrateGalactica(ARMORY));
        for (int player = 2; player <= 5; player++) {
            repairs(player, 4);
        }

        check(SkillCheckType.CRASH_LANDING);

        assertMayPlay(2, 1);
        assertMayPlay(3, 1);
        assertMayPlay(4, 2);
        assertMayPlay(5, 3);
    }

    // Note (4): "Cally cannot play exactly 1 card unless she is in the Brig"
    @Test
    void callyPlaysNoSingleCardOutsideTheBrig() {
        gifted(2, CALLANDRA_CALLY_TYROL);
        hand(2, card(1, REPAIR), card(2, REPAIR));

        check(SkillCheckType.CRASH_LANDING);
        passUntil(PlayCardsIntoSkillCheckEvent.class);

        assertRefused(2, new PlayCardsIntoSkillCheckEvent(2, List.of(card(1, REPAIR))));
        submit(2, new PlayCardsIntoSkillCheckEvent(2, List.of(card(1, REPAIR), card(2, REPAIR))));
    }

    @Test
    void callyPlaysOneCardFromTheBrig() {
        gifted(2, CALLANDRA_CALLY_TYROL);
        setUp(ops -> ops.player(2).sendTo(BRIG));
        hand(2, card(1, REPAIR), card(2, REPAIR));

        check(SkillCheckType.CRASH_LANDING);
        passUntil(PlayCardsIntoSkillCheckEvent.class);

        assertRefused(2, new PlayCardsIntoSkillCheckEvent(2, List.of(card(1, REPAIR), card(2, REPAIR))));
        submit(2, new PlayCardsIntoSkillCheckEvent(2, List.of(card(1, REPAIR))));
    }

    // Note (5): "Doral cannot contribute on another player's action step"
    @Test
    void doralPlaysNothingInTheActionStepOfAnotherPlayer() {
        seat(2, AARON_DORAL, CAPRICA);
        setUp(ops -> ops.player(2).infiltrateGalactica(ARMORY));
        hand(2, card(1, REPAIR));

        check(SkillCheckType.CRASH_LANDING);
        passUntil(PlayCardsIntoSkillCheckEvent.class);

        assertEquals(3, asked());
    }

    // Note (6): "Simon must play 1 card face-up, and can play a maximum of 2 cards (or 3 when infiltrating)"
    @Test
    void simonPlaysTwoCardsOneOfThemFaceUp() {
        seat(2, SIMON_ONEIL, CYLON_FLEET);
        repairs(2, 3);

        check(SkillCheckType.CRASH_LANDING);

        assertMayPlay(2, 2);
        assertAsksFor(LogicBoundEvent.class);
    }

    @Test
    void anInfiltratingSimonPlaysThreeCards() {
        seat(2, SIMON_ONEIL, CYLON_FLEET);
        setUp(ops -> ops.player(2).infiltrateGalactica(ARMORY));
        repairs(2, 4);

        check(SkillCheckType.CRASH_LANDING);

        assertMayPlay(2, 3);
        assertAsksFor(LogicBoundEvent.class);
    }

    private void assertMayPlay(int playerNumber, int most) {
        passUntil(PlayCardsIntoSkillCheckEvent.class);
        while (asked() != playerNumber) {
            pass();
        }
        val cards = player(playerNumber).skillCards().cards().subList(0, most + 1);
        assertRefused(playerNumber, new PlayCardsIntoSkillCheckEvent(playerNumber, cards));
        submit(playerNumber, new PlayCardsIntoSkillCheckEvent(playerNumber, cards.subList(0, most)));
    }

    private void repairs(int playerNumber, int count) {
        hand(playerNumber, IntStream.rangeClosed(1, count).mapToObj(value -> card(value, REPAIR)).toArray(SkillCard[]::new));
    }

    // Plays the player's hand in once it is his turn to.
    private void playIn(int playerNumber) {
        passUntil(PlayCardsIntoSkillCheckEvent.class);
        assertEquals(playerNumber, asked());
        submit(playerNumber, new PlayCardsIntoSkillCheckEvent(playerNumber, player(playerNumber).skillCards().cards()));
    }

    // Passes, and takes the first option of what has to be chosen, e.g. which battlestar to damage.
    private void passToTheEnd() {
        while (!idle()) {
            passOrChooseTheFirst();
        }
    }

    private void passOrChooseTheFirst() {
        if (pending() instanceof AwaitingChoice(var player, var options) && !options.contains(single(new NoOpEvent(player)))) {
            choose(player, options.iterator().next());
        } else {
            pass();
        }
    }

    private void gifted(int playerNumber, Character character) {
        seat(playerNumber, character, ADMIRALS_QUARTERS);
        setUp(ops -> {
            if (player(playerNumber).miracleTokens() == 0) {
                ops.player(playerNumber).gainMiracleToken();
            }
        });
    }

    private void capricaSix(int playerNumber) {
        seat(playerNumber, CAPRICA_SIX, CAPRICA);
        setUp(ops -> {
            ops.player(playerNumber).infiltrateGalactica(ARMORY);
            ops.player(playerNumber).gainMiracleToken();
        });
    }

    private int totalStrength() {
        passToTheEnd();
        return facts(SkillCheckFact.TotalStrengthDetermined.class).getFirst().totalStrength();
    }

    private long used(CharacterAbility ability) {
        return facts(PlayerFact.AbilityUsed.class).stream().filter(fact -> fact.ability() == ability).count();
    }

    private static int index(List<Fact> facts, Predicate<Fact> wanted) {
        return IntStream.range(0, facts.size()).filter(i -> wanted.test(facts.get(i))).findFirst().orElseThrow();
    }
}
