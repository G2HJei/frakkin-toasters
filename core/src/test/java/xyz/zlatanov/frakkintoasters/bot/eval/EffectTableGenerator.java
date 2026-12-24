package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.SneakyThrows;
import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.bot.Answers;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.FollowupUtils;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.ControversialSpeechResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.ControversialSpeechResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.PeacefulResistanceResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.PeacefulResistanceResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.RuinedReputationResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.RuinedReputationResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.SendAMessageResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.mutiny.SendAMessageResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AuthorizationOfBrutalForceResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.AuthorizationOfBrutalForceResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.quorum.CivilianSelfDefenseResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.CivilianSelfDefenseResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.quorum.EncourageMutinyResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.EncourageMutinyResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.quorum.FoodRationingResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.FoodRationingResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.quorum.InspirationalSpeechResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.InspirationalSpeechResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ReleaseCylonMugshotsResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.quorum.ReleaseCylonMugshotsResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.LaunchScoutResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.LaunchScoutResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ScoutForFuelResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.ScoutForFuelResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.TestTheLimitsResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.skillcard.TestTheLimitsResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.action.title.NukeResultEvent;
import xyz.zlatanov.frakkintoasters.event.action.title.NukeResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.event.crisis.CrisisCardFollowups;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisRollEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.SuperCrisisCardFollowups;
import xyz.zlatanov.frakkintoasters.event.interrupt.MajorVictoryResultEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.MajorVictoryResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.jump.DestinationCardFollowups;
import xyz.zlatanov.frakkintoasters.event.jump.RiskResultEvent;
import xyz.zlatanov.frakkintoasters.event.jump.RiskResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.jump.RiskShipsEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.BasestarBridgeAbility;
import xyz.zlatanov.frakkintoasters.event.location.cylon.BasestarBridgeAbilityResultEvent;
import xyz.zlatanov.frakkintoasters.event.location.cylon.BasestarBridgeAbilityResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.galactica.ArmoryResultEvent;
import xyz.zlatanov.frakkintoasters.event.location.galactica.ArmoryResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.MainBatteriesResultEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.MainBatteriesResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.PegasusCicResultEvent;
import xyz.zlatanov.frakkintoasters.event.location.pegasus.PegasusCicResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonRevealPowers;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PresidentDetentionResultEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.PresidentDetentionResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.SkillCheckResultFollowups;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.DefendingAPrisonerFailResultEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.DefendingAPrisonerFailResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailResultEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.result.KeepTabsOnVisitorFailResultEventProcessor;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.event.ally.AllyCardFollowups;
import xyz.zlatanov.frakkintoasters.event.ally.ResolveAllyRollEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.AttackOccupationForcesResultEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.AttackOccupationForcesResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.newcaprica.DetainHumanResultEvent;
import xyz.zlatanov.frakkintoasters.event.newcaprica.DetainHumanResultEventProcessor;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.event.player.PickDrawEvent;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.ship.AssaultRaptor;
import xyz.zlatanov.frakkintoasters.state.ship.Basestar;
import xyz.zlatanov.frakkintoasters.state.ship.CivilianShip;
import xyz.zlatanov.frakkintoasters.state.ship.HeavyRaider;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.ship.Raptor;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.Viper;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.BOTTOM;
import static xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section.TOP;
import static xyz.zlatanov.frakkintoasters.state.board.Location.*;
import static xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard.NOT_CYLON;
import static xyz.zlatanov.frakkintoasters.state.character.Character.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult.*;

/**
 * Measures the {@link EffectTable}: runs each outcome through the real processors on a mid-game test game and diffs
 * the game before and after it (agents/bots.md, "Evaluation"). A decision inside an effect takes its first legal answer, a
 * choice its first option that has one, and an outcome that rolls the die is measured on each of its eight faces and
 * averaged. An outcome that reads the state is measured in this one state, so the table is an estimate.
 */
public final class EffectTableGenerator extends TestHarness {

