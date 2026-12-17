package xyz.zlatanov.frakkintoasters.engine.pass;

import lombok.val;
import org.junit.jupiter.api.Test;
import xyz.zlatanov.frakkintoasters.engine.AnytimeTestEvent;
import xyz.zlatanov.frakkintoasters.engine.EngineStatus;
import xyz.zlatanov.frakkintoasters.engine.FailingEvent;
import xyz.zlatanov.frakkintoasters.engine.GameEngine;
import xyz.zlatanov.frakkintoasters.engine.GiveSkillCardEvent;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingChoice;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecision;
import xyz.zlatanov.frakkintoasters.engine.PendingInput.AwaitingDecisions;
import xyz.zlatanov.frakkintoasters.engine.PlaceRaiderEvent;
import xyz.zlatanov.frakkintoasters.engine.ScriptEvent;
import xyz.zlatanov.frakkintoasters.engine.TestEngines;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.journal.GameSnapshot;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.AutoPassed;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ChoiceMade;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.Undone;
import xyz.zlatanov.frakkintoasters.engine.pass.PassOffer.AnswerPass;
import xyz.zlatanov.frakkintoasters.engine.pass.PassOffer.Offer;
import xyz.zlatanov.frakkintoasters.engine.pass.PassOffer.OptionPass;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.Followup.OneOf;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.MeticulousEvent;
import xyz.zlatanov.frakkintoasters.event.character.ChooseADifferentPathEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForLoveEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForLoveOnPaidDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.character.MoralCompassEvent;
import xyz.zlatanov.frakkintoasters.event.character.PaidDiscardEvent;
import xyz.zlatanov.frakkintoasters.event.character.ReconEvent;
import xyz.zlatanov.frakkintoasters.event.character.ResolveDifferentPathEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.event.deck.CreateDestinyDeckEvent;
import xyz.zlatanov.frakkintoasters.event.endgame.CylonsWinEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEvent;
import xyz.zlatanov.frakkintoasters.event.player.SelectCharacterEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static xyz.zlatanov.frakkintoasters.engine.pass.PassMode.PASS;
import static xyz.zlatanov.frakkintoasters.engine.pass.PassMode.PASS_ONCE;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.CHOSEN;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.HAND;
import static xyz.zlatanov.frakkintoasters.state.board.Location.GALACTICA_SPACE_2;
import static xyz.zlatanov.frakkintoasters.state.board.Location.RESURRECTION_SHIP;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.*;
import static xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard.RIOTS_NO_JUMP;
import static xyz.zlatanov.frakkintoasters.state.ship.ShipType.VIPER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CALCULATIONS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.EVASIVE_MANOEUVRES;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

class AutoPassTest {

    private static final SkillCard                                PLANNING        = new SkillCard(3, STRATEGIC_PLANNING);
    private static final String                                   PLANNING_TOGGLE = PassToggles.card(STRATEGIC_PLANNING);
    private static final PlayerDecisionEvent<SelectCharacterEvent> PLAYER_1_SELECTS =
            new PlayerDecisionEvent<>(1, SelectCharacterEvent.class);
    private static final Followup                                 RECON_OFFER     =
            one(new ReconEvent(1), new NoOpEvent(1));

    private GameEngine engine;

    // "Play before any die roll to add 2 to the result": its narrower toggle names the roll, "any other roll" here.
    @Test
    void anInterruptWindowIsPassedWithoutACard() {
        engine = beforeARoll(2);

        val offer = offer();

        val planning = new Offer(PLANNING_TOGGLE, List.of(PassToggles.context(PLANNING_TOGGLE,
                PassToggles.rollKind(RollKind.OTHER))));
        assertEquals(Optional.of(new AnswerPass(PlayInterruptCardEvent.pass(2), List.of(planning))), offer);
    }

    // An attacked viper takes "Calculations" and "Evasive Maneuvers": an answer may play both, and each card is an offer
    // of its own. Seed 10 rolls a 7, where "Calculations" counts.
    @Test
    void anInterruptWindowOffersEachCardOfAnAnswerWithSeveral() {
        engine = TestEngines.start(3, Randomness.seeded(10), new ScriptEvent(all(
                all(new SelectCharacterEvent(1, WILLIAM_ADAMA), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new CreateDestinyDeckEvent()),
                all(new GiveSkillCardEvent(2, new SkillCard(1, EVASIVE_MANOEUVRES)),
                        new GiveSkillCardEvent(2, new SkillCard(1, CALCULATIONS)),
                        new LaunchViperEvent(1, VIPER, GALACTICA_SPACE_2),
                        new PlaceRaiderEvent(GALACTICA_SPACE_2),
                        new ActivateRaidersEvent()),
                single(new CylonsWinEvent()))));

        val offer = (AnswerPass) offer().orElseThrow();

        assertEquals(PlayInterruptCardEvent.pass(2), offer.answer());
        assertEquals(Set.of(PassToggles.card(EVASIVE_MANOEUVRES), PassToggles.card(CALCULATIONS)),
                offer.offers().stream().map(Offer::toggle).collect(Collectors.toSet()));
    }

