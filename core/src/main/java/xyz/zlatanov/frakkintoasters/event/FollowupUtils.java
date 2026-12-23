package xyz.zlatanov.frakkintoasters.event;

import lombok.NoArgsConstructor;
import lombok.val;
import xyz.zlatanov.frakkintoasters.event.character.MysteriousIntuitionEventProcessor;
import xyz.zlatanov.frakkintoasters.event.ship.DamageBattlestarEvent;
import xyz.zlatanov.frakkintoasters.event.board.GainResourceEvent;
import xyz.zlatanov.frakkintoasters.event.board.LoseResourceEvent;
import xyz.zlatanov.frakkintoasters.event.character.CylonHatredEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.FastLearnerEventProcessor;
import xyz.zlatanov.frakkintoasters.event.character.FriendsInLowPlacesEventProcessor;
import xyz.zlatanov.frakkintoasters.event.interrupt.OpenInterruptWindowEvent;
import xyz.zlatanov.frakkintoasters.event.interrupt.RollDieEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.SimultaneousDecisionsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DiscardSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsOfColorEvent;
import xyz.zlatanov.frakkintoasters.event.player.PlaceCivilianShipEvent;
import xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.MakeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PlayCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.RevealCardsBeforeSkillCheckEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.UseArbitratorEventProcessor;
import xyz.zlatanov.frakkintoasters.event.skillcheck.ability.*;
import xyz.zlatanov.frakkintoasters.state.RollFor;
import xyz.zlatanov.frakkintoasters.state.board.Resource;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeDieRoll;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeSkillCheckMade;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.event.Followup.*;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.discardExactly;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor.TREACHERY;
import static xyz.zlatanov.frakkintoasters.event.player.SendToSickbayEventProcessor.canBeChosenForSickbay;

@NoArgsConstructor(access = PRIVATE)
public class FollowupUtils {

    public static Followup allOf(Followup... followups) {
        return all(Arrays.stream(followups)
                .filter(followup -> !NONE.equals(followup))
                .toArray(Followup[]::new));
    }

    public static Event lose(Resource resource, int amount) {
        return new LoseResourceEvent(resource, amount);
    }

    public static Event gain(Resource resource, int amount) {
        return new GainResourceEvent(resource, amount);
    }

    /**
     * @return every player in the game, clockwise from the given seat, which an eliminated player may hold (rule
     * 15.4.1.1). The current player token passes to the left (rule 8.1), so clockwise is the order of the player numbers
     */
    public static List<PlayerView> playersFrom(GameView game, int firstPlayerNumber) {
        val count = game.allPlayers().size();
        return IntStream.range(0, count)
                .<PlayerView>mapToObj(i -> game.player((firstPlayerNumber - 1 + i) % count + 1))
                .filter(player -> !player.eliminated())
                .toList();
    }

    /**
     * @param roller  who rolls the die (choices.md), which "Hotshot" and the log's portrait go by: whoever plays the
     *                card or activates the location or the viper, the Admiral for a destination, and the current player
     *                for a Crisis Card, an ally and the Cylon ships ({@link GameView#decidingPlayerNumber()})
     * @param rollFor what the roll decides and why it is rolled, which the table says and the bots weigh
     */
    public static Followup rollDie(int roller, RollFor rollFor, Event result) {
        return rollDie(new BeforeDieRoll(rollFor, roller), new AfterDieRoll(), result);
    }

    public static Followup rollDie(InterruptWindow before, InterruptWindow after, Event result) {
        return all(new OpenInterruptWindowEvent(before), new RollDieEvent(), new OpenInterruptWindowEvent(after), result);
    }

    /**
     * @return Galactica's damage, or the current player draws a Pegasus damage token instead while Pegasus is in play
     * (rule 11.7.2)
     */
    public static Followup damageGalactica() {
        return single(new DamageBattlestarEvent());
    }

    public static Event discard(int playerNumber, int count) {
        return new PlayerDecisionEvent<>(playerNumber, DiscardSkillCardsEvent.class, discardExactly(count));
    }