    private static final int PLAYERS   = 4;
    private static final int CURRENT   = 1;
    private static final int PRESIDENT = 2;
    private static final int ADMIRAL   = 3;
    private static final int CAG       = 4;
    private static final int FACES     = 8;
    // the decks' order and the rolls after the first, so the table comes out the same every time
    private static final long SEED     = 7;

    /**
     * @param failures the outcomes that couldn't be measured, with why: a bug in the generator or in a card
     */
    public record Generated(EffectTable table, List<String> failures) {
    }

    public static Generated generate() {
        return new EffectTableGenerator().all();
    }

    private Generated all() {
        val rows = new TreeMap<EffectKey, Effect>();
        val failures = new ArrayList<String>();
        for (val type : SkillCheckType.values()) {
            for (val result : results(type)) {
                measure(rows, failures, EffectKey.check(type, result), type.isMission(), () -> prepare(type),
                        () -> check(type, result));
            }
        }
        for (val card : CrisisCard.values()) {
            for (val section : crisisSections(card)) {
                measure(rows, failures, EffectKey.crisis(card, section), false, () -> prepare(card),
                        () -> crisis(card, section));
            }
        }
        for (val card : SuperCrisisCard.values()) {
            if (card.skillCheck() == null) {
                for (val section : Section.values()) {
                    measure(rows, failures, EffectKey.superCrisis(card, section),
                            () -> new SuperCrisisCardFollowups(game).followup(card, section));
                }
            }
        }
        for (val card : DestinationCard.values()) {
            if (card == DestinationCard.MISJUMP) {
                continue; // no effect of its own: a new card is drawn in its place
            }
            measure(rows, failures, EffectKey.destination(card), () -> DestinationCardFollowups.effects(game, card));
        }
        for (val card : LoyaltyCard.values()) {
            if (card.isCylon()) {
                measure(rows, failures, EffectKey.reveal(card), false, () -> reveal(card),
                        () -> CylonRevealPowers.power(game, CURRENT, card));
            }
        }
        // the jump adds a destination's distance, not its card
        Arrays.stream(DestinationCard.values()).forEach(card -> rows.computeIfPresent(EffectKey.destination(card),
                (key, effect) -> effect.plus(Effect.of(Map.of(Measure.DISTANCE, card.distance())))));
        for (val source : RollSource.values()) {
            measure(rows, failures, source);
        }
        return new Generated(new EffectTable(rows), failures);
    }

    /**
     * A roll as what rolls the die makes it.
     *
     * @param result the event that reads the die
     */
    private record Rolled(RollFor rollFor, Event result) {
    }

    // Each outcome of what rolls the die, averaged over the faces that reach it.
    private void measure(Map<EffectKey, Effect> rows, List<String> failures, RollSource source) {
        try {
            val sums = new TreeMap<Integer, Effect>();
            val faces = new TreeMap<Integer, Integer>();
            for (int face = 1; face <= FACES; face++) {
                midGame(Game.builder(PLAYERS).randomness(Randomness.seeded(SEED)).build());
                die.seed(SEED + face);
                prepare(source);
                val before = snapshot();
                val rolled = rolled(source);
                if (rolled == null) {
                    return;
                }
                if (rolled.rollFor().source() != source) {
                    throw new AssertionError("rolls for " + rolled.rollFor().source());
                }
                nextRoll(face);
                run(FollowupUtils.rollDie(game.decidingPlayerNumber(), rolled.rollFor(), rolled.result()));
                val outcome = Dice.outcome(rolled.rollFor().steps(), face);
                sums.merge(outcome, snapshot().plus(before.times(-1)), Effect::plus);
                faces.merge(outcome, 1, Integer::sum);
            }
            sums.forEach((outcome, sum) -> rows.put(EffectKey.roll(source, outcome), sum.times(1.0 / faces.get(outcome))));
        } catch (RuntimeException | AssertionError e) {
            failures.add(EffectKey.Kind.ROLL + " " + source + ": " + e);
        }
    }

