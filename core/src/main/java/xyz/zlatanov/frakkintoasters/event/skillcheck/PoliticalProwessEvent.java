package xyz.zlatanov.frakkintoasters.event.skillcheck;

import xyz.zlatanov.frakkintoasters.event.PlayerEvent;
import xyz.zlatanov.frakkintoasters.event.SecretEvent;
import xyz.zlatanov.frakkintoasters.state.skill.SkillCard;

// Political Prowess - color: POLITICS, values: 6
// Play before making a skill check triggered by a location. Do not make the skill check; instead, it automatically
// passes or fails (your choice).
// Without the card he plays none, which stays secret: see OfferPlayOrPassEvent.
public record PoliticalProwessEvent(int playerNumber, SkillCard politicalProwessCard,
                                    boolean pass) implements PlayerEvent, SecretEvent {

    public static PoliticalProwessEvent decline(int playerNumber) {
        return new PoliticalProwessEvent(playerNumber, null, false);
    }
}
