package xyz.zlatanov.frakkintoasters.event.interrupt;

import xyz.zlatanov.frakkintoasters.event.player.TreacheryDiscards;
import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Event;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.event.player.DrawSkillCardsEvent;
import xyz.zlatanov.frakkintoasters.event.skillcheck.PoliticalProwessEvent;
import xyz.zlatanov.frakkintoasters.state.exception.FrakCallTheAdmiralException;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.AfterViperAttacked;
import xyz.zlatanov.frakkintoasters.state.interrupt.InterruptWindow.BeforeReroll;
import xyz.zlatanov.frakkintoasters.state.interrupt.PlayedInterruptCard;
import xyz.zlatanov.frakkintoasters.state.interrupt.UsedRollAbility;
import xyz.zlatanov.frakkintoasters.state.ship.Raider;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.HumanFighterView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;
import static xyz.zlatanov.frakkintoasters.event.Followup.NONE;
import static xyz.zlatanov.frakkintoasters.event.Followup.all;
import static xyz.zlatanov.frakkintoasters.event.Followup.one;
import static xyz.zlatanov.frakkintoasters.event.Followup.single;
import static xyz.zlatanov.frakkintoasters.event.constraint.EventConstraint.DRAW_EXACTLY_2;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.allOf;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.playersFrom;
import static xyz.zlatanov.frakkintoasters.event.FollowupUtils.rollDie;
import static xyz.zlatanov.frakkintoasters.event.interrupt.PlayInterruptCardEventProcessor.pilotedFighterArea;
import static xyz.zlatanov.frakkintoasters.event.interrupt.RollAbilities.hotshotResult;
import static xyz.zlatanov.frakkintoasters.event.interrupt.RollAbilities.rerolls;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.HOTSHOT;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.LONGSHOT;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.BEST_OF_THE_BEST;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.CHANGE_OF_PLANS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.DECLARE_EMERGENCY;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.EVASIVE_MANOEUVRES;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.MAXIMUM_FIREPOWER;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.POLITICAL_PROWESS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.RUN_INTERFERENCE;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.STRATEGIC_PLANNING;

public class CloseInterruptWindowEventProcessor extends EventProcessor<CloseInterruptWindowEvent> {

    private static final int STRATEGIC_PLANNING_BONUS   = 2;
    private static final int EVASIVE_MANOEUVRES_PENALTY = -2;
    private static final int RUN_INTERFERENCE_MISSES    = 4;

    @Override
    protected boolean isValid() {
        return game.turn().interruptWindow().isPresent();
    }

