package xyz.zlatanov.frakkintoasters.backend.mail;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

/**
 * Who the site's mails come from: its name, at the address of {@code frakkin.mail-from}, whatever name that has.
 */
@UtilityClass
public class SiteSender {

    private static final String NAME = "Frakkin Toasters";

    @SneakyThrows // UTF-8 is always there
    public static String of(String mailFrom) {
        return new InternetAddress(address(mailFrom), NAME, "UTF-8").toString();
    }

    private static String address(String mailFrom) {
        try {
            return new InternetAddress(mailFrom, true).getAddress();
        } catch (AddressException e) {
            throw new IllegalStateException("frakkin.mail-from isn't an email address: " + mailFrom, e);
        }
    }
}
