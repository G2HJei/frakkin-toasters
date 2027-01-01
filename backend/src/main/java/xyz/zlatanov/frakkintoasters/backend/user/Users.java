package xyz.zlatanov.frakkintoasters.backend.user;

import lombok.RequiredArgsConstructor;
import lombok.val;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import xyz.zlatanov.frakkintoasters.backend.game.PassSettings;
import xyz.zlatanov.frakkintoasters.backend.journal.JournalCodec;
import xyz.zlatanov.frakkintoasters.backend.notify.NotificationSettings;
import xyz.zlatanov.frakkintoasters.engine.pass.PassModes;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * An email is stored lowercased, so each address is one user whichever way it logs in.
 */
@Repository
@RequiredArgsConstructor
public class Users {

    public record Listed(UUID id, String name) {
    }

    public static final int MAX_NAME_LENGTH = 40;

    // V19 gave the users before it the same, so the column's default of none is no user's
    private static final String NEW_USER_PASS_DEFAULTS = PassSettings.write(PassModes.RECOMMENDED);

    private final JdbcClient          jdbc;
    private final TransactionTemplate transaction;

    /**
     * The user of a provider's identity; a first login joins the user with the same verified email, or creates one.
     * A later change of the email at the provider leaves the account as it is.
     */
    public AppUser login(String provider, String subject, String email, String defaultName) {
        val existing = findByIdentity(provider, subject);
        if (existing.isPresent()) {
            return existing.get();
        }
        try {
            return linkOrCreate(provider, subject, email, defaultName);
        } catch (DuplicateKeyException e) {
            // the same identity or email logged in twice at once: now the other login's rows are there
            return findByIdentity(provider, subject).orElseGet(() -> linkOrCreate(provider, subject, email, defaultName));
        }
    }

    /**
     * The provider's identity logs in this user from now on, whatever its email. One that logs in another user goes over
     * only while that user never hosted a game nor had a seat: the user a login with another email made by mistake. He
     * keeps his email's login.
     *
     * @return false when it stays another user's
     */
    public boolean link(UUID id, String provider, String subject) {
        return jdbc.sql("""
                        INSERT INTO user_identity (provider, subject, user_id) VALUES (:provider, :subject, :id)
                        ON CONFLICT (provider, subject) DO UPDATE SET user_id = :id
                            WHERE user_identity.user_id = :id
                               OR NOT EXISTS (SELECT 1 FROM game_bundle g WHERE g.host_user_id = user_identity.user_id)
                                  AND NOT EXISTS (SELECT 1 FROM seat_holder s WHERE s.user_id = user_identity.user_id)
                                  AND NOT EXISTS (SELECT 1 FROM participant p
                                                  WHERE p.user_id = user_identity.user_id AND p.player_number IS NOT NULL)""")
                .param("id", id)
                .param("provider", provider)
                .param("subject", subject)
                .update() > 0;
    }

    /**
     * The providers that log the user in.
     */
    public List<String> providers(UUID id) {
        return jdbc.sql("SELECT DISTINCT provider FROM user_identity WHERE user_id = :id ORDER BY provider")
                .param("id", id)
                .query(String.class)
                .list();
    }

    public AppUser byEmail(String email, String defaultName) {
        return findByEmail(email).orElseGet(() -> {
            jdbc.sql("""
                            INSERT INTO app_user (id, name, email, auto_pass) VALUES (:id, :name, :email, :autoPass::jsonb)
                            ON CONFLICT (email) DO NOTHING""")
                    .param("id", UUID.randomUUID())
                    .param("name", freeName(defaultName))
                    .param("email", lowercase(email))
                    .param("autoPass", NEW_USER_PASS_DEFAULTS)
                    .update();
            return findByEmail(email).orElseThrow();
        });
    }

    public Optional<AppUser> findByEmail(String email) {
        return jdbc.sql("SELECT id FROM app_user WHERE email = :email")
                .param("email", lowercase(email))
                .query(UUID.class)
                .optional()
                .flatMap(this::find);
    }

    public Optional<AppUser> find(UUID id) {
        return jdbc.sql("SELECT id, name, email, settings::text AS settings, created_at FROM app_user WHERE id = :id")
                .param("id", id)
                .query((row, ignored) -> new AppUser(
                        row.getObject("id", UUID.class),
                        row.getString("name"),
                        row.getString("email"),
                        JournalCodec.parse(row.getString("settings")),
                        row.getTimestamp("created_at").toInstant()))
                .optional();
    }

