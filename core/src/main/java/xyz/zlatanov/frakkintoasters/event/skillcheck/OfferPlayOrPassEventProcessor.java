package xyz.zlatanov.frakkintoasters.event.skillcheck;

import lombok.val;
import xyz.zlatanov.frakkintoasters.EventProcessor;
import xyz.zlatanov.frakkintoasters.event.Followup;
import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.placeholder.PlayerDecisionEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCardType;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static xyz.zlatanov.frakkintoasters.event.Followup.single;

public class OfferPlayOrPassEventProcessor extends EventProcessor<OfferPlayOrPassEvent> {

    @Override
    protected boolean isValid() {
        return game.activeSkillCheck() != null && event.card() != null && eventClass(event.card()) != null;
    }

    // The card's event is secret until it plays the card, and its pass is the card's event without one.
    @Override
    public Followup process() {
        return canPlay(game, player, event.card())
                ? single(new PlayerDecisionEvent<>(player.number(), eventClass(event.card())))
                : Followup.NONE;
    }

    public static boolean canPlay(GameView game, PlayerView player, SkillCardType card) {
        val holds = player.skillCards().cards().stream().anyMatch(c -> c.type() == card);
        return holds && switch (card) {
            case POLITICAL_PROWESS -> PoliticalProwessEventProcessor.canPlay(game);
            case CHANGE_OF_PLANS -> ChangeOfPlansEventProcessor.canPlay(game);
            case DECLARE_EMERGENCY -> DeclareEmergencyEventProcessor.canPlay(game);
            default -> false;
        };
    }

    private static Class<? extends PlayerEvent> eventClass(SkillCardType card) {
        return switch (card) {
            case POLITICAL_PROWESS -> PoliticalProwessEvent.class;
            case CHANGE_OF_PLANS -> ChangeOfPlansEvent.class;
            case DECLARE_EMERGENCY -> DeclareEmergencyEvent.class;
            default -> null;
        };
    }
}
