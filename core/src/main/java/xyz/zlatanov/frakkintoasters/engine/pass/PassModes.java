package xyz.zlatanov.frakkintoasters.engine.pass;

import lombok.val;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static xyz.zlatanov.frakkintoasters.engine.pass.PassMode.*;
import static xyz.zlatanov.frakkintoasters.engine.pass.PassToggles.*;
import static xyz.zlatanov.frakkintoasters.state.RollKind.*;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.ECO_OFFICER;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.HOTSHOT;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCardType.*;

/**
 * A player's auto-pass toggles ({@link PassToggles}), each with its mode. A toggle that isn't there asks, so an "Ask"
 * is never kept, nor a mode its toggle doesn't take: two equal settings are equal maps.
 */
public record PassModes(Map<String, PassMode> modes) {

    public static final PassModes NONE = new PassModes(Map.of());

    // The "Recommended" of the settings and the table, every user's defaults at V19 and the rolls with toggles of their
    // own at V46: the rolls a raider's fight and the Cylon Fleet board make many of, and those of "Launch Scout", "Main
    // Batteries", "Pegasus CIC" and "Basestar Bridge", seldom deserve a card or an ability, and an "Evasive Manoeuvres"
    // after a miss saves nothing. Tied interrupt cards seldom deserve a question either (V67).
    public static final PassModes RECOMMENDED = recommended();

    public PassModes {
        val kept = new HashMap<String, PassMode>();
        modes.forEach((toggle, mode) -> {
            if (mode != null && mode != ASK && PassToggles.allows(toggle, mode)) {
                kept.put(toggle, mode);
            }
        });
        modes = Map.copyOf(kept);
    }

    public PassMode modeOf(String toggle) {
        return modes.getOrDefault(toggle, ASK);
    }

    public boolean isEmpty() {
        return modes.isEmpty();
    }

    /**
     * @return without these toggles' "Pass once": they passed for the player, or their check ended, and ask again
     */
    public PassModes usedUp(Collection<String> toggles) {
        val left = new HashMap<>(modes);
        toggles.stream().filter(toggle -> modeOf(toggle) == PASS_ONCE).forEach(left::remove);
        return new PassModes(left);
    }

    private static PassModes recommended() {
        val modes = new HashMap<String, PassMode>();
        val rolls = Stream.concat(Stream.of(RAIDER_ATTACK, ATTACK_ON_RAIDER, CYLON_FLEET_PLACEMENT).map(PassToggles::rollKind),
                OWN_ROLLS.stream().map(PassToggles::rolledBy)).toList();
        Stream.of(card(CALCULATIONS), card(STRATEGIC_PLANNING), ability(ECO_OFFICER), ability(HOTSHOT))
                .forEach(toggle -> rolls.forEach(roll -> modes.put(context(toggle, roll), PASS)));
        modes.put(context(card(EVASIVE_MANOEUVRES), MISSED), PASS);
        modes.put(TIEBREAK_POLICY, KEEP_FIRST);
        return new PassModes(modes);
    }
}
