package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.SneakyThrows;
import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.TestHarness;
import xyz.zlatanov.frakkintoasters.bot.Answers;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ChooseCrisisSectionEvent.Section;
import xyz.zlatanov.frakkintoasters.event.crisis.ResolveCrisisCardEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.SuperCrisisCardFollowups;
import xyz.zlatanov.frakkintoasters.event.jump.DestinationCardFollowups;
import xyz.zlatanov.frakkintoasters.event.loyalty.CylonRevealPowers;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.SkillCheckResultFollowups;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Randomness;
import xyz.zlatanov.frakkintoasters.state.character.Character;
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
                measure(rows, failures, EffectKey.crisis(card, section), () -> crisis(card, section));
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
        return new Generated(new EffectTable(rows), failures);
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

    // The "Brig" check is a prisoner's: its target sits there before it.
    private void prepare(SkillCheckType type) {
        if (type == SkillCheckType.BRIG) {
            moveTo(Location.BRIG, LEE_APOLLO_ADAMA);
        }
    }

    private Followup check(SkillCheckType type, SkillCheckResult result) {
        if (type.isMission()) {
            game.missions().activate(Arrays.stream(MissionCard.values())
                    .filter(card -> card.skillCheckType() == type)
                    .findFirst()
                    .orElseThrow());
        }
        Arrays.stream(CrisisCard.values())
                .filter(card -> card.skillCheck() == type)
                .findFirst()
                .ifPresent(ops::playCrisisCard);
        game.startSkillCheck(type).targetPlayerNumber(CAG).result(result);
        return new SkillCheckResultFollowups(game).followup();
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
        values.put(Measure.BRIG, located(BRIG));
        values.put(Measure.SICKBAY, located(SICKBAY));
        values.put(Measure.EXECUTED, (int) game.removedComponents().items().stream()
                .filter(Character.class::isInstance)
                .count());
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
            case Followup.Single(var event) -> run(execute(event));
            case Followup.AllOf all -> all.followups().forEach(this::run);
            case Followup.OneOf oneOf -> run(first(oneOf));
        }
    }

    private Event answer(PlayerDecisionEvent<?> decision) {
        val answer = Answers.first(LegalAnswers.of(game, decision));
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