    @Test
    void theTogglesPassWhenEachOfferHasOneThatDoesNotAsk() {
        engine = beforeARoll(2);
        val offer = offer().orElseThrow();
        val onThisRoll = offer.offers().getFirst().contexts().getFirst();

        assertEquals(Optional.empty(), AutoPass.skipped(offer, PassModes.NONE));
        assertEquals(List.of(PLANNING_TOGGLE), AutoPass.skipped(offer, modes(PLANNING_TOGGLE, PASS)).orElseThrow().toggles());
        // the most specific toggle that doesn't ask is the one a "Pass once" uses up
        assertEquals(List.of(onThisRoll),
                AutoPass.skipped(offer, new PassModes(Map.of(PLANNING_TOGGLE, PASS, onThisRoll, PASS_ONCE)))
                        .orElseThrow()
                        .toggles());
        assertEquals(Optional.empty(), AutoPass.skipped(offer,
                modes(PassToggles.context(PLANNING_TOGGLE, PassToggles.rollKind(RollKind.RAIDER_ATTACK)), PASS)));
    }

    // "Recon": the only other option is to go on without it.
    @Test
    void anOptionalAbilityIsPassedWithTheOtherOption() {
        engine = choosing(RECON_OFFER);

        assertEquals(Optional.of(new OptionPass(single(new NoOpEvent(1)), List.of(new Offer(PassToggles.ability(RECON), List.of())))),
                choiceOffer(RECON_OFFER, null));
    }

    // "Meticulous" is once per game: without a miracle token, what follows is no offer of it. The judgment reads the
    // offer, not whose sheet prints it.
    @Test
    void aMiracleAbilityWithoutATokenIsNoOffer() {
        val meticulous = one(new MeticulousEvent(1, RESURRECTION_SHIP), new NoOpEvent(1));
        engine = choosing(meticulous);
        assertTrue(choiceOffer(meticulous, null).isPresent());

        engine.submit(1, new AnytimeTestEvent(1));

        assertEquals(Optional.empty(), choiceOffer(meticulous, null));
    }

    // What the use itself queued follows it: it offers nothing to skip.
    @Test
    void anInputTheUseQueuedIsNoOffer() {
        engine = choosing(RECON_OFFER);

        assertEquals(Optional.empty(), choiceOffer(RECON_OFFER, new ReconEvent(1)));
    }

    @Test
    void anInputWithTwoSourcesIsNoOffer() {
        val two = one(new ReconEvent(1), new MeticulousEvent(1, RESURRECTION_SHIP), new NoOpEvent(1));
        engine = choosing(two);

        assertEquals(Optional.empty(), choiceOffer(two, null));
    }

    // "For Love": the discard that goes on without it has the same source, but names nobody who would use it.
    @Test
    void aDiscardWithoutForLoveIsItsPass() {
        val inFull = new ForcedDiscardEvent(2, CHOSEN, 2, true);
        val forced = one(new ForLoveEvent(1, 2, CHOSEN, 2), inFull);
        engine = choosing(forced);
        assertEquals(Optional.of(new OptionPass(single(inFull), List.of(new Offer(PassToggles.ability(FOR_LOVE), List.of())))),
                choiceOffer(forced, new ForcedDiscardEvent(2, CHOSEN, 2, false)));

        val paidInFull = new PaidDiscardEvent(2, List.of(PLANNING), true);
        val paid = one(new ForLoveOnPaidDiscardEvent(1, 2, List.of(PLANNING)), paidInFull);
        engine = choosing(paid);
        assertEquals(Optional.of(new OptionPass(single(paidInFull), List.of(new Offer(PassToggles.ability(FOR_LOVE), List.of())))),
                choiceOffer(paid, new PaidDiscardEvent(2, List.of(PLANNING), false)));
    }

