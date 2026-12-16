package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.val;
import tools.jackson.databind.node.JsonNodeFactory;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.notify.PushSender.Urgency;

import java.util.UUID;

/**
 * What a user is told, as an email and as a push. A move names the game, never the step it is at or a card: the labels
 * are the frontend's.
 *
 * @param tag a newer push takes the place of the one with the same tag on the phone
 */
record Notification(UUID gameBundleId, String tag, Urgency urgency, String subject, String mailText, String pushTitle,
                    String pushBody) {

    // about what a phone shows of it, and well within a push's 4 KB
    static final int PUSHED_TEXT = 200;

    private static final String SITE = "Frakkin Toasters";

    static Notification yourMove(UUID gameBundleId, String gameName) {
        val game = oneLine(gameName);
        return new Notification(gameBundleId, "move-" + gameBundleId, Urgency.HIGH, "Your move in " + game,
                "The game \"" + game + "\" waits for your move.", "Your move", game + " waits for you");
    }

    /**
     * @param writer null for the site's own line
     */
    static Notification chat(UUID gameBundleId, String gameName, String writer, String text) {
        val game = oneLine(gameName);
        val name = writer == null ? SITE : oneLine(writer);
        return new Notification(gameBundleId, "chat-" + gameBundleId, Urgency.NORMAL, name + " in " + game,
                name + " wrote in the chat of \"" + game + "\":\n\n" + text.indent(4).stripTrailing(),
                name + " in " + game,
                cut(text));
    }

    // by code points, so an emoji is never cut in half
    private static String cut(String text) {
        return text.codePointCount(0, text.length()) <= PUSHED_TEXT
                ? text
                : text.substring(0, text.offsetByCodePoints(0, PUSHED_TEXT - 1)) + "…";
    }

    // The names are the users' own: a line break in one mustn't start another header of the mail.
    private static String oneLine(String name) {
        return name.replaceAll("\\p{Cntrl}+", " ");
    }

    String mail(String siteUrl) {
        return mailText + "\n\n" + siteUrl + path() + "\n\nUnsubscribe: " + siteUrl + "/settings#notifications\n";
    }

    // what the app's service worker shows
    String push() {
        return JournalCodec.stringify(JsonNodeFactory.instance.objectNode()
                .put("title", pushTitle).put("body", pushBody).put("url", path()).put("tag", tag));
    }

    private String path() {
        return "/games/" + gameBundleId;
    }
}