    @Override
    public Followup process() {
        // Everyone has answered, so the cards are revealed, and the current player settles the conflicts (rule 13.3). He
        // picks among the ways to keep one card of each conflict: the options show him the cards, which he couldn't
        // see while the window was secret.
        val conflicts = conflicts(game);
        if (!conflicts.isEmpty()) {
            return all(
                    one(tiebreaks(conflicts).stream().map(TiebreakInterruptCardsEvent::new).toArray(Event[]::new)),
                    single(event));
        }
        val rerolls = FirstRerollEventProcessor.rerollsInWindow(game);
        if (rerolls.size() > 1) {
            // "If both wish to, the current player ... decides who has the first opportunity to reroll the die" (FAQ).
            return all(
                    one(rerolls.stream().map(used -> new FirstRerollEvent(used.ability())).toArray(Event[]::new)),
                    single(event));
        }
        val changeOfPlans = KeepChangeOfPlansEventProcessor.besideIntolerant(game);
        if (changeOfPlans.isPresent()) {
            val changer = changeOfPlans.get().playerNumber();
            return one(new KeepChangeOfPlansEvent(changer), new TakeBackChangeOfPlansEvent(changer));
        }
        val window = game.turn().interruptWindow().orElseThrow();
        // Whoever plays "Best of the Best" rolls instead of the one who attacks (choices.md), known before the cards
        // resolve, as a "Hotshot" counts only for the one who rolls.
        game.turn().windowCards().stream()
                .filter(card -> card.card().type() == BEST_OF_THE_BEST && card.playerNumber() != game.turn().dieRoll().roller())
                .forEach(card -> ops.changeDieRoller(card.playerNumber()));
        val fixedFace = game.turn().windowAbilities().stream()
                .anyMatch(used -> used.ability() == LONGSHOT || used.ability() == HOTSHOT && rolls(used));
        val played = !game.turn().windowCards().isEmpty() || !game.turn().windowAbilities().isEmpty();
        val effects = new ArrayList<Followup>();
        var rerolled = false;
        for (val card : game.turn().windowCards()) { // in the order they were played, clockwise from the current player
            if (fixedFace && card.card().type() == STRATEGIC_PLANNING) {
                // Nothing modifies the result "Longshot" chose or "Hotshot" set (rule A2.1.1.13), so it isn't played.
                ops.interrupts().returnToHand(card);
                continue;
            }
            ops.interrupts().resolve(card);
            effects.add(resolve(window, card));
            rerolled |= card.card().type() == EVASIVE_MANOEUVRES || card.card().type() == MAXIMUM_FIREPOWER;
        }
        for (val ability : game.turn().windowAbilities()) {
            if (rerolled && rerolls(ability.ability())) {
                // One reroll a window: the window opens again on the new roll, where the ability can still be used.
                ops.interrupts().withdraw(ability);
                continue;
            }
            if (ability.ability() == HOTSHOT && !rolls(ability)) {
                // Another player's "Best of the Best" took the roll from her, so she keeps her card.
                ops.interrupts().withdraw(ability);
                continue;
            }
            ops.interrupts().resolve(ability);
            effects.add(resolve(window, ability));
            rerolled |= rerolls(ability.ability());
        }
        ops.interrupts().closeWindow();
        // Without the option "Wait for interrupt cards" what was played first closed the window to the rest, which is
        // offered again next. After a reroll the window opens on the new roll anyway. It is queued whether anyone is left
        // to ask or not, as only a pause may show that someone is.
        if (!game.options().waitForInterrupts() && played && !rerolled) {
            effects.add(single(new ReopenInterruptWindowEvent(window)));
        }
        return allOf(effects.toArray(Followup[]::new));
    }

    private boolean rolls(UsedRollAbility used) {
        return used.playerNumber() == game.turn().dieRoll().roller();
    }

    private static List<List<PlayedInterruptCard>> tiebreaks(List<List<PlayedInterruptCard>> conflicts) {
        List<List<PlayedInterruptCard>> kept = List.of(List.of());
        for (val group : conflicts) {
            val next = new ArrayList<List<PlayedInterruptCard>>();
            for (val partial : kept) {
                for (val card : group) {
                    val extended = new ArrayList<>(partial);
                    extended.add(card);
                    next.add(List.copyOf(extended));
                }
            }
            kept = next;
        }
        return kept;
    }

    public static List<List<PlayedInterruptCard>> conflicts(GameView game) {
        return game.turn().windowCards().stream()
                .collect(groupingBy(card -> conflictKey(game, card), LinkedHashMap::new, toList()))
                .values().stream()
                .filter(group -> group.size() > 1)
                .toList();
    }

    private static Object conflictKey(GameView game, PlayedInterruptCard card) {
        // One card of a type stands in a window, e.g. "Limit of 1 "Strategic Planning" card used per die roll", except
        // "Run Interference", which covers the player's own space area.
        val type = card.card().type();
        return type == RUN_INTERFERENCE
                ? List.of(type, pilotedFighterArea(game, game.player(card.playerNumber())).orElseThrow())
                : type;
    }

