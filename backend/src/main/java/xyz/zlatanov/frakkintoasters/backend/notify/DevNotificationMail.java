package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The {@code dev} profile's notifications: written to the log, and kept for the tests. Off with a real mail server, as
 * {@code DevLoginMail} is.
 */
@Slf4j
@Profile("dev")
@Component
public class DevNotificationMail implements NotificationMail {

    private static final int KEPT = 1_000;

    public record Sent(String to, String subject, String text) {
    }

    private final List<Sent> sent = new CopyOnWriteArrayList<>();

    public DevNotificationMail(@Value("${spring.mail.host:}") String mailHost) {
        if (!mailHost.isBlank()) {
            throw new IllegalStateException("The dev profile's mails can't be on with a mail server");
        }
    }

    @Override
    public synchronized void send(String to, String subject, String text) {
        if (sent.size() >= KEPT) {
            sent.removeFirst();
        }
        sent.add(new Sent(to, subject, text));
        log.info("Notification mail to {}: {}\n{}", to, subject, text);
    }

    public List<Sent> sentTo(String email) {
        return sent.stream().filter(mail -> mail.to().equals(email)).toList();
    }
}
