package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.val;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import xyz.zlatanov.frakkintoasters.backend.mail.SiteSender;

/**
 * The notifications by SMTP, from the sender of the login codes. Without the site's address they are off, rather than
 * mailed with links that lead nowhere.
 */
@Component
@ConditionalOnProperty({"spring.mail.host", "frakkin.site-url"})
public class SmtpNotificationMail implements NotificationMail {

    private final JavaMailSender sender;
    private final String         from;

    public SmtpNotificationMail(JavaMailSender sender, @Value("${frakkin.mail-from}") String from) {
        this.sender = sender;
        this.from = SiteSender.of(from);
    }

    @Override
    public void send(String to, String subject, String text) {
        sender.send(message(to, subject, text));
    }

    SimpleMailMessage message(String to, String subject, String text) {
        val message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        return message;
    }
}
