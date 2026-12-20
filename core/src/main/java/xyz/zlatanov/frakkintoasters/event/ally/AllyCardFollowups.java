package xyz.zlatanov.frakkintoasters.event.ally;

import lombok.val;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.NoOpEvent;
import xyz.zlatanov.frakkintoasters.event.action.ViperActivationRoundEvent;
import xyz.zlatanov.frakkintoasters.event.board.DecreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.board.IncreaseJumpPreparationEvent;
import xyz.zlatanov.frakkintoasters.event.character.ForcedDiscards;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateCylonBasestarsEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.ActivateRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.crisis.OfferUnmannedViperActivationEvent;
import xyz.zlatanov.frakkintoasters.event.deck.LookAtTopCardEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.DealLoyaltyCardsEvent;
import xyz.zlatanov.frakkintoasters.event.loyalty.DealLoyaltyCardsEventProcessor;
import xyz.zlatanov.frakkintoasters.event.officials.MakeAdmiralEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakeAdmiralEventProcessor;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEvent;
import xyz.zlatanov.frakkintoasters.event.officials.MakePresidentEventProcessor;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsOfColorEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEvent;
import xyz.zlatanov.frakkintoasters.event.player.LaunchViperEventProcessor;
import xyz.zlatanov.frakkintoasters.event.player.MoveFromBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.MoveFromBrigEventProcessor;
import xyz.zlatanov.frakkintoasters.event.player.SendToBrigEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent;
import xyz.zlatanov.frakkintoasters.event.ship.DrawAndDestroyCivilianShipsEvent;
import xyz.zlatanov.frakkintoasters.event.ship.LaunchRaidersEvent;
import xyz.zlatanov.frakkintoasters.event.ship.PlaceShipsEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DiscardRandomTraumaEvent;
import xyz.zlatanov.frakkintoasters.event.trauma.DiscardTraumaEventProcessor;
import xyz.zlatanov.frakkintoasters.event.trauma.DrawTraumaEvent;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.RollSource;
import xyz.zlatanov.frakkintoasters.state.ally.AllyCard;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.board.LocationsArea;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.deck.DeckId;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.ship.Ship;
import xyz.zlatanov.frakkintoasters.state.ship.ShipType;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;
import xyz.zlatanov.frakkintoasters.state.view.GameView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.*;
import static xyz.zlatanov.frakkintoasters.event.player.DiscardKind.HAND;
import static xyz.zlatanov.frakkintoasters.event.player.SendToBrigEventProcessor.canBeSentToBrig;
import static xyz.zlatanov.frakkintoasters.event.ship.DamageVipersEvent.Area.UNMANNED_SPACE;
import static xyz.zlatanov.frakkintoasters.state.board.Resource.*;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.CRISIS;
import static xyz.zlatanov.frakkintoasters.state.deck.DeckId.DESTINATION;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.*;

/**
 * Builds the results of the Ally Cards (rule 8.3.6.1): the upper one for a benevolent token, the lower one for an
 * antagonistic token. "You" on a card is the player who encounters the ally, in his own turn; each result is
 * paraphrased in a comment. A "may" is a choice with a decline (choices.md).
 */
public class AllyCardFollowups {

    private final GameView game;
    private final int      you;

    public AllyCardFollowups(GameView game, int playerNumber) {
        this.game = game;
        this.you = playerNumber;
    }