    // A centurion boarded for the rolls that destroy one, the main batteries' targets of each kind in their area, a
    // President on New Caprica for the roll of his Title Card, an occupation force beside the two whose action the other
    // rolls of New Caprica are, and its phase for its Crisis Cards.
    private void prepare(RollSource source) {
        if (source == RollSource.ARMORY || source == RollSource.SEND_A_MESSAGE) {
            galacticaBoard.boardGalactica(centurion());
        }
        if (source == RollSource.MAIN_BATTERIES) {
            place(GALACTICA_SPACE_1, viper(), civilianShip(), raider(), raider());
        }
        if (source == RollSource.PRESIDENT_DETENTION) {
            ops.newCaprica().start();
            ops.player(PRESIDENT).moveTo(RESISTANCE_HQ);
        }
        if (source == RollSource.OCCUPATION_FORCES_ATTACK || source == RollSource.DETAIN_HUMAN) {
            ops.newCaprica().start();
            ops.player(CURRENT).moveTo(SHIPYARD);
            ops.player(CAG).moveTo(SHIPYARD);
            ops.newCaprica().placeOccupationForce(SHIPYARD);
        }
        if (source == RollSource.DETAIN_HUMAN) {
            reveal(LoyaltyCard.CYLON_REDUCE_MORALE);
        }
        if (source.source() instanceof CrisisCard card) {
            prepare(card);
        }
    }

    // The New Caprica Crisis Cards are drawn in its phase alone: the board in play with Galactica away, the humans on
    // New Caprica, the CAG in "Detention", an occupation force on two locations and the civilian ships locked.
    private void prepare(CrisisCard card) {
        if (!CrisisCard.NEW_CAPRICA.contains(card)) {
            return;
        }
        ops.newCaprica().start();
        ops.player(CURRENT).moveTo(SHIPYARD);
        ops.player(PRESIDENT).moveTo(RESISTANCE_HQ);
        ops.player(ADMIRAL).moveTo(RESISTANCE_HQ);
        ops.player(CAG).moveTo(DETENTION);
        ops.newCaprica().placeOccupationForce(SHIPYARD);
        ops.newCaprica().placeOccupationForce(BREEDERS_CANYON);
        ops.newCaprica().lockCivilianShips();
    }