    public static Event treachery(int playerNumber, int count) {
        return new DrawSkillCardsOfColorEvent(playerNumber, TREACHERY, count);
    }

    /**
     * @return the decisions asked at once, or in their order when they ask one player, as one player answers his own
     * decisions in their order anyway
     */
    public static Followup simultaneous(List<PlayerDecisionEvent<?>> decisions) {
        val players = decisions.stream().map(PlayerDecisionEvent::playerNumber).distinct().count();
        return players < 2
                ? all(decisions.toArray(Event[]::new))
                : single(new SimultaneousDecisionsEvent(decisions));
    }

    public static Followup optional(int playerNumber, Event decision) {
        return one(decision, new NoOpEvent(playerNumber));
    }

    /**
     * @return a discard that a Crisis Card or a skill check forces on the player. "A Cylon player may always ignore the
     * negative effects" (rule 6.1.2.1), and "may choose to apply any negative effect he desires, for whatever reason"
     * (Corey Konieczka in the BoardGameGeek FAQ), so he is asked while he has a card
     */
    public static Followup ignorableDiscard(GameView game, int playerNumber, Event discard) {
        val player = game.player(playerNumber);
        if (player.isHuman()) {
            return single(discard);
        }
        return player.skillCards().isEmpty() ? NONE : optional(playerNumber, discard);
    }

    /**
     * @return the CAG's placements of civilian ships, one at a time (rule 4.4.3.1). Only for the ships that are left, so
     * each decision has an answer
     */
    public static Followup placeCivilianShips(GameView game, int count) {
        if (game.galacticaAway()) {
            return NONE; // rule 14.4.4
        }
        val cag = game.playerNumber(game.cag());
        val placements = Collections.nCopies(Math.min(count, game.decks().civilianShipsLeft()),
                single(new PlayerDecisionEvent<>(cag, PlaceCivilianShipEvent.class)));
        return all(placements.toArray(Followup[]::new));
    }

    /**
     * @return the current player's choice of a character to send to "Sickbay", out of those he can choose (rule
     * 9.3.2), his own too ("Witch Hunt": "a character"), {@link Followup#NONE} when there is nobody to choose
     */
    public static Followup chooseCharacterForSickbay(GameView game) {
        return chooseForSickbay(game, false);
    }

    /**
     * @return the current player's choice of another player to send to "Sickbay" ("Divisive Behavior", "In the
     * Ring"), out of those he can choose (rule 9.3.2), {@link Followup#NONE} when there is nobody to choose
     */
    public static Followup chooseAnotherPlayerForSickbay(GameView game) {
        return chooseForSickbay(game, true);
    }

    private static Followup chooseForSickbay(GameView game, boolean others) {
        val current = game.turn().currentPlayerNumber();
        return one(playersFrom(game, current).stream()
                .filter(player -> !(others && player.number() == current))
                .filter(player -> canBeChosenForSickbay(game, player.number()))
                .map(player -> new SendToSickbayEvent(player.number()))
                .toArray(Event[]::new));
    }

    /**
     * @return what follows the start of a skill check, see {@code skill-check.drawio}. Before a skill check triggered by
     * a location, an interrupt window takes "Political Prowess", which decides it without making it
     */
    public static Followup beforeSkillCheckFollowups(GameView game) {
        val followups = new ArrayList<Followup>();
        // "Mysterious Intuition" decides a Crisis Card's check before anything else happens in it.
        val intuition = MysteriousIntuitionEventProcessor.offer(game);
        if (intuition != Followup.NONE) {
            followups.add(intuition);
        }
        if (game.activeSkillCheck().type().triggeredByLocation()) {
            followups.add(single(new OpenInterruptWindowEvent(new BeforeSkillCheckMade())));
        }
        followups.add(single(new MakeSkillCheckEvent()));
        return all(followups.toArray(Followup[]::new));
    }