    private Followup resolve(InterruptWindow window, PlayedInterruptCard card) {
        return switch (card.card().type()) {
            case STRATEGIC_PLANNING -> playOnDieRoll(card, STRATEGIC_PLANNING_BONUS);
            case CALCULATIONS -> playOnDieRoll(card, card.calculationsModifier());
            case BEST_OF_THE_BEST ->
                    playOnDieRoll(card, 0); // the attack's result destroys raiders instead of attacking
            case EVASIVE_MANOEUVRES -> evasiveManoeuvres((AfterViperAttacked) window);
            case MAXIMUM_FIREPOWER -> rerollOccupationForcesAttack(window);
            case RUN_INTERFERENCE -> runInterference(card);
            case MAJOR_VICTORY -> rollDie(card.playerNumber(), MajorVictoryResultEventProcessor.ROLL_FOR, new MajorVictoryResultEvent());
            // "it automatically passes or fails (your choice)"
            case POLITICAL_PROWESS -> one(new PoliticalProwessEvent(card.playerNumber(), true),
                    new PoliticalProwessEvent(card.playerNumber(), false));
            case CHANGE_OF_PLANS -> changeOfPlans();
            case DECLARE_EMERGENCY -> {
                ops.skillCheck().declareEmergency();
                yield NONE;
            }
            default -> throw new FrakCallTheAdmiralException("Not an interrupt card: " + card);
        };
    }

    private Followup resolve(InterruptWindow window, UsedRollAbility used) {
        return switch (used.ability()) {
            case ECO_OFFICER, FTL_OPERATOR -> reroll(window);
            case LONGSHOT -> {
                ops.replaceDieRoll(used.result(), true);
                yield NONE;
            }
            case HOTSHOT -> {
                ops.player(used.playerNumber()).discard(used.card());
                ops.replaceDieRoll(hotshotResult(used.card()), true);
                yield TreacheryDiscards.mutinyCardFor(game, ops, used.playerNumber(), List.of(used.card()));
            }
            default -> throw new FrakCallTheAdmiralException("Not a die roll ability: " + used);
        };
    }

    private Followup playOnDieRoll(PlayedInterruptCard card, int modifier) {
        ops.playOnDieRoll(card.card().type(), modifier);
        return NONE;
    }

    private Followup evasiveManoeuvres(AfterViperAttacked window) {
        val piloted = galacticaBoard.shipInSpace(window.humanFighterId(), HumanFighterView.class).pilot() != null;
        // "If the viper is piloted, subtract 2 from the new roll." A later reroll replaces the roll it was subtracted
        // from, so it is subtracted once.
        val subtracted = game.turn().dieRoll().cards().contains(EVASIVE_MANOEUVRES);
        ops.playOnDieRoll(EVASIVE_MANOEUVRES, piloted && !subtracted ? EVASIVE_MANOEUVRES_PENALTY : 0);
        return reroll(window);
    }

    // The cards played on the roll stay on the new one, e.g. a "Strategic Planning" (rule 8.4.2).
    private Followup rerollOccupationForcesAttack(InterruptWindow window) {
        ops.playOnDieRoll(MAXIMUM_FIREPOWER, 0);
        return reroll(window);
    }

    // The window opens again on the new roll.
    private static Followup reroll(InterruptWindow window) {
        return all(new OpenInterruptWindowEvent(new BeforeReroll()), new RollDieEvent(), new OpenInterruptWindowEvent(window));
    }

    private Followup changeOfPlans() {
        ops.skillCheck().replacePassResult();
        return ChangeOfPlansDrawEventProcessor.draws(game);
    }

    private Followup runInterference(PlayedInterruptCard card) {
        val area = pilotedFighterArea(game, game.player(card.playerNumber())).orElseThrow();
        val raiders = galacticaBoard.shipsIn(area, Raider.class).size();
        // The raiders activate next. Counting no more than are there leaves nothing over for a later activation.
        ops.interrupts().raidersWillMiss(area, Math.min(RUN_INTERFERENCE_MISSES, raiders));
        return NONE;
    }
}
