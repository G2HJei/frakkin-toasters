package xyz.zlatanov.frakkintoasters.bot.talk;

/**
 * A message of the chat as a seat heard it.
 *
 * @param place  how many entries of the listening seat's own log came before it
 * @param seat   whose message it is
 * @param person whether a person wrote it and not a bot
 * @param text   {@code null} where the seat changed hands: what its player promised before binds nobody now
 */
public record Said(int place, int seat, boolean person, String text) {
}
