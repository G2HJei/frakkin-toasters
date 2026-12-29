package xyz.zlatanov.frakkintoasters.projection;

import xyz.zlatanov.frakkintoasters.engine.PendingInput;
import xyz.zlatanov.frakkintoasters.engine.answer.LegalAnswers;
import xyz.zlatanov.frakkintoasters.engine.journal.JournalEntry.ScopeOpened;
import xyz.zlatanov.frakkintoasters.engine.pass.CardsAhead;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint;
import xyz.zlatanov.frakkintoasters.state.GameOptions;
import xyz.zlatanov.frakkintoasters.state.GameStep;
import xyz.zlatanov.frakkintoasters.state.RollKind;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.state.Team;
import xyz.zlatanov.frakkintoasters.state.board.Allegiance;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.NewCapricaStep;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.card.DestinationCard;
import xyz.zlatanov.frakkintoasters.state.card.LoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.card.MutinyCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionCard;
import xyz.zlatanov.frakkintoasters.state.card.MissionOutcome;
import xyz.zlatanov.frakkintoasters.state.card.ObjectiveCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCard;
import xyz.zlatanov.frakkintoasters.state.card.QuorumCardInPlay;
import xyz.zlatanov.frakkintoasters.state.card.SeenLoyaltyCard;
import xyz.zlatanov.frakkintoasters.state.character.Character;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.crisis.CrisisCard;
import xyz.zlatanov.frakkintoasters.state.crisis.SuperCrisisCard;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsCard;
import xyz.zlatanov.frakkintoasters.state.crossroads.CrossroadsStep;
import xyz.zlatanov.frakkintoasters.state.damage.BasestarDamage;
import xyz.zlatanov.frakkintoasters.state.damage.GalacticaDamage;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.interrupt.UsedRollAbility;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckResult;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType;
import xyz.zlatanov.frakkintoasters.state.track.BoardingParty;
import xyz.zlatanov.frakkintoasters.state.track.JumpPreparation;
import xyz.zlatanov.frakkintoasters.state.track.Pursuit;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.ally.AllyEncounter;
import xyz.zlatanov.frakkintoasters.state.trauma.TraumaToken;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntFunction;

/**
 * What is hidden shows only to who may know it, see {@link GameProjector}: a hidden card is a count, its back doesn't
 * show even the color of a Skill Card, and a field that holds cards is {@code null} for a viewer who may not see them.
 */
