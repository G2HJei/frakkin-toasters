package xyz.zlatanov.frakkintoasters;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import xyz.zlatanov.frakkintoasters.event.interrupt.RollDieEventProcessor;
import xyz.zlatanov.frakkintoasters.operation.GameOps;
import xyz.zlatanov.frakkintoasters.state.Game;
import xyz.zlatanov.frakkintoasters.state.Mutates;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.type;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.name;
import static com.tngtech.archunit.core.domain.properties.HasOwner.Predicates.With.owner;
import static com.tngtech.archunit.core.domain.properties.CanBeAnnotated.Predicates.annotatedWith;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Keeps the journal complete: replay only works if every state change is a recorded fact. Ops record facts, and only
 * the fact applier changes components. Tests are not analyzed, they set up state directly.
 */
@AnalyzeClasses(packages = "xyz.zlatanov.frakkintoasters",
        importOptions = {ImportOption.DoNotIncludeTests.class, ArchitectureTest.DoNotIncludeTestFixtures.class})
class ArchitectureTest {

    // The test fixtures set up state for tests, like the tests themselves.
    static class DoNotIncludeTestFixtures implements ImportOption {
        @Override
        public boolean includes(com.tngtech.archunit.core.importer.Location location) {
            return !location.contains("/testFixtures/") && !location.contains("-test-fixtures");
        }
    }

    @ArchTest
    static final ArchRule onlyTheFactApplierAndTheStateItselfCallMutators =
            noClasses().that().resideOutsideOfPackages("..journal..", "..state..")
                    .should().callMethodWhere(target(annotatedWith(Mutates.class)))
                    .because("state changes have to be recorded as facts: ops record a fact, FactApplier changes the state");

    @ArchTest
    static final ArchRule eventProcessorsDoNotCallMutators =
            noClasses().that().resideInAPackage("..event..")
                    .should().callMethodWhere(target(annotatedWith(Mutates.class)))
                    .because("processors read through GameView and write only through game ops");

    @ArchTest
    static final ArchRule opsDoNotCallMutators =
            noClasses().that().resideInAPackage("..operation..")
                    .should().callMethodWhere(target(annotatedWith(Mutates.class)))
                    .because("ops compute a fact and record it, instead of changing the state themselves");

    @ArchTest
    static final ArchRule stateDoesNotDependOnOpsEventsOrTheEngine =
            noClasses().that().resideInAPackage("..state..")
                    .should().dependOnClassesThat().resideInAnyPackage("..operation..", "..event..", "..engine..")
                    .because("state is the bottom layer");

    @ArchTest
    static final ArchRule onlyRollDieEventProcessorRollsTheDie =
            noClasses().that().doNotHaveFullyQualifiedName(RollDieEventProcessor.class.getName())
                    .should().callMethodWhere(target(name("rollDie")).and(target(owner(assignableTo(GameOps.class)))))
                    .because("a die roll goes through FollowupUtils.rollDie, so the interrupt windows around it open");

    @ArchTest
    static final ArchRule projectionsDoNotDependOnTheOps =
            noClasses().that().resideInAPackage("..projection..")
                    .should().dependOnClassesThat().resideInAPackage("..operation..")
                    .because("a projection reads the game through the views and the journal, it never changes it");

    @ArchTest
    static final ArchRule nothingInCoreButTheBotsDependsOnTheProjections =
            noClasses().that().resideOutsideOfPackages("..projection..", "..bot..")
                    .should().dependOnClassesThat().resideInAPackage("..projection..")
                    .because("the projections are what the game shows to its viewers, the game doesn't need them");

    @ArchTest
    static final ArchRule theGameDoesNotDependOnItsBots =
            noClasses().that().resideOutsideOfPackage("..bot..")
                    .should().dependOnClassesThat().resideInAPackage("..bot..")
                    .because("a bot is a client of the game, like a player at the table");

    // Bots plan, decision 2: a bot reads its seat's projection and log, the answers, the events it returns and the
    // values in them, so it never sees a hidden card.
    @ArchTest
    static final ArchRule botsReadOnlyWhatTheirSeatSees =
            noClasses().that().resideInAPackage("..bot..")
                    .should().dependOnClassesThat(resideInAnyPackage("..state.view..", "..operation..")
                            .or(assignableTo(EventProcessor.class))
                            .or(type(Game.class))
                            .or(resideInAPackage("..engine..")
                                    .and(not(resideInAnyPackage("..engine.answer..", "..engine.journal.fact..")))))
                    .because("a bot is fair by construction: it knows what its seat's projection shows, nothing more");

    @ArchTest
    static final ArchRule eventsDoNotDependOnTheEngine =
            noClasses().that().resideInAPackage("..event..")
                    .should().dependOnClassesThat().resideInAPackage("..engine..")
                    .because("processors read through GameView and write only through game ops, they never see the journal");
}