    // The roll in the mid-game state: the ships' rolls on the basestar's area, the centurion's on the one that boarded,
    // a card's on the President's or the CAG. Null for "FTL Control", whose roll is worth the population the jump
    // saves, which the bot reads off the jump track.
    private Rolled rolled(RollSource source) {
        return switch (source) {
            case FTL_CONTROL -> null;
            case ARMORY -> new Rolled(ArmoryResultEventProcessor.ROLL_FOR, new ArmoryResultEvent(boarded()));
            case MAIN_BATTERIES -> new Rolled(MainBatteriesResultEventProcessor.ROLL_FOR,
                    new MainBatteriesResultEvent(GALACTICA_SPACE_1));
            case PEGASUS_CIC -> {
                val basestar = shipIn(GALACTICA_SPACE_1, Basestar.class);
                yield new Rolled(PegasusCicResultEventProcessor.rollFor(game, basestar), new PegasusCicResultEvent(basestar));
            }
            case BASESTAR_BRIDGE_JUMP_OR_PURSUIT -> bridge(BasestarBridgeAbility.JUMP_OR_PURSUIT);
            case BASESTAR_BRIDGE_GALACTICA_DAMAGE -> bridge(BasestarBridgeAbility.GALACTICA_DAMAGE);
            case NUKE, UNAUTHORIZED_USAGE -> new Rolled(NukeResultEventProcessor.rollFor(game, GALACTICA_SPACE_1, source),
                    new NukeResultEvent(ADMIRAL, GALACTICA_SPACE_1));
            case AUTHORIZATION_OF_BRUTAL_FORCE -> new Rolled(AuthorizationOfBrutalForceResultEventProcessor.ROLL_FOR,
                    new AuthorizationOfBrutalForceResultEvent());
            case CIVILIAN_SELF_DEFENSE -> new Rolled(CivilianSelfDefenseResultEventProcessor.ROLL_FOR,
                    new CivilianSelfDefenseResultEvent(shipIn(GALACTICA_SPACE_3, CivilianShip.class)));
            case ENCOURAGE_MUTINY -> new Rolled(EncourageMutinyResultEventProcessor.ROLL_FOR,
                    new EncourageMutinyResultEvent(CAG));
            case FOOD_RATIONING -> new Rolled(FoodRationingResultEventProcessor.ROLL_FOR, new FoodRationingResultEvent());
            case INSPIRATIONAL_SPEECH -> new Rolled(InspirationalSpeechResultEventProcessor.ROLL_FOR,
                    new InspirationalSpeechResultEvent());
            case RELEASE_CYLON_MUGSHOTS -> new Rolled(ReleaseCylonMugshotsResultEventProcessor.ROLL_FOR,
                    new ReleaseCylonMugshotsResultEvent());
            case CONTROVERSIAL_SPEECH -> new Rolled(ControversialSpeechResultEventProcessor.ROLL_FOR,
                    new ControversialSpeechResultEvent());
            case PEACEFUL_RESISTANCE -> new Rolled(PeacefulResistanceResultEventProcessor.ROLL_FOR,
                    new PeacefulResistanceResultEvent());
            case RUINED_REPUTATION -> new Rolled(RuinedReputationResultEventProcessor.ROLL_FOR,
                    new RuinedReputationResultEvent(CAG));
            case SEND_A_MESSAGE -> new Rolled(SendAMessageResultEventProcessor.ROLL_FOR, new SendAMessageResultEvent(boarded()));
            case LAUNCH_SCOUT -> new Rolled(LaunchScoutResultEventProcessor.ROLL_FOR, new LaunchScoutResultEvent(CURRENT));
            case SCOUT_FOR_FUEL -> new Rolled(ScoutForFuelResultEventProcessor.ROLL_FOR, new ScoutForFuelResultEvent());
            case TEST_THE_LIMITS -> new Rolled(TestTheLimitsResultEventProcessor.ROLL_FOR, new TestTheLimitsResultEvent());
            case MAJOR_VICTORY -> new Rolled(MajorVictoryResultEventProcessor.ROLL_FOR, new MajorVictoryResultEvent());
            case CYLON_REFINERY -> risk(RiskShipsEvent.Risk.CYLON_REFINERY);
            case ICY_MOON -> risk(RiskShipsEvent.Risk.ICY_MOON);
            case TYLIUM_PLANET -> risk(RiskShipsEvent.Risk.TYLIUM_PLANET);
            case DEFENDING_A_PRISONER -> new Rolled(DefendingAPrisonerFailResultEventProcessor.ROLL_FOR,
                    new DefendingAPrisonerFailResultEvent());
            case KEEP_TABS_ON_VISITOR -> new Rolled(KeepTabsOnVisitorFailResultEventProcessor.ROLL_FOR,
                    new KeepTabsOnVisitorFailResultEvent());
            case AN_AMBITIOUS_OPERATION, ANALYZE_ENEMY_FIGHTER, BOMB_THREAT, CRIPPLED_RAIDER, CYLON_GENOCIDE,
                 FOOD_HOARDING_IN_THE_FLEET, GALACTICA_FALLING_APART, INFORMING_THE_PUBLIC, ONE_LAST_COCKTAIL,
                 RELIGIOUS_TURMOIL, REQUISITION_FOR_DEMETRIUS, SCOUTING_FOR_FUEL, SEND_SURVEY_TEAM, SET_A_TRAP,
                 STARVATION_IN_DOGSVILLE, THE_PASSAGE, A_CYLON_ALLY, EXECUTION_LIST ->
                    crisisRoll((CrisisCard) source.source(), TOP);
            // the alternative of its check
            case RESCUE_DETAINEES -> crisisRoll(CrisisCard.RESCUE_DETAINEES, BOTTOM);
            case ALEX_CRASHDOWN_QUARTARARO, BRENDAN_HOT_DOG_COSTANZA, CALLANDRA_CALLY_TYROL, KARL_HELO_AGATHON -> {
                val card = (AllyCard) source.source();
                yield new Rolled(AllyCardFollowups.rollFor(card), new ResolveAllyRollEvent(card));
            }
            case PRESIDENT_DETENTION -> new Rolled(PresidentDetentionResultEventProcessor.ROLL_FOR,
                    new PresidentDetentionResultEvent(PRESIDENT));
            case OCCUPATION_FORCES_ATTACK -> new Rolled(AttackOccupationForcesResultEventProcessor.ROLL_FOR,
                    new AttackOccupationForcesResultEvent(CURRENT, SHIPYARD));
            case DETAIN_HUMAN -> new Rolled(DetainHumanResultEventProcessor.ROLL_FOR, new DetainHumanResultEvent(CURRENT, CAG));
        };
    }

