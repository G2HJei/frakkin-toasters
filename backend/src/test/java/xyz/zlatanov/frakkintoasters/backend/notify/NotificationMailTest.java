package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class NotificationMailTest {

    private static final String SITE = "https://frakkin.example.com";

    private final UUID game = UUID.randomUUID();

    @Test
    void aMoveNamesTheGameAndLinksToIt() {
        val notification = Notification.yourMove(game, "Colonial One");

        assertEquals("Your move in Colonial One", notification.subject());
        assertEquals("""
                The game "Colonial One" waits for your move.

                %s/games/%s

                Unsubscribe: %s/settings#notifications
                """.formatted(SITE, game, SITE), notification.mail(SITE));
        val push = JournalCodec.parse(notification.push());
        assertEquals("Your move", push.get("title").stringValue());
        assertEquals("Colonial One waits for you", push.get("body").stringValue());
        assertEquals("/games/" + game, push.get("url").stringValue());
        assertEquals("move-" + game, push.get("tag").stringValue());
    }

    @Test
    void aChatLineCarriesItsWriterAndItsText() {
        val notification = Notification.chat(game, "Colonial One", "Roslin", "Who jumps\nthe fleet?");

        assertEquals("Roslin in Colonial One", notification.subject());
        assertEquals("""
                Roslin wrote in the chat of "Colonial One":

                    Who jumps
                    the fleet?

                %s/games/%s

                Unsubscribe: %s/settings#notifications
                """.formatted(SITE, game, SITE), notification.mail(SITE));
        assertEquals("chat-" + game, JournalCodec.parse(notification.push()).get("tag").stringValue());
        // the site's own line
        assertEquals("Frakkin Toasters in Colonial One",
                Notification.chat(game, "Colonial One", null, "This game will be deleted").subject());
    }

    @Test
    void aPushShowsTheStartOfALongLine() {
        val body = JournalCodec.parse(Notification.chat(game, "Colonial One", "Roslin", "🚀".repeat(250)).push())
                .get("body").stringValue();

        assertEquals("🚀".repeat(Notification.PUSHED_TEXT - 1) + "…", body);
    }

    // a name is its user's own, and the subject is a header
    @Test
    void aLineBreakInANameStartsNoHeader() {
        assertEquals("Your move in Galactica Bcc: all@example.com",
                Notification.yourMove(game, "Galactica\r\nBcc: all@example.com").subject());
        assertEquals("Baltar Bcc: all@example.com in Galactica",
                Notification.chat(game, "Galactica", "Baltar\nBcc: all@example.com", "So say we all").subject());
    }

    @Test
    void theMailComesFromTheSenderOfTheLoginCodes() {
        val message = new SmtpNotificationMail(new JavaMailSenderImpl(), "Frakkin Toasters <login@example.com>")
                .message("kara@example.com", "Your move in Colonial One", "The game waits");

        assertEquals("Frakkin Toasters <login@example.com>", message.getFrom());
        assertArrayEquals(new String[]{"kara@example.com"}, message.getTo());
        assertEquals("Your move in Colonial One", message.getSubject());
        assertEquals("The game waits", message.getText());
    }

    // a deploy that doesn't know its address mails no links
    @Test
    void theMailsAreOffWithoutTheSitesAddress() {
        val server = new ApplicationContextRunner()
                .withBean(JavaMailSender.class, JavaMailSenderImpl::new)
                .withUserConfiguration(SmtpNotificationMail.class)
                .withPropertyValues("frakkin.mail-from=login@example.com", "spring.mail.host=smtp.example.com");

        server.run(context -> assertFalse(context.containsBean("smtpNotificationMail")));
        server.withPropertyValues("frakkin.site-url=" + SITE)
                .run(context -> assertTrue(context.containsBean("smtpNotificationMail")));
    }
}