    public Followup benevolent(AllyCard card) {
        return switch (card) {
            // look at the top 3 Quorum Cards, play one now, the others to the bottom
            case AARON_DORAL -> single(new ConsiderQuorumCardsEvent(you));
            // activate up to 4 unmanned vipers
            case AARON_KELLY -> all(Stream.generate(() -> new OfferUnmannedViperActivationEvent(you)).limit(4)
                    .toArray(Event[]::new));
            // look at the top Destination Card, then top or bottom
            case ALEX_CRASHDOWN_QUARTARARO -> lookAtTop(DESTINATION);
            // look at every civilian ship, move any of them to adjacent areas
            case ANASTASIA_DEE_DUALLA -> ArrangeCivilianShipsEventProcessor.civilianShips(game).isEmpty()
                    ? NONE : single(new ArrangeCivilianShipsEvent(you, List.of()));
            // +1 morale
            case BILLY_KEIKEYA, DANNA_BIERS -> single(gain(MORALE, 1));
            // destroy 2 raiders in one area
            case BRENDAN_HOT_DOG_COSTANZA, LEOBEN_CONOY -> clearArea(card);
            // discard a trauma token of your choice, then a random one
            case BROTHER_CAVIL -> allOf(DiscardTraumaEventProcessor.offer(game, you, 1),
                    single(new DiscardRandomTraumaEvent(you, 1)));
            // draw 3 Skill Cards of one color
            case CALLANDRA_CALLY_TYROL -> draw(ENGINEERING);
            case KARL_HELO_AGATHON -> draw(TACTICS);
            case LOUANNE_KAT_KATRAINE -> draw(PILOTING);
            case TORY_FOSTER -> draw(POLITICS);
            case WILLIAM_ADAMA -> draw(LEADERSHIP);
            // +1 on the jump preparation track
            case CAPRICA_SIX, FELIX_GAETA -> single(new IncreaseJumpPreparationEvent());
            // repair up to 2 Galactica locations, or up to 4 vipers
            case CHIEF_GALEN_TYROL -> chiefRepairs();
            // 3 damaged vipers back to the "Reserves"
            case DIANA_HARDBALL_SEELIX -> game.boards().galactica().damagedShips().isEmpty()
                    ? NONE : single(new RepairDamagedVipersEvent(you, 3));
            // discard 3 trauma tokens, then move anywhere
            case SHERMAN_COTTLE -> allOf(DiscardTraumaEventProcessor.offer(game, you, 3), moveAnywhere());
            // may give the President or Admiral title to any human
            case ELLEN_TIGH -> giveTitle();
            // may look at a random Loyalty Card of a player (Gaius Baltar), may execute another character who isn't a
            // revealed Cylon (Helena Cain, errata), may send another character to the "Brig" (Saul Tigh)
            case GAIUS_BALTAR, HELENA_CAIN, SAUL_TIGH -> pickAnotherPlayer(card);
            // one unmanned viper activates 4 times
            case KARA_STARBUCK_THRACE -> starbuck();
            // may lose 1 morale for 1 fuel or 1 food
            case KENDRA_SHAW -> trade(MORALE, FUEL, FOOD);
            // discard 2 trauma tokens
            case LAURA_ROSLIN -> DiscardTraumaEventProcessor.offer(game, you, 2);
            // each unmanned viper may destroy a raider in its area
            case LEE_APOLLO_ADAMA -> UnmannedVipersStrikeEventProcessor.canStrike(game)
                    ? one(new UnmannedVipersStrikeEvent(you), new NoOpEvent(you)) : NONE;
            // a civilian ship in space back into the pile
            case LOUIS_HOSHI -> returnCivilianShip();
            // +1 fuel
            case MARGARET_RACETRACK_EDMONDSON -> single(gain(FUEL, 1));
            // look at the top Crisis Card, then top or bottom
            case PRIESTESS_ELOSHA -> lookAtTop(CRISIS);
            // out of the "Brig" to any Galactica location (errata)
            case ROMO_LAMPKIN -> leaveBrig();
            // every centurion one space back
            case SAMUEL_T_ANDERS -> PushCenturionsBackEventProcessor.canPushBack(game)
                    ? single(new PushCenturionsBackEvent()) : NONE;
            // +1 food
            case SHARON_BOOMER_VALERII -> single(gain(FOOD, 1));
            // draw 2 Skill Cards of any colors, then move anywhere
            case SIMON_ONEILL -> allOf(anyColor(), anyColor(), moveAnywhere());
            // may lose 1 population for 1 of another resource
            case TOM_ZAREK -> trade(POPULATION, FUEL, FOOD, MORALE);
        };
    }