    private Rolled bridge(BasestarBridgeAbility ability) {
        return new Rolled(BasestarBridgeAbilityResultEventProcessor.rollFor(game, ability),
                new BasestarBridgeAbilityResultEvent(CURRENT, ability));
    }

    private Rolled risk(RiskShipsEvent.Risk risk) {
        return new Rolled(RiskResultEventProcessor.rollFor(risk), new RiskResultEvent(risk));
    }

    // "Starvation in Dogsville"'s bottom section rolls too, and loses food instead: its top one stands for both.
    private Rolled crisisRoll(CrisisCard card, Section section) {
        ops.playCrisisCard(card);
        return new Rolled(new CrisisCardFollowups(game).rollFor(card, section), new ResolveCrisisRollEvent(card, section));
    }

    private int boarded() {
        return galacticaBoard.boardingPartyTrack().keySet().iterator().next().id();
    }

    private int shipIn(Location location, Class<? extends Ship> type) {
        return game.boards().galactica().shipsInSpace().entrySet().stream()
                .filter(entry -> entry.getValue() == location && type.isInstance(entry.getKey()))
                .findFirst()
                .orElseThrow()
                .getKey()
                .id();
    }

    static List<SkillCheckResult> results(SkillCheckType type) {
        return type.partialPass() == null ? List.of(PASS, FAIL) : List.of(PASS, PARTIAL_PASS, FAIL);
    }

    // The alternative of a skill check crisis, and both sections of an event crisis.
    static List<Section> crisisSections(CrisisCard card) {
        if (card.chooser() == null) {
            return List.of();
        }
        return card.skillCheck() == null ? List.of(TOP, BOTTOM) : List.of(BOTTOM);
    }

    private void measure(Map<EffectKey, Effect> rows, List<String> failures, EffectKey key, Supplier<Followup> outcome) {
        measure(rows, failures, key, false, () -> {
        }, outcome);
    }

    // A mission is played in an Earth game alone. What prepares the outcome comes before the game is measured.
    private void measure(Map<EffectKey, Effect> rows, List<String> failures, EffectKey key, boolean earth,
                         Runnable prepare, Supplier<Followup> outcome) {
        try {
            var sum = Effect.NONE;
            int faces = 0;
            for (int face = 1; face <= FACES; face++) {
                midGame(Game.builder(PLAYERS)
                        .objective(earth ? ObjectiveCard.EARTH : ObjectiveCard.KOBOL)
                        .randomness(Randomness.seeded(SEED))
                        .build());
                die.seed(SEED + face);
                prepare.run();
                val before = snapshot();
                nextRoll(face);
                run(outcome.get());
                val rolled = !die.holdsRoll();
                sum = sum.plus(snapshot().plus(before.times(-1)));
                faces++;
                if (!rolled) {
                    break; // the same on every face
                }
            }
            rows.put(key, sum.times(1.0 / faces));
        } catch (RuntimeException | AssertionError e) {
            failures.add(key + ": " + e);
        }
    }