    // An ally's "draw 2 trauma tokens or discard 3 Skill Cards": whoever chooses the discard doesn't use "For Love".
    @Test
    void aDiscardThatForLoveMayMakeSmallerIsNoOfferOfIt() {
        val ally = one(new DrawTraumaEvent(1, 2), new ForcedDiscardEvent(1, CHOSEN, 3, false));
        engine = choosing(ally);

        assertEquals(Optional.empty(), choiceOffer(ally, null));
    }

    // "Moral Compass" on a path that "Choose a Different Path" changed: to let the path stand is no use of it.
    @Test
    void aDifferentPathThatStandsIsThePassOfMoralCompass() {
        val stands = new ResolveDifferentPathEvent(RIOTS_NO_JUMP);
        val change = one(new MoralCompassEvent(1, RIOTS_NO_JUMP, Section.TOP), new MoralCompassEvent(1, RIOTS_NO_JUMP, Section.BOTTOM),
                stands);
        engine = choosing(change);

        assertEquals(Optional.of(new OptionPass(single(stands), List.of(new Offer(PassToggles.ability(MORAL_COMPASS), List.of())))),
                choiceOffer(change, new ChooseADifferentPathEvent(2, RIOTS_NO_JUMP)));
    }

    // The interrupt cards are those of the windows, and every toggle is known.
    // the cards into a skill check are passed for one check at a time
    @Test
    void theCardsIntoACheckAreNeverPassedForGood() {
        val modes = new PassModes(Map.of(PassToggles.CARDS_INTO_CHECK, PassMode.PASS));

        assertEquals(PassModes.NONE, modes);
        assertTrue(PassToggles.isKnown(PassToggles.CARDS_INTO_CHECK));
        assertEquals(PassMode.PASS_ONCE, new PassModes(Map.of(PassToggles.CARDS_INTO_CHECK, PassMode.PASS_ONCE))
                .modeOf(PassToggles.CARDS_INTO_CHECK));
    }

    @Test
    void theCatalogHoldsTheCardsOfEveryWindow() {
        val windows = Arrays.stream(InterruptWindow.class.getPermittedSubclasses())
                .flatMap(window -> instance(window).cards().stream())
                .collect(Collectors.toSet());

        assertEquals(windows, Set.copyOf(PassToggles.INTERRUPT_CARDS));
        assertTrue(PassToggles.all().stream().allMatch(PassToggles::isKnown));
        assertTrue(PassToggles.isKnown(PassToggles.context(PLANNING_TOGGLE, PassToggles.rollKind(RollKind.RAIDER_ATTACK))));
        assertTrue(PassToggles.isKnown(PassToggles.ability(RECON)));
        assertFalse(PassToggles.isKnown(PassToggles.ability(SKILLED_POLITICIAN))); // an "Action:"
        assertFalse(PassToggles.isKnown("SkillCardType:EXECUTIVE_ORDER"));
    }

    @Test
    void theRecommendedTogglesPassOnlyOnSomeRolls() {
        val modes = PassModes.RECOMMENDED.modes();

        assertEquals(13, modes.size());
        assertTrue(modes.keySet().stream().allMatch(PassToggles::isKnown));
        assertTrue(modes.keySet().stream().allMatch(toggle -> PassToggles.contextOf(toggle) != null));
        assertEquals(Set.of(PASS), Set.copyOf(modes.values()));
        assertEquals(PASS, PassModes.RECOMMENDED.modeOf(PassToggles.context(PassToggles.ability(HOTSHOT),
                PassToggles.rollKind(RollKind.CYLON_FLEET_PLACEMENT))));
        assertEquals(PASS, PassModes.RECOMMENDED.modeOf(PassToggles.context(
                PassToggles.card(SkillCardType.EVASIVE_MANOEUVRES), PassToggles.MISSED)));
        assertEquals(PassMode.ASK, PassModes.RECOMMENDED.modeOf(PLANNING_TOGGLE));
        assertEquals(PassMode.ASK, PassModes.RECOMMENDED.modeOf(PassToggles.context(PLANNING_TOGGLE,
                PassToggles.rollKind(RollKind.BASESTAR_ATTACK))));
    }

    // The pass is the player's answer, under the mark the engine gave it, and no input: undo goes back past it.
    @Test
    void theEnginePassesADecisionItsTogglesSkip() {
        engine = selectingBeforeARoll(2).withPassModes(2, modes(PLANNING_TOGGLE, PASS));
        val beforeTheSelection = engine.journal().entries();

        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        assertInstanceOf(EngineStatus.Finished.class, engine.status(1));
        val entries = engine.journal().entries();
        val pass = (ScopeOpened) entries.get(entries.indexOf(passedMark()) + 1);
        assertEquals(List.of(PlayInterruptCardEvent.pass(2), 2), List.of(pass.event(), pass.actor()));
        assertEquals(modes(PLANNING_TOGGLE, PASS), engine.passModes(2));
        assertUndoneTo(beforeTheSelection);
    }