    /**
     * @param ids at least one
     */
    public List<Listed> list(Set<UUID> ids) {
        return jdbc.sql("SELECT id, name FROM app_user WHERE id IN (:ids) ORDER BY lower(name), id")
                .param("ids", ids)
                .query((row, ignored) -> new Listed(row.getObject("id", UUID.class), row.getString("name")))
                .list();
    }

    /**
     * Throws {@link DuplicateKeyException} when another user has the name, whatever its case: a name is one user's
     * ({@code V21}).
     */
    public AppUser update(UUID id, String name, JsonNode settings) {
        jdbc.sql("UPDATE app_user SET name = :name, settings = :settings::jsonb WHERE id = :id")
                .param("id", id)
                .param("name", name)
                .param("settings", JournalCodec.stringify(settings))
                .update();
        return find(id).orElseThrow();
    }

    /**
     * The auto-pass toggles each game he joins from now on starts with: the games he is in keep their own.
     */
    public PassModes passDefaults(UUID id) {
        return jdbc.sql("SELECT auto_pass::text FROM app_user WHERE id = :id")
                .param("id", id)
                .query(String.class)
                .optional()
                .map(PassSettings::read)
                .orElse(PassModes.NONE);
    }

    public PassModes passDefaults(UUID id, PassModes modes) {
        jdbc.sql("UPDATE app_user SET auto_pass = :modes::jsonb WHERE id = :id")
                .param("id", id)
                .param("modes", PassSettings.write(modes))
                .update();
        return passDefaults(id);
    }

    public Optional<NotificationSettings> notifications(UUID id) {
        return jdbc.sql("SELECT notifications::text FROM app_user WHERE id = :id")
                .param("id", id)
                .query(String.class)
                .optional()
                .map(NotificationSettings::read);
    }

    public void notifications(UUID id, NotificationSettings settings) {
        jdbc.sql("UPDATE app_user SET notifications = :settings::jsonb WHERE id = :id")
                .param("id", id)
                .param("settings", settings.write())
                .update();
    }

    private AppUser linkOrCreate(String provider, String subject, String email, String defaultName) {
        return transaction.execute(ignored -> {
            val id = Optional.ofNullable(email)
                    .flatMap(this::findByEmail)
                    .map(AppUser::id)
                    .orElseGet(() -> insert(defaultName, email));
            jdbc.sql("INSERT INTO user_identity (provider, subject, user_id) VALUES (:provider, :subject, :id)")
                    .param("provider", provider)
                    .param("subject", subject)
                    .param("id", id)
                    .update();
            return find(id).orElseThrow();
        });
    }

    private UUID insert(String name, String email) {
        val id = UUID.randomUUID();
        jdbc.sql("INSERT INTO app_user (id, name, email, auto_pass) VALUES (:id, :name, :email, :autoPass::jsonb)")
                .param("id", id)
                .param("name", freeName(name))
                .param("email", email == null ? null : lowercase(email))
                .param("autoPass", NEW_USER_PASS_DEFAULTS)
                .update();
        return id;
    }

    private Optional<AppUser> findByIdentity(String provider, String subject) {
        return jdbc.sql("SELECT user_id FROM user_identity WHERE provider = :provider AND subject = :subject")
                .param("provider", provider)
                .param("subject", subject)
                .query(UUID.class)
                .optional()
                .flatMap(this::find);
    }

    /**
     * A new user's default name, or once another user has it in any case, the first of "name 2", "name 3", ... that nobody has, cut
     * to a name's 40 characters. Two new users who get the same one at once collide on the unique name, and
     * {@link #login} tries again.
     */
    private String freeName(String name) {
        var candidate = name;
        for (var n = 2; taken(candidate); n++) {
            val suffix = " " + n;
            candidate = name.substring(0, Math.min(name.length(), MAX_NAME_LENGTH - suffix.length())) + suffix;
        }
        return candidate;
    }

    private boolean taken(String name) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM app_user WHERE lower(name) = lower(:name))")
                .param("name", name)
                .query(Boolean.class)
                .single();
    }

    private static String lowercase(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