    // The "Brig" and the "Detention" check are a prisoner's: their target sits there before them.
    private void prepare(SkillCheckType type) {
        crisisCard(type).ifPresent(this::prepare);
        if (type == SkillCheckType.BRIG) {
            moveTo(Location.BRIG, LEE_APOLLO_ADAMA);
        }
        if (type == SkillCheckType.DETENTION) {
            ops.newCaprica().start();
            moveTo(DETENTION, LEE_APOLLO_ADAMA);
        }
    }

    private Followup check(SkillCheckType type, SkillCheckResult result) {
        if (type.isMission()) {
            game.missions().activate(Arrays.stream(MissionCard.values())
                    .filter(card -> card.skillCheckType() == type)
                    .findFirst()
                    .orElseThrow());
        }
        crisisCard(type).ifPresent(ops::playCrisisCard);
        game.startSkillCheck(type).targetPlayerNumber(CAG).result(result);
        return new SkillCheckResultFollowups(game).followup();
    }

    private static Optional<CrisisCard> crisisCard(SkillCheckType type) {
        return Arrays.stream(CrisisCard.values()).filter(card -> card.skillCheck() == type).findFirst();
    }

    private Followup crisis(CrisisCard card, Section section) {
        ops.playCrisisCard(card); // as the Crisis step does, so the card is the one being resolved
        val choice = execute(new ResolveCrisisCardEvent(card));
        if (!(choice instanceof Followup.OneOf oneOf)) {
            throw new AssertionError("no choice of section: " + choice);
        }
        return oneOf.options().stream()
                .filter(option -> option instanceof Followup.Single(ChooseCrisisSectionEvent event) && event.section() == section)
                .findFirst()
                .orElseThrow(() -> new AssertionError(section + " can't be chosen"));
    }

    private void reveal(LoyaltyCard card) {
        player(CURRENT).loyaltyCards().addOnTop(card).reveal(card);
    }

    // Four players, the titles apart, with fewer resources than at the start, ships in space and a few cards each.
    private void midGame(Game template) {
        setUpGame(template);
        game.turn().number(5); // under way, so no Cylon Leader replaces an executed character
        seat(CURRENT, FELIX_GAETA, COMMAND);
        seat(PRESIDENT, LAURA_ROSLIN, PRESIDENTS_OFFICE);
        seat(ADMIRAL, WILLIAM_ADAMA, ADMIRALS_QUARTERS);
        seat(CAG, LEE_APOLLO_ADAMA, HANGAR_DECK);
        president(LAURA_ROSLIN);
        admiral(WILLIAM_ADAMA);
        cag(LEE_APOLLO_ADAMA);
        loyaltyNotCylonDeck.nextCard(NOT_CYLON); // for an execution
        galacticaBoard.decreaseFuel(2).decreaseFood(2).decreaseMorale(3).decreasePopulation(3);
        galacticaBoard.advanceJumpPreparation();
        place(GALACTICA_SPACE_1, basestar(), raider(), raider());
        place(GALACTICA_SPACE_2, raider(), heavyRaider());
        place(GALACTICA_SPACE_3, viper(), civilianShip());
        place(GALACTICA_SPACE_4, viper(), civilianShip());
    }

    // Cards without an interrupt, so no window opens before a roll.
    private void seat(int player, Character character, Location location) {
        player(player).character(character);
        moveTo(location, character);
        player(player).skillCards().addOnTop(new SkillCard(2, CONSOLIDATE_POWER), new SkillCard(3, EXECUTIVE_ORDER),
                new SkillCard(2, REPAIR));
    }

