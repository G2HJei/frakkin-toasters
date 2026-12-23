package xyz.zlatanov.frakkintoasters.event.character;

import lombok.NoArgsConstructor;
import xyz.zlatanov.frakkintoasters.state.character.CharacterAbility;
import xyz.zlatanov.frakkintoasters.state.view.GameView;
import xyz.zlatanov.frakkintoasters.state.view.PlayerView;

import static lombok.AccessLevel.PRIVATE;
import static xyz.zlatanov.frakkintoasters.state.character.CharacterAbility.METICULOUS;
import static xyz.zlatanov.frakkintoasters.state.skill.SkillCheckType.THE_FARM;

@NoArgsConstructor(access = PRIVATE)
public final class CharacterAbilities {

    public static boolean canUseMiracle(GameView game, PlayerView player, CharacterAbility ability) {
        if (!ability.isMiracle() || !player.hasAbility(ability) || player.miracleTokens() < ability.miracleTokens()) {
            return false;
        }
        // "The Farm" kept in play: "human players may not use their once-per-game abilities". A Cylon Leader who isn't
        // Infiltrating isn't human, nor is Aaron Doral from the moment he ends his Infiltration, which is when he uses
        // "Meticulous" (Zach Tewalthomas in the BoardGameGeek FAQ).
        return !(player.isHuman() && ability != METICULOUS && game.crisisCardsInPlay().contains(THE_FARM));
    }

    // Not in the Crossroads phase, which interrupts the turn (GameView.turnInterrupted).
    public static boolean canUseOncePerTurn(GameView game, PlayerView player, CharacterAbility ability) {
        return player.hasAbility(ability) && !game.turnInterrupted() && !game.turn().hasUsed(player.number(), ability);
    }

    /**
     * @return whether character abilities may affect the skill check under way: a Super Crisis Card's is immune to the
     * ones that affect Crisis Cards or skill checks (rule 6.1.2.5), and so is a Mission Card's (rule 9.9.3.1)
     */
    public static boolean canAffectSkillCheck(GameView game) {
        return game.activeSkillCheck() != null
                && !game.activeSkillCheck().type().isSuperCrisis()
                && !game.onMission();
    }

    /**
     * @return whether the abilities that limit how many cards a player puts in apply: not on a Super Crisis Card's
     * check, but on a Mission Card's (rule 9.9.3)
     */
    public static boolean limitContributions(GameView game) {
        return game.activeSkillCheck() != null && !game.activeSkillCheck().type().isSuperCrisis();
    }
}