    /**
     * @return every human's decision at once, from the left of the current player: the reveal settles what they played
     * between them (rule 13.3). Revealed Cylons can't use the abilities of Skill Cards (rules 6.1.2.3, 6.2.1).
     * "Fast Learner" comes before them, as Dee may play a card it gave her then (Tim Uren in the BoardGameGeek FAQ), and
     * so does what changes the difficulty, only for a check "Political Prowess" didn't decide (the same FAQ's sequence).
     */
    public static Followup playCardsBeforeSkillCheck(GameView game) {
        if (game.onMission()) {
            return single(new RevealCardsBeforeSkillCheckEvent()); // no card ability touches a mission (rule 9.9.3.1)
        }
        return allOf(
                UseArbitratorEventProcessor.offer(game),
                CylonHatredEventProcessor.offer(game),
                FriendsInLowPlacesEventProcessor.offer(game),
                FastLearnerEventProcessor.offer(game),
                cardsBeforeSkillCheck(game),
                single(new RevealCardsBeforeSkillCheckEvent()));
    }

    public static Followup cardsBeforeSkillCheck(GameView game) {
        return simultaneous(fromTheLeft(game, PlayCardsBeforeSkillCheckEvent.class, PlayerView::isHuman));
    }

    /**
     * @return a decision for each player, starting with the player to the left of the current player and ending with
     * the current player, as players play Skill Cards into a skill check (rule 10.3.1)
     */
    public static Followup eachPlayerFromTheLeft(GameView game, Class<? extends PlayerEvent> eventClass) {
        return eachPlayerFromTheLeft(game, eventClass, player -> true);
    }

    public static Followup eachPlayerFromTheLeft(GameView game, Class<? extends PlayerEvent> eventClass,
                                                 Predicate<PlayerView> asked) {
        return all(fromTheLeft(game, eventClass, asked).toArray(Event[]::new));
    }

    private static List<PlayerDecisionEvent<?>> fromTheLeft(GameView game, Class<? extends PlayerEvent> eventClass,
                                                            Predicate<PlayerView> asked) {
        val fromTheCurrent = playersFrom(game, game.turn().currentPlayerNumber());
        return Stream.concat(fromTheCurrent.stream().skip(1), Stream.of(fromTheCurrent.getFirst()))
                .filter(asked)
                .<PlayerDecisionEvent<?>>map(player -> new PlayerDecisionEvent<>(player.number(), eventClass))
                .toList();
    }

    public static Followup skillCheckAbilityFollowup(GameView game, SkillCardType type) {
        val player = game.currentPlayer();
        return switch (type) {
            case DOGFIGHT -> single(new PlayerDecisionEvent<>(player.number(), DogfightEvent.class));
            case FORCE_THEIR_HAND -> player.isHuman()
                    ? single(new PlayerDecisionEvent<>(player.number(), ForceTheirHandEvent.class))
                    : Followup.NONE;
            case QUICK_THINKING -> single(new PlayerDecisionEvent<>(player.number(), QuickThinkingEvent.class));
            case A_BETTER_MACHINE -> single(new ABetterMachineEvent());
            case BAIT -> single(new BaitEvent());
            case DRADIS_CONTACT -> single(new DradisContactEvent());
            case EXPLOIT_A_WEAKNESS -> single(new PlayerDecisionEvent<>(player.number(), ExploitAWeaknessEvent.class));
            case PERSONAL_VICES -> single(new PersonalVicesEvent());
            case VIOLENT_OUTBURSTS -> single(new ViolentOutburstsEvent());
            case PROTECT_THE_FLEET -> game.galacticaAway()
                    ? Followup.NONE // no viper activates (rule 14.4)
                    : single(new PlayerDecisionEvent<>(player.number(), ProtectTheFleetEvent.class));
            case RED_TAPE -> single(new RedTapeEvent());
            case TRUST_INSTINCTS -> single(new TrustInstinctsEvent());
            case INSTALL_UPGRADES,
                 IRON_WILL,
                 ALL_HANDS_ON_DECK,
                 ESTABLISH_NETWORK -> Followup.NONE;
            default -> throw new FrakCallTheAdmiralException();
        };
    }
}
