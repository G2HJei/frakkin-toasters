package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.val;
import tools.jackson.databind.node.JsonNodeFactory;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;

import java.util.UUID;

/**
 * What a user is told, as an email and as a push. It names the game, never the step it is at or a card: the labels are
 * the frontend's.
 *
 * @param tag a newer push takes the place of the one with the same tag on the phone
 */
record Notification(UUID gameBundleId, String tag, String subject, String mailText, String pushTitle, String pushBody) {

    static Notification yourMove(UUID gameBundleId, String gameName) {
        val game = oneLine(gameName);
        return new Notification(gameBundleId, "move-" + gameBundleId, "Your move in " + game,
                "The game \"" + game + "\" waits for your move.", "Your move", game + " waits for you");
    }

    // The name is a user's own: a line break in it mustn't start another header of the mail.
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
