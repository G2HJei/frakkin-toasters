package xyz.zlatanov.frakkintoasters.bot.policy;

import lombok.val;
import xyz.zlatanov.frakkintoasters.bot.Side;
import xyz.zlatanov.frakkintoasters.bot.Situation;
import xyz.zlatanov.frakkintoasters.bot.eval.Measure;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.action.character.CrypticMessageEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.DontTrustAnyoneEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.GlimpseTheFaceOfGodEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.IntimateEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.PrimacyEvent;
import xyz.zlatanov.frakkintoasters.event.action.character.ResoluteEvent;
import xyz.zlatanov.frakkintoasters.state.board.Location;
import xyz.zlatanov.frakkintoasters.state.card.MotiveCard;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardColor;

import java.util.Set;
import java.util.stream.Stream;

/**
 * What a Cylon Leader's ability does for the requirement of each Motive Card he still holds (agents/bots.md, "Card
 * plays"), besides what it does for the team they favor: the requirements are {@code MotiveCards}', as the table shows
 * them.
 */
final class Motives {

    // a requirement met or lost, for a card of his team's; one of the other team's counts OTHER_TEAM of it
    private static final double MET             = 0.8;
    private static final double OTHER_TEAM      = 0.3;
    private static final int    TREACHERY_CARDS = 3;
    private static final int    VIPERS_LOST     = 4;
    private static final int    DEMISE_DISTANCE = 7;
    private static final Set<SkillCardColor> EFFICIENT = Set.of(SkillCardColor.POLITICS, SkillCardColor.TACTICS,
            SkillCardColor.ENGINEERING);

    private Motives() {
    }

    /**
     * What the event does for the seat's own Motive Cards, 0 for anyone but a Cylon Leader.
     */
    static double serves(Situation situation, Outcomes outcomes, Event event) {
        val held = situation.me().motiveCards().cards();
        if (situation.side() != Side.CYLON_LEADER || held == null) {
            return 0;
        }
        val team = Side.leaderTeam(situation.me());
        return held.stream()
                .mapToDouble(card -> (card.allegiance() == team ? MET : MET * OTHER_TEAM)
                        * serves(situation, outcomes, card, event))
                .sum();
    }

    // from 1, the event brings the requirement about, to -1, it loses it
    private static double serves(Situation situation, Outcomes outcomes, MotiveCard card, Event event) {
        val position = outcomes.position();
        val placed = event instanceof PrimacyEvent primacy && primacy.placeRaidersAndCivilianShip();
        return switch (card) {
            case A_JUSTIFIED_RESPONSE -> event instanceof PrimacyEvent primacy
                    ? primacy.removedBasestarId() != null && !placed ? 1 : -0.5 : 0;
            case NO_UNNECESSARY_FORCE -> event instanceof PrimacyEvent && placed ? -0.3 : 0;
            case SAVOR_THEIR_DEMISE -> position.level(Measure.DISTANCE) < DEMISE_DISTANCE
                    && resolute(event, Location.FTL_CONTROL) ? 0.7 : 0;
            case REMOVE_THE_THREAT -> !(event instanceof PrimacyEvent primacy) || damagedVipers(situation) >= VIPERS_LOST ? 0
                    : placed ? 0.7 : primacy.removedBasestarId() == null ? 0.4 : -0.3;
            case END_THE_CHASE -> event instanceof PrimacyEvent primacy && !damaged(situation, Location.FTL_CONTROL)
                    && !damaged(situation, Location.ADMIRALS_QUARTERS)
                    ? primacy.removedBasestarId() == null ? 0.7 : -0.7 : 0;
            case SUBJECTS_TO_STUDY -> placed && position.level(Measure.POPULATION) <= 5 ? -0.7 : 0;
            case LEARN_TO_CHERISH -> placed && position.level(Measure.POPULATION) > 6 ? 0.7 : 0;
            case A_FALSE_SENSE_OF_SECURITY -> superCrises(event, position.level(Measure.MORALE) <= 4 ? -0.5 : 0);
            case HARVEST_THEIR_RESOURCES -> superCrises(event, position.level(Measure.FOOD) <= 3 ? -0.5 : 0);
            case PRESSURE_THEIR_LEADERS -> superCrises(event, position.level(Measure.MORALE) > 5 ? 0.5 : 0);
            case KEEP_THEM_DOCILE -> superCrises(event, position.level(Measure.FOOD) > 4 ? 0.5 : 0);
            // a hand swapped, or the pick of two cards of the Destiny deck
            case FIGHT_WITH_HONOR -> hand(situation, event, treachery(situation) >= TREACHERY_CARDS);
            case IMPROVE_EFFICIENCY -> hand(situation, event, EFFICIENT.stream().allMatch(color ->
                    colors(situation).anyMatch(color::equals)));
            case MAKE_AN_ALLY -> resolute(event, Location.ADMIRALS_QUARTERS)
                    || situation.me().mutinyCards().count() == 0 && resolute(event, Location.ADMINISTRATION) ? 0.7 : 0;
        };
    }

    private static double superCrises(Event event, double effect) {
        return event instanceof DontTrustAnyoneEvent ? effect : 0;
    }

    private static boolean resolute(Event event, Location location) {
        return event instanceof ResoluteEvent resolute && resolute.location() == location;
    }

    // his own hand for another's, which is worth it for a bigger one, or for any where his doesn't do
    private static double hand(Situation situation, Event event, boolean met) {
        if (!(event instanceof CrypticMessageEvent swap)) {
            return !met && (event instanceof GlimpseTheFaceOfGodEvent || event instanceof IntimateEvent) ? 0.4 : 0;
        }
        val more = situation.player(swap.targetPlayerNumber()).skillCards().count() - situation.me().skillCards().count();
        return met ? -1 : more > 0 ? 0.5 : 0;
    }

    private static long treachery(Situation situation) {
        return colors(situation).filter(color -> color == SkillCardColor.TREACHERY).count();
    }

    private static Stream<SkillCardColor> colors(Situation situation) {
        val hand = situation.me().skillCards().cards();
        return hand == null ? Stream.of() : hand.stream().map(card -> card.type().color());
    }

    private static int damagedVipers(Situation situation) {
        val damaged = situation.projection().galactica().damagedVipers();
        return damaged == null ? 0 : damaged.size();
    }

    private static boolean damaged(Situation situation, Location location) {
        return situation.projection().galactica().locations().stream().anyMatch(each -> each.location() == location && each.damaged());
    }
}
