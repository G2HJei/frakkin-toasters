package xyz.zlatanov.frakkintoasters.event;

/**
 * An answer the other players mustn't learn while it is pending, not even who is asked. A decision on a secret event
 * shows only to the player who answers it, and its scope only to him until it plays a card face up
 * ({@code Disclosure.isSecret}). The others learn what the asked players are asked about, which is the same for each of
 * them. But for the bans, which ask everyone, only a player who could answer otherwise than pass is asked, so being asked
 * would tell that he holds a card.
 * The players are asked at once ({@code SimultaneousDecisionsEvent}):
 * <ul>
 *     <li>interrupt windows: asking everyone before and after every die roll would make a Cylon attack unplayable. The
 *     skill check's "Political Prowess", "Declare Emergency" and "Change of Plans" are windows too</li>
 *     <li>the cards played before a skill check, face down until they are revealed</li>
 *     <li>the trauma tokens played on the Crossroads Cards, face down until they are revealed</li>
 *     <li>the players' bans before they choose their characters, until they are revealed</li>
 * </ul>
 */
public interface SecretEvent extends Event {
}