    public Followup antagonistic(AllyCard card) {
        return switch (card) {
            // Galactica is damaged
            case AARON_DORAL, AARON_KELLY, SHARON_BOOMER_VALERII -> damageGalactica(); // or Pegasus (rule 11.7.2)
            // roll: on 4 or less, -1 population or -1 morale
            case ALEX_CRASHDOWN_QUARTARARO, BRENDAN_HOT_DOG_COSTANZA, CALLANDRA_CALLY_TYROL, KARL_HELO_AGATHON ->
                    roll(card);
            // draw 2 trauma tokens
            case ANASTASIA_DEE_DUALLA, LAURA_ROSLIN, LEOBEN_CONOY, PRIESTESS_ELOSHA -> single(new DrawTraumaEvent(you, 2));
            // draw a trauma token, discard a random Skill Card
            case BILLY_KEIKEYA, MARGARET_RACETRACK_EDMONDSON ->
                    all(new DrawTraumaEvent(you, 1), ForcedDiscards.discardRandom(game, you, 1));
            // a basestar and 3 raiders in front of Galactica, a civilian ship behind it
            case BROTHER_CAVIL -> single(new PlaceShipsEvent(1, 3, 1, null));
            // discard 3 random Skill Cards, then take the top 2 Destiny cards
            case CAPRICA_SIX -> all(ForcedDiscards.discardRandom(game, you, 3), new TakeDestinyCardsEvent(you, 2));
            // you go to "Sickbay"
            case CHIEF_GALEN_TYROL, DIANA_HARDBALL_SEELIX -> single(new SendToSickbayEvent(you));
            // draw 2 trauma tokens or discard 3 Skill Cards
            case DANNA_BIERS, FELIX_GAETA -> one(new DrawTraumaEvent(you, 2), ForcedDiscards.discard(game, you, 3));
            // discard 3 Skill Cards, then move anywhere
            case SHERMAN_COTTLE -> allOf(single(ForcedDiscards.discard(game, you, 3)), moveAnywhere());
            // you go to the "Brig"
            case ELLEN_TIGH, SAUL_TIGH, TOM_ZAREK -> toTheBrig(you);
            // at 7 distance or less, a "You Are Not a Cylon" card into the Loyalty deck and you draw a Loyalty Card, which a
            // Cylon Leader disregards (rule 6.2.1.3)
            case GAIUS_BALTAR -> game.distanceTraveled() <= 7 && DealLoyaltyCardsEventProcessor.isHumanWithLoyalty(game.player(you))
                    ? all(new ShuffleNotACylonInEvent(), new DealLoyaltyCardsEvent(you, 1, false)) : NONE;
            // the Admiral goes to the "Brig"
            case HELENA_CAIN -> game.admiral() == null ? NONE : toTheBrig(game.playerNumber(game.admiral()));
            // the raiders activate
            case KARA_STARBUCK_THRACE -> single(new ActivateRaidersEvent());
            // a civilian ship is drawn and destroyed
            case KENDRA_SHAW -> single(new DrawAndDestroyCivilianShipsEvent(1));
            // the raiders launch
            case LEE_APOLLO_ADAMA -> single(new LaunchRaidersEvent());
            // discard 3 Skill Cards
            case LOUANNE_KAT_KATRAINE -> single(ForcedDiscards.discard(game, you, 3));
            // the basestars activate
            case LOUIS_HOSHI -> single(new ActivateCylonBasestarsEvent());
            // discard all your Skill Cards
            case ROMO_LAMPKIN -> single(ForcedDiscards.discard(game, you, HAND, 0));
            // 2 unmanned vipers in space of your choice are damaged
            case SAMUEL_T_ANDERS -> single(new DamageVipersEvent(2, UNMANNED_SPACE));
            // draw 2 trauma tokens, then move anywhere
            case SIMON_ONEILL -> allOf(single(new DrawTraumaEvent(you, 2)), moveAnywhere());
            // discard 2 random Skill Cards
            case TORY_FOSTER -> single(ForcedDiscards.discardRandom(game, you, 2));
            // -1 on the jump preparation track
            case WILLIAM_ADAMA -> single(new DecreaseJumpPreparationEvent());
        };
    }