    private Effect snapshot() {
        val values = new EnumMap<Measure, Integer>(Measure.class);
        val galactica = game.boards().galactica();
        values.put(Measure.FUEL, galactica.fuel());
        values.put(Measure.FOOD, galactica.food());
        values.put(Measure.MORALE, galactica.morale());
        values.put(Measure.POPULATION, galactica.population());
        values.put(Measure.GALACTICA_DAMAGE, galactica.damagedLocations().size());
        values.put(Measure.PEGASUS_DAMAGE, game.boards().pegasus().damagedLocations().size());
        val space = galactica.shipsInSpace().keySet();
        val flying = Stream.concat(space.stream(), galactica.reserves().stream()).toList();
        values.put(Measure.VIPERS, count(flying, Viper.class));
        values.put(Measure.RAPTORS, count(flying, Raptor.class) + count(flying, AssaultRaptor.class));
        values.put(Measure.CIVILIAN_SHIPS, civilianShips.size() + count(space, CivilianShip.class));
        values.put(Measure.RAIDERS, count(space, Raider.class));
        values.put(Measure.HEAVY_RAIDERS, count(space, HeavyRaider.class));
        values.put(Measure.BASESTARS, count(space, Basestar.class));
        values.put(Measure.CENTURIONS, galactica.boardingPartyTrack().values().stream()
                .mapToInt(position -> position.ordinal() + 1)
                .sum());
        values.put(Measure.JUMP, galactica.jumpPreparation().ordinal());
        values.put(Measure.DISTANCE, game.distanceTraveled());
        values.put(Measure.SKILL_CARDS, game.players().stream()
                .filter(player -> !player.isRevealedCylon())
                .mapToInt(player -> player.skillCards().size())
                .sum());
        values.put(Measure.TREACHERY, (int) destinyDeck.cards().stream()
                .filter(card -> card.type().color() == SkillCardColor.TREACHERY)
                .count());
        values.put(Measure.BRIG, located(BRIG) + located(DETENTION)); // the "Brig" of New Caprica (rule 9.8.2)
        values.put(Measure.SICKBAY, located(SICKBAY) + located(MEDICAL_CENTER)); // New Caprica's "Sickbay" (rule 9.8.3)
        values.put(Measure.EXECUTED, (int) game.removedComponents().items().stream()
                .filter(Character.class::isInstance)
                .count());
        values.put(Measure.MUTINY_CARDS, game.players().stream()
                .filter(player -> !player.isRevealedCylon())
                .mapToInt(player -> player.mutinyCards().size())
                .sum());
        return Effect.of(values);
    }

    private static int count(java.util.Collection<? extends Ship> ships, Class<? extends Ship> type) {
        return (int) ships.stream().filter(type::isInstance).count();
    }

    private int located(Location location) {
        return (int) game.players().stream()
                .filter(player -> player.character() != null)
                .filter(player -> game.locate(player.character()).filter(location::equals).isPresent())
                .count();
    }

    // Depth first, as the engine's agenda runs a followup.
    private void run(Followup followup) {
        switch (followup) {
            case Followup.None ignored -> {
            }
            case Followup.Single(PlayerDecisionEvent<?> decision) -> run(execute(answer(decision)));
            case Followup.Single(SimultaneousDecisionsEvent(var decisions)) ->
                    decisions.forEach(decision -> run(execute(answer(decision))));
            case Followup.Single(var event) -> run(execute(event));
            case Followup.AllOf all -> all.followups().forEach(this::run);
            case Followup.OneOf oneOf -> run(first(oneOf));
        }
    }

    private Event answer(PlayerDecisionEvent<?> decision) {
        val answers = LegalAnswers.of(game, decision);
        // "may draw": he does, like the first option of a choice
        val answer = answers.events().stream()
                .filter(event -> event instanceof PickDrawEvent pick && !pick.selection().isEmpty())
                .findFirst()
                .orElseGet(() -> Answers.first(answers));
        if (answer == null) {
            throw new AssertionError("no legal answer to " + decision);
        }
        return answer;
    }

    private Followup first(Followup.OneOf oneOf) {
        return oneOf.options().stream()
                .filter(option -> LegalAnswers.decisionOf(option) == null || !LegalAnswers.forOption(game, option).isEmpty())
                .findFirst()
                .orElseThrow(() -> new AssertionError("no option has an answer: " + oneOf));
    }

    @SneakyThrows
    @SuppressWarnings("unchecked")
    private <E extends Event> Followup execute(E event) {
        val processorClass = Class.forName(event.getClass().getName() + "Processor");
        val processor = (EventProcessor<E>) processorClass.getDeclaredConstructor().newInstance();
        return processor.prepare(game, event).run(ops);
    }
}