public record GameProjection(
        Viewer viewer,
        ObjectiveCard objective,
        GameOptions options,
        List<Character> playerBans,
        TurnProjection turn,
        List<PlayerProjection> players,
        Titles titles,
        GalacticaProjection galactica,
        PegasusProjection pegasus,
        CylonFleetProjection cylonFleet,
        RebelBasestarProjection rebelBasestar,
        List<LocationProjection> demetrius,
        MissionsProjection missions,
        IonianNebulaProjection ionianNebula,
        NewCapricaProjection newCaprica,
        CylonSupply cylonSupply,
        List<DeckProjection> decks,
        HiddenCards<QuorumCard> presidentHand,
        List<QuorumCardInPlay> quorumCardsInPlay,
        SkillCheckProjection skillCheck,
        int nukes,
        List<SkillCheckType> crisisCardsInPlay,
        List<DestinationCard> destinations,
        int distanceTraveled,
        List<Character> removedCharacters,
        List<ShipProjection> destroyedShips,
        List<GalacticaDamage> removedDamage,
        InputProjection input,
        PicksAtOnce picks,
        List<AnytimeAnswers> anytime,
        CardsAheadAnswers cardsAhead,
        Outcome outcome) {

    public static GameProjection of(GameView game, Optional<PendingInput> pendingInput, Viewer viewer) {
        return of(game, pendingInput, Optional.empty(), viewer);
    }

    public static GameProjection of(GameView game, Optional<PendingInput> pendingInput, Optional<ScopeOpened> asking,
                                    Viewer viewer) {
        return of(game, pendingInput, asking, viewer, seat -> Optional.empty());
    }

    /**
     * @param cardsAhead each seat's {@code GameEngine.cardsAhead}
     */
    public static GameProjection of(GameView game, Optional<PendingInput> pendingInput, Optional<ScopeOpened> asking,
                                    Viewer viewer, IntFunction<Optional<CardsAhead>> cardsAhead) {
        return new GameProjector(game, pendingInput, asking, viewer, cardsAhead).project();
    }

    /**
     * The game without what the viewer is asked or may do: a closed one, and one the engine has already played past.
     */
    public static GameProjection withoutOffers(GameView game, Viewer viewer) {
        return new GameProjector(game, Optional.empty(), Optional.empty(), viewer, seat -> Optional.empty())
                .projectWithoutOffers();
    }

    /**
     * @param interruptWindow {@code null} for a viewer who may not know of it: it opens only when someone holds a card
     *                        for it
     * @param allyEncounter   the ally the current player encountered this turn, which the turn panel shows (Ionian Nebula)
     */
    public record TurnProjection(int number,
                                 GameStep step,
                                 int currentPlayer,
                                 int actingPlayer,
                                 List<CrisisCard> crisisCards,
                                 boolean endedEarly,
                                 boolean returnsToCrisisStep,
                                 DieRollProjection dieRoll,
                                 InterruptWindow interruptWindow,
                                 List<PlayedInterruptCard> windowCards,
                                 List<UsedRollAbility> windowAbilities,
                                 List<PlayedInterruptCard> resolvedInterruptCards,
                                 Map<Location, Integer> raidersToMiss,
                                 Map<Resource, Integer> lossReductions,
                                 AllyEncounter allyEncounter) {
    }

    /**
     * @param fixed        "Longshot" chose the result, which nothing modifies
     * @param source       what rolls the die, null where the kind says it
     * @param steps        the lowest result of each outcome after the first, null where any result may count
     * @param outcome      the number of steps the result reached: 0 is the lowest outcome, e.g. a miss
     * @param changedByOne whether adding or subtracting 1 ("Calculations") changes the outcome, null where unknown
     */
    public record DieRollProjection(Integer value, List<SkillCardType> cards, int modifier, Integer result,
                                    List<CharacterAbility> abilities, boolean fixed, RollKind kind, RollSource source,
                                    List<Integer> steps,
                                    Integer outcome, Boolean changedByOne) {
    }

    /**
     * @param eliminatedCharacter the last one an eliminated player played, who has no {@code character} any more; null
     *                            for a player in the game
     */
    public record PlayerProjection(int number,
                                   Character character,
                                   Location location,
                                   SkillHand skillCards,
                                   HiddenCards<LoyaltyCard> loyaltyCards,
                                   HiddenCards<MotiveCard> motiveCards,
                                   HiddenCards<MutinyCard> mutinyCards,
                                   HiddenCards<SuperCrisisCard> superCrisisCards,
                                   HiddenCards<QuorumCard> quorumCards,
                                   HiddenCards<TraumaToken> trauma,
                                   int miracleTokens,
                                   boolean infiltrating,
                                   Boolean human,
                                   boolean revealedCylon,
                                   boolean eliminated,
                                   Character eliminatedCharacter,
                                   boolean mutineer,
                                   int turns,
                                   int handLimit,
                                   List<SeenLoyaltyCard> seenLoyaltyCards,
                                   List<Integer> knownCivilianShips) {
    }

    /**
     * The others see only how many there are.
     */
    public record SkillHand(int count, List<SkillCard> cards) {
    }

    public record HiddenCards<T>(int count, List<T> revealed, List<T> cards) {
    }

    /**
     * The Ionian Nebula's parts, null under the other objectives.
     *
     * @param traumaPool     how many tokens the pool holds, not of which kind: it is face down and mixed
     * @param locationTrauma the locations that hold a trauma token, face down
     * @param allies         the allies on the board, in the order they were placed
     * @param alliesOut      the allies out of the game, face up: encountered, lost with their location, or skipped
     * @param crossroads     null until the Crossroads phase begins
     */
    public record IonianNebulaProjection(int traumaPool, List<LocationTrauma> locationTrauma, List<AllyProjection> allies,
                                         List<AllyCard> alliesOut, CrossroadsProjection crossroads) {
    }

    /**
     * The Crossroads phase (rule 15), kept after it.
     *
     * @param humanLeaders the Cylon Leaders judged as humans in the phase, the others as Cylons (rule 15.3.2)
     */
    public record CrossroadsProjection(CrossroadsStep step, List<Integer> humanLeaders, List<Integer> cylonLeaders,
                                       List<CrossroadsSeat> seats) {
    }

    /**
     * One player's part in the phase, by the players' order from the current one.
     *
     * @param card        null for a viewer who may not see it: only its player may, until it is revealed
     * @param playedToken whether he played a token; one who didn't picks his result at the reveal
     * @param token       null for a viewer who may not see it: only its player may, until it is revealed
     * @param result      the result he resolves, BENEVOLENT for the upper one; null before it
     * @param shown       the tokens he showed in the Trial (step 2)
     * @param discarded   the tokens he discarded in the Trial (steps 2 and 3)
     */
    public record CrossroadsSeat(int playerNumber, boolean hasCard, CrossroadsCard card, boolean playedToken,
                                 TraumaToken token, boolean revealed, TraumaToken result, List<TraumaToken> shown,
                                 List<TraumaToken> discarded) {
    }

    /**
     * @param hasToken whether a trauma token lies on it: none when the pool was empty
     * @param token    null for a viewer who may not see it: only the player who placed it may, nobody for a pool token
     * @param placedBy the player who placed the token, null for a pool token
     */
    public record AllyProjection(AllyCard card, Location location, boolean hasToken, TraumaToken token, Integer placedBy) {
    }

    /**
     * @param token null for a viewer who may not see it: nobody may, until a player takes it
     */
    public record LocationTrauma(Location location, TraumaToken token) {
    }

    public record Titles(Character president, Character admiral, Character cag) {
    }

    public record GalacticaProjection(int fuel,
                                      int food,
                                      int morale,
                                      int population,
                                      JumpPreparation jumpPreparation,
                                      boolean colonialOneDestroyed,
                                      List<LocationProjection> locations,
                                      List<ShipProjection> ships,
                                      List<ShipProjection> reserves,
                                      List<ShipProjection> damagedVipers,
                                      List<CenturionProjection> boardingParty) {
    }

    // engineRoomActivated: the "Engine Room" waits for this turn's next Crisis Card (TurnView.engineRoomActivated)
    public record PegasusProjection(boolean engineRoomActivated, boolean destroyed, List<LocationProjection> locations) {
    }

    // Null until the Rebel Basestar is in play (rule 9.10).
    public record RebelBasestarProjection(Allegiance allegiance, List<LocationProjection> locations) {
    }

    /**
     * The New Caprica objective's parts, null under the other objectives.
     *
     * @param step                     null until the New Caprica phase begins (rule 14.2)
     * @param locations                the board's locations, none until the phase
     * @param occupationForces         the locations of their track with how many stand there, 0 too, in its order, none
     *                                 until the phase
     * @param occupationForcesInSupply the tokens off the board
     */
    public record NewCapricaProjection(NewCapricaStep step, List<LocationProjection> locations,
                                       List<OccupationForces> occupationForces, int occupationForcesInSupply,
                                       CivilianShipStack lockedShips, CivilianShipStack preparedShips) {
    }

    public record OccupationForces(Location location, int count) {
    }

    /**
     * A stack of civilian ships on the New Caprica board, face down.
     *
     * @param known the ships the viewer looked at, by id: where they lie now may be another Cylon's secret
     * @param ships top first, {@code null} but for a viewer who sees everything
     */
    public record CivilianShipStack(int size, List<ShipProjection> known, List<ShipProjection> ships) {
    }

    /**
     * The Mission Cards out of their deck, all face up but the draw pile (null without Earth): the card on "Active
     * Mission" with its side and its outcome (null while its check runs), the ones reached next to the Objective Card,
     * and the discard pile. The deck's size is among the decks.
     */
    public record MissionsProjection(MissionCard active, boolean activeFaceDown, MissionOutcome outcome,
                                     List<MissionCard> reached, List<MissionCard> discards) {
    }

    public record CylonFleetProjection(Pursuit pursuit, List<LocationProjection> locations, List<ShipProjection> ships) {
    }

    public record LocationProjection(Location location, boolean damaged, List<Character> characters) {
    }

    /**
     * @param cargo {@code null} for a viewer who didn't look
     */
    public record ShipProjection(int id, ShipType type, Location location, Character pilot, List<BasestarDamage> damage,
                                 Cargo cargo) {
    }

    public record Cargo(int fuel, int morale, int population) {
    }

    public record CenturionProjection(int id, BoardingParty position) {
    }

    /**
     * @param ships the basestars, raiders and heavy raiders in the supply: a ship that went back to it is still named
     *              by its type
     */
    public record CylonSupply(List<ShipProjection> ships, int centurions) {
    }

    /**
     * @param discarded   whether the discard pile holds a card: its top card is open information
     * @param discardSize the cards in the discard pile, {@code null} but for a viewer who sees everything: "players are
     *                    not allowed to count the number of cards in it" (FAQ)
     * @param discardTop  the top card of the discard pile, {@code null} while it is empty and for a viewer who may not
     *                    see it. The cards under it show to no one
     * @param drawPile    the draw pile top first, only to a sandbox
     */
    public record DeckProjection(DeckId deck, int size, boolean discarded, Integer discardSize, Object discardTop,
                                 List<?> drawPile) {
    }

    /**
     * @param colors        the colors the card prints, whose cards count positive
     * @param partialPass   the strength that partially passes, {@code null} when there is none
     * @param failPreventedFrom   Iron Will: the strength from which the fail effect isn't triggered
     * @param moraleLostAtOrBelow Iron Will: the strength at or under which the fleet loses 1 morale
     * @param miracleFrom   "A Second Chance": the strength from which the current player gains a miracle token, once
     *                      the cards played before the check are revealed
     * @param investigated  "Investigative Committee": the cards are played into the check face up
     * @param cards         the cards put in face down, until the shuffle divides them; the ones put in face up are in
     *                      {@code shownCards}
     * @param effects      what changes how the cards count, those of the cards played before the check once they are
     *                      revealed
     * @param strength      the strength of the matching and non-matching piles as the total counts it, from the shuffle
     *                      on while the abilities may still change it, then the total; before the shuffle what the
     *                      cards put in face up add up to, {@code null} while there are none
     * @param standing      the result the strength gets against the difficulty as they stand, then the result;
     *                      {@code null} while the strength is
     * @param totalStrength {@code null} until the strength is totaled
     */
    public record SkillCheckProjection(SkillCheckType type,
                                       List<SkillCardColor> colors,
                                       Integer targetPlayer,
                                       int difficulty,
                                       Integer partialPass,
                                       Integer failPreventedFrom,
                                       Integer moraleLostAtOrBelow,
                                       Integer miracleFrom,
                                       List<PlayedBefore> playedBefore,
                                       boolean playedBeforeRevealed,
                                       boolean investigated,
                                       List<ShownCards> shownCards,
                                       SkillHand cards,
                                       List<SkillCard> matchingPile,
                                       List<SkillCard> nonMatchingPile,
                                       List<SkillCardType> resolvedAbilities,
                                       boolean emergencyDeclared,
                                       boolean politicsCountPositive,
                                       SkillCardColor zeroStrengthColor,
                                       List<SkillCheckEffect> effects,
                                       Integer strength,
                                       SkillCheckResult standing,
                                       Integer totalStrength,
                                       SkillCheckResult result,
                                       boolean passResultReplaced,
                                       boolean failResultPrevented) {
    }

    /**
     * What changes how a skill check's cards count, for the table to name: a card played before it or an ability.
     */
    public enum SkillCheckEffect {
        ENGINEERING_COUNTS_POSITIVE,
        TREACHERY_COUNTS_POSITIVE,
        RECKLESS,
        NO_SKILL_CHECK_ABILITIES,
        ONE_STRENGTH_COUNTS_POSITIVE,
        ZERO_STRENGTH_ADDS_ONE,
        ENGINEERING_DOUBLED,
    }

    public record PlayedBefore(int player, SkillHand cards) {
    }

    // "Investigative Committee": the cards a player put into the check, face up for everyone.
    public record ShownCards(int player, List<SkillCard> cards) {
    }

    /**
     * What the game waits for, as one viewer may know it (backend decision 6).
     */
    public sealed interface InputProjection {
    }

    /**
     * @param passToggles the auto-pass toggles that would pass this for the player (AutoPass in the engine): of each card
     *                    or ability it offers, the toggles that skip it, the most specific first; none when it is no
     *                    offer the toggles can pass
     * @param pass        the answer the toggles would send, {@code null} where they pass nothing
     */
    public record Decide(int player, Class<? extends Event> action, List<EventConstraint> constraints,
                         LegalAnswers answers, Topic topic, List<List<String>> passToggles, Event pass)
            implements InputProjection {
    }

    /**
     * @param answers     so the table can show what the option leads to before it is picked
     * @param passToggles as a decision's
     * @param passOption  the option the toggles would choose, {@code null} where they pass nothing
     */
    public record Choose(int player, List<Followup> options, List<OptionAnswers> answers, Topic topic,
                         List<List<String>> passToggles, Integer passOption) implements InputProjection {
    }

    public record OptionAnswers(int option, LegalAnswers answers) {
    }

    /**
     * @param players one, or those left of several who decide at once in the open
     * @param action  the decision they are asked, {@code null} for a choice
     * @param offers  what a choice offers him to use, as far as everyone may know it: nothing of its other options
     */
    public record WaitingFor(List<Integer> players, Class<? extends Event> action, List<PublicOffer> offers, Topic topic)
            implements InputProjection {
    }

    /**
     * What several players pick at once in the open, the same for every viewer: the Skill Cards they draw or discard.
     *
     * @param action  the decision each of them is asked
     * @param players in turn order from the current player, those who picked and those the game still waits for
     */
    public record PicksAtOnce(Class<? extends Event> action, List<PlayerPick> players) {
    }

    /**
     * @param draws    the color of each Skill Card he draws, none when he may draw and doesn't, {@code null} until he
     *                 picked and where they discard
     * @param discards the Skill Cards he discards, {@code null} until he picked and where they draw
     */
    public record PlayerPick(int player, boolean picked, List<SkillCardColor> draws, List<SkillCard> discards) {
    }

    /**
     * A character ability or a Quorum Card held in play that a choice offers: the sheet, its miracle tokens and the card
     * lie open on the table, so naming it tells nothing the chooser hides.
     *
     * @param event    the event that uses it, which names it ({@code @Source})
     * @param optional whether he may choose without using it
     */
    public record PublicOffer(Class<? extends Event> event, boolean optional) {
    }

    public record AnytimeAnswers(int player, LegalAnswers answers) {
    }

    /**
     * The cards the player may choose now to put into the skill check under way once he is asked, while the players
     * before him decide ({@code GameEngine.chooseCardsAhead}).
     *
     * @param answers the answers of his decision as the game stands
     * @param cards   the cards the engine puts in for him, none until he chose some
     */
    public record CardsAheadAnswers(int player, LegalAnswers answers, List<SkillCard> cards) {
    }

    /**
     * What an input is about: the event that queued it, e.g. the Crisis Card whose section is chosen, as the log shows its
     * scope. {@code null} on the input when no event queued it, or when the log hides that event's scope from the
     * viewer (a {@code SecretEvent} of another player).
     *
     * @param details the event, {@code null} when its cards aren't public ({@code Disclosure.isPublic})
     */
    public record Topic(Class<? extends Event> event, Event details) {
    }

    /**
     * Someone answers a secret input: nobody else may know who.
     *
     * @param topic what he is asked about, e.g. the interrupt window: one event queues the question of every player it
     *              asks, so it names none of them
     */
    public record Waiting(Topic topic) implements InputProjection {
    }

    public record Outcome(Team winner, List<Integer> winners) {
    }
}