    public static Followup rollResult(AllyCard card, int roll) {
        if (roll > 4) {
            return NONE;
        }
        return switch (card) {
            case ALEX_CRASHDOWN_QUARTARARO -> single(lose(POPULATION, 1));
            case BRENDAN_HOT_DOG_COSTANZA, CALLANDRA_CALLY_TYROL, KARL_HELO_AGATHON -> single(lose(MORALE, 1));
            default -> throw new FrakCallTheAdmiralException(card + " rolls no die");
        };
    }

    private static Followup roll(AllyCard card) {
        return rollDie(rollFor(card), new ResolveAllyRollEvent(card));
    }

    public static RollFor rollFor(AllyCard card) {
        return RollFor.of(rollSource(card), roll -> rollResult(card, roll));
    }

    private static RollSource rollSource(AllyCard card) {
        return switch (card) {
            case ALEX_CRASHDOWN_QUARTARARO -> RollSource.ALEX_CRASHDOWN_QUARTARARO;
            case BRENDAN_HOT_DOG_COSTANZA -> RollSource.BRENDAN_HOT_DOG_COSTANZA;
            case CALLANDRA_CALLY_TYROL -> RollSource.CALLANDRA_CALLY_TYROL;
            case KARL_HELO_AGATHON -> RollSource.KARL_HELO_AGATHON;
            default -> throw new FrakCallTheAdmiralException(card + " rolls no die");
        };
    }

    private Followup draw(SkillCardColor color) {
        return single(new DrawSkillCardsOfColorEvent(you, color, 3));
    }

    // One card of a color of his choice: twice for 2 cards of any colors.
    private Followup anyColor() {
        return one(Arrays.stream(SkillCardColor.values())
                .map(color -> new DrawSkillCardsOfColorEvent(you, color, 1))
                .toArray(Event[]::new));
    }

    private Followup lookAtTop(DeckId deck) {
        return game.decks().deck(deck).isEmpty() ? NONE : single(new LookAtTopCardEvent(you, deck));
    }

    private Followup moveAnywhere() {
        return single(new OfferMoveAnywhereEvent(you));
    }

    private Followup toTheBrig(int playerNumber) {
        return canBeSentToBrig(game, playerNumber) ? single(new SendToBrigEvent(playerNumber)) : NONE;
    }

    // The resource he gives up, then the one he gets.
    private Followup trade(Resource given, Resource... gained) {
        val options = new ArrayList<Followup>();
        for (val resource : gained) {
            options.add(all(lose(given, 1), gain(resource, 1)));
        }
        options.add(single(new NoOpEvent(you)));
        return one(options.toArray(Followup[]::new));
    }

    private Followup clearArea(AllyCard card) {
        val options = LocationsArea.GALACTICA_SPACE.locations().stream()
                .filter(area -> !DestroyShipsInAreaEventProcessor.targets(game, card, area).isEmpty())
                .map(area -> new DestroyShipsInAreaEvent(you, card, area))
                .toArray(Event[]::new);
        return options.length == 0 ? NONE : one(options);
    }

    private Followup pickAnotherPlayer(AllyCard card) {
        val options = new ArrayList<Event>(playersFrom(game, you).stream()
                .filter(p -> AllyTargetEventProcessor.isTarget(game, you, card, p.number()))
                .map(p -> new AllyTargetEvent(you, card, p.number()))
                .toList());
        if (options.isEmpty()) {
            return NONE;
        }
        options.add(new NoOpEvent(you));
        return one(options.toArray(Event[]::new));
    }

