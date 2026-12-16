package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.val;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import xyz.zlatanov.frakkintoasters.backend.journal.CodecException;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;

/**
 * What tells a user of his games ({@code app_user.notifications}, whose default is a new user's).
 *
 * @param sound played by the tab of an open game: the server only keeps it
 * @param push  to each app of his that turned it on
 */
public record NotificationSettings(boolean sound, boolean push, boolean email) {

    public static NotificationSettings read(String json) {
        return validated(JournalCodec.parse(json));
    }

    public static NotificationSettings validated(JsonNode node) {
        return new NotificationSettings(setting(node, "sound"), setting(node, "push"), setting(node, "email"));
    }

    private static boolean setting(JsonNode node, String name) {
        val value = node == null ? null : node.get(name);
        if (value == null || !value.isBoolean()) {
            throw new CodecException("The notification settings need sound, push and email, each true or false");
        }
        return value.booleanValue();
    }

    public String write() {
        return JournalCodec.stringify(JsonNodeFactory.instance.objectNode()
                .put("sound", sound).put("push", push).put("email", email));
    }
}