    @Test
    void aPassOnceAsksAgainAfterIt() {
        engine = selectingBeforeARoll(2).withPassModes(2, modes(PLANNING_TOGGLE, PASS_ONCE));

        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        assertInstanceOf(EngineStatus.Finished.class, engine.status(1));
        assertEquals(PassModes.NONE, engine.passModes(2));
    }

    // The set asks player 3 still: only player 2's toggles pass.
    @Test
    void theEnginePassesAPlayerOfASet() {
        engine = selectingBeforeARoll(2, 3).withPassModes(2, modes(PLANNING_TOGGLE, PASS));

        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        assertEquals(Optional.of(new AwaitingDecisions(List.of(new PlayerDecisionEvent<>(3, PlayInterruptCardEvent.class)))),
                engine.pendingInput());
        assertTrue(engine.journal().entries().contains(passedMark()));
    }

    // A toggle set at the pause passes it at once, and that pass is no input either.
    @Test
    void aChangeOfTheTogglesPassesThePause() {
        engine = selectingBeforeARoll(2);
        val beforeTheSelection = engine.journal().entries();
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        assertEquals(Optional.of(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class))),
                engine.pendingInput());

        engine.changePassModes(2, modes(PLANNING_TOGGLE, PASS));

        assertInstanceOf(EngineStatus.Finished.class, engine.status(1));
        assertUndoneTo(beforeTheSelection);
    }

    // Setting them where the engine stands changes no journal: a restored game stays at its pause.
    @Test
    void togglesSetOnARestoredGameLeaveItsPause() {
        engine = beforeARoll(2);
        val entries = engine.journal().entries();

        engine.withPassModes(2, modes(PLANNING_TOGGLE, PASS));

        assertEquals(entries, engine.journal().entries());
        assertEquals(Optional.of(new AwaitingDecision(new PlayerDecisionEvent<>(2, PlayInterruptCardEvent.class))),
                engine.pendingInput());
    }

    // An undo doesn't stop at a pause the toggles would pass: the engine never stands there.
    @Test
    void undoGoesBackPastAPauseTheTogglesPass() {
        engine = selectingBeforeARoll(2);
        val beforeTheSelection = engine.journal().entries();
        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));
        engine.submit(2, PlayInterruptCardEvent.play(2, PLANNING));
        engine.withPassModes(2, modes(PLANNING_TOGGLE, PASS));

        engine.undo();

        assertEquals(Stream.concat(beforeTheSelection.stream(), Stream.of(new Undone(null))).toList(),
                engine.journal().entries());
    }

    @Test
    void theEngineChoosesThePassOfAnOffer() {
        engine = TestEngines.start(3, 42, new ScriptEvent(all(
                selections(),
                single(PLAYER_1_SELECTS),
                RECON_OFFER,
                single(new CylonsWinEvent()))));
        engine.withPassModes(1, modes(PassToggles.ability(RECON), PASS));

        engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH));

        val entries = engine.journal().entries();
        val mark = entries.indexOf(passedMark());
        assertEquals(new ChoiceMade(((AutoPassed) entries.get(mark)).scopeId(), 1, single(new NoOpEvent(1))),
                entries.get(mark + 1));
        assertInstanceOf(EngineStatus.Finished.class, engine.status(1));
        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) GameEngine.restore(engine.journal()).view()));
    }

    // "For Love": Sharon "Athena" Agathon isn't asked, and Laura Roslin discards her hand in full.
    @Test
    void theEnginePassesForLove() {
        // a Cylon Leader needs 4 players
        engine = TestEngines.start(4, 42, new ScriptEvent(all(
                all(new SelectCharacterEvent(1, LAURA_ROSLIN), new SelectCharacterEvent(2, SHARON_ATHENA_AGATHON),
                        new SelectCharacterEvent(3, SAUL_TIGH), new SelectCharacterEvent(4, KARA_STARBUCK_THRACE)),
                give(1, 1),
                single(new ForcedDiscardEvent(1, HAND, 0, false)),
                single(new CylonsWinEvent()))));
        assertEquals(new AwaitingChoice(2, Set.of(single(new ForLoveEvent(2, 1, HAND, 0)), single(new ForcedDiscardEvent(1, HAND, 0, true)))),
                engine.pendingInput().orElseThrow());

        engine.changePassModes(2, modes(PassToggles.ability(FOR_LOVE), PASS));

        assertNotNull(passedMark());
        assertInstanceOf(EngineStatus.Finished.class, engine.status(1));
        assertEquals(0, engine.view().player(1).skillCards().size());
        assertFalse(engine.view().turn().hasUsed(2, FOR_LOVE));
        assertEquals(GameSnapshot.of((Game) engine.view()), GameSnapshot.of((Game) GameEngine.restore(engine.journal()).view()));
    }

    // A failure after the pass rolls back the "Pass once" it used, with the journal.
    @Test
    void aRollbackGivesBackTheTogglesItUsed() {
        engine = TestEngines.start(3, 42, new ScriptEvent(all(
                selections(),
                single(PLAYER_1_SELECTS),
                RECON_OFFER,
                single(new FailingEvent()))));
        engine.withPassModes(1, modes(PassToggles.ability(RECON), PASS_ONCE));
        val entries = engine.journal().entries();

        assertThrows(FrakCallTheAdmiralException.class, () -> engine.submit(1, new SelectCharacterEvent(1, SAUL_TIGH)));

        assertEquals(entries, engine.journal().entries());
        assertEquals(modes(PassToggles.ability(RECON), PASS_ONCE), engine.passModes(1));
    }

    // Player 1 chooses later; the others are selected so a roll can be made.
    private static Followup selections() {
        return all(new SelectCharacterEvent(2, LAURA_ROSLIN), new SelectCharacterEvent(3, KARA_STARBUCK_THRACE),
                new CreateDestinyDeckEvent());
    }

    private static GameEngine beforeARoll(int... holders) {
        return TestEngines.start(3, 42, new ScriptEvent(all(
                all(new SelectCharacterEvent(1, WILLIAM_ADAMA), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE), new CreateDestinyDeckEvent()),
                give(holders),
                single(new KeepTabsOnVisitorFailEvent()),
                single(new CylonsWinEvent()))));
    }

    private static GameEngine selectingBeforeARoll(int... holders) {
        return TestEngines.start(3, 42, new ScriptEvent(all(
                selections(),
                give(holders),
                single(PLAYER_1_SELECTS),
                single(new KeepTabsOnVisitorFailEvent()),
                single(new CylonsWinEvent()))));
    }

    private static GameEngine choosing(Followup choice) {
        return TestEngines.start(3, 42, new ScriptEvent(all(
                all(new SelectCharacterEvent(1, SAUL_TIGH), new SelectCharacterEvent(2, LAURA_ROSLIN),
                        new SelectCharacterEvent(3, KARA_STARBUCK_THRACE)),
                choice,
                single(new CylonsWinEvent()))));
    }

    private static Followup give(int... holders) {
        return all(Arrays.stream(holders).mapToObj(holder -> (Event) new GiveSkillCardEvent(holder, PLANNING))
                .toArray(Event[]::new));
    }

    private Optional<PassOffer> offer() {
        val decision = ((AwaitingDecision) engine.pendingInput().orElseThrow()).decision();
        return AutoPass.offer(engine.view(), decision, LegalAnswers.of(engine.view(), decision), null);
    }

    private Optional<PassOffer> choiceOffer(Followup choice, Event topic) {
        assertEquals(new AwaitingChoice(1, ((OneOf) choice).options()), engine.pendingInput().orElseThrow());
        return AutoPass.offer(engine.view(), 1, List.copyOf(((OneOf) choice).options()),
                decision -> Optional.of(LegalAnswers.of(engine.view(), decision)), topic);
    }

    private void assertUndoneTo(List<JournalEntry> before) {
        engine.undo();

        assertEquals(Stream.concat(before.stream(), Stream.of(new Undone(null))).toList(), engine.journal().entries());
        val restored = GameEngine.restore(engine.journal());
        assertEquals(engine.pendingInput(), restored.pendingInput());
    }

    private JournalEntry passedMark() {
        return engine.journal().entries().stream().filter(AutoPassed.class::isInstance).findFirst().orElseThrow();
    }

    private static PassModes modes(String toggle, PassMode mode) {
        return new PassModes(Map.of(toggle, mode));
    }

    // The cards of a window don't depend on its fields.
    private static InterruptWindow instance(Class<?> window) {
        try {
            val components = window.getRecordComponents();
            val types = Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
            val arguments = Arrays.stream(types).map(type -> type == int.class ? (Object) 0 : null).toArray();
            return (InterruptWindow) window.getDeclaredConstructor(types).newInstance(arguments);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