    private Followup giveTitle() {
        val options = new ArrayList<Event>();
        for (val p : playersFrom(game, you)) {
            val character = p.character();
            if (character == null || !p.isHuman()) {
                continue;
            }
            if (game.president() != character && MakePresidentEventProcessor.canBecomePresident(game, character)) {
                options.add(new MakePresidentEvent(character));
            }
            if (game.admiral() != character && MakeAdmiralEventProcessor.canBecomeAdmiral(game, character)) {
                options.add(new MakeAdmiralEvent(character));
            }
        }
        options.add(new NoOpEvent(you));
        return one(options.toArray(Event[]::new));
    }

    // An unmanned viper in space, or one the first activation launches from the "Reserves" (rule 11.1.1): the lowest
    // id of its kind, as GalacticaOps takes it, which the round then activates 3 more times.
    private Followup starbuck() {
        val galactica = game.boards().galactica();
        val options = new ArrayList<Followup>();
        UnmannedVipersStrikeEventProcessor.unmannedVipersInSpace(game)
                .forEach(viper -> options.add(single(new ViperActivationRoundEvent(you, ((Ship) viper).id(), 4, false))));
        for (val type : List.of(ShipType.VIPER, ShipType.VIPER_MARK_VII, ShipType.ASSAULT_RAPTOR)) {
            galactica.reserves().stream()
                    .filter(ship -> ship.getClass() == type.shipClass())
                    .map(Ship::id)
                    .min(Integer::compare)
                    .ifPresent(id -> LocationsArea.GALACTICA_SPACE.locations().stream()
                            .filter(area -> LaunchViperEventProcessor.canLaunchFromReserves(game, type, area))
                            .forEach(area -> options.add(all(new LaunchViperEvent(you, type, area),
                                    new ViperActivationRoundEvent(you, id, 3, false)))));
        }
        return options.isEmpty() ? NONE : one(options.toArray(Followup[]::new));
    }

    private Followup chiefRepairs() {
        val damaged = game.boards().galactica().damagedLocations().stream()
                .filter(LocationsArea.GALACTICA.locations()::contains)
                .sorted()
                .toList();
        val options = new ArrayList<Event>();
        for (int i = 0; i < damaged.size(); i++) {
            options.add(new RepairLocationsEvent(you, List.of(damaged.get(i))));
            for (int j = i + 1; j < damaged.size(); j++) {
                options.add(new RepairLocationsEvent(you, List.of(damaged.get(i), damaged.get(j))));
            }
        }
        if (!game.boards().galactica().damagedShips().isEmpty()) {
            options.add(new RepairDamagedVipersEvent(you, 4));
        }
        if (options.isEmpty()) {
            return NONE;
        }
        options.add(new NoOpEvent(you)); // "up to"
        return one(options.toArray(Event[]::new));
    }

    private Followup returnCivilianShip() {
        if (ArrangeCivilianShipsEventProcessor.civilianShips(game).isEmpty()) {
            return NONE;
        }
        return one(ArrangeCivilianShipsEventProcessor.civilianShips(game).stream()
                .map(ship -> new ReturnCivilianShipEvent(you, ship.id()))
                .toArray(Event[]::new));
    }

    // He stands in the "Brig", where Romo Lampkin's token is; a revealed Cylon never encounters.
    private Followup leaveBrig() {
        val inBrig = game.locate(game.player(you).character()).filter(Location.BRIG::equals).isPresent();
        if (!inBrig) {
            return NONE;
        }
        val options = new ArrayList<Event>(LocationsArea.GALACTICA.locations().stream()
                .filter(location -> MoveFromBrigEventProcessor.isOnItsBoard(Location.BRIG, location))
                .filter(game::inPlay)
                .map(location -> new MoveFromBrigEvent(you, location))
                .toList());
        options.add(new NoOpEvent(you));
        return one(options.toArray(Event[]::new));
    }
}
