package xyz.zlatanov.frakkintoasters.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class SchemaTest {

    @Autowired
    JdbcClient jdbc;

    @Test
    void theTablesHaveTheColumnsOfThePlan() {
        // a bot's preset, none for a person
        assertEquals(List.of("id uuid NO", "name text NO", "settings jsonb NO", "email text YES", "auto_pass jsonb NO",
                "created_at timestamp with time zone NO", "bot text YES", "notifications jsonb NO", "statistics jsonb NO",
                "achievements jsonb NO", "profile_customization jsonb NO"), columns("app_user"));
        assertEquals(List.of("only_row boolean NO", "statistics jsonb NO"), columns("site_statistics"));
        assertEquals(List.of("user_id uuid NO", "code_hash text NO", "created_at timestamp with time zone NO",
                "expires_at timestamp with time zone NO", "attempts integer NO"), columns("login_code"));
        assertEquals(List.of("provider text NO", "subject text NO", "user_id uuid NO"), columns("user_identity"));
        assertEquals(List.of(
                "id uuid NO",
                "name text NO",
                "status text NO",
                "turn integer NO",
                "host_user_id uuid NO",
                "winner_team text YES",
                "created_at timestamp with time zone NO",
                "updated_at timestamp with time zone NO",
                "format_version integer YES",
                "mode text NO",
                "seed bigint YES",
                "end_reason text YES",
                "rematch_id uuid YES",
                "player_count integer YES",
                "waiting_for_player_numbers ARRAY NO",
                "started_at timestamp with time zone YES",
                "ended_at timestamp with time zone YES", "objective character varying NO",
                "practice boolean NO",
                "closed_seats integer NO",
                "waiting_in_secret boolean NO",
                "pace text NO",
                "minutes_per_player integer NO",
                "time_left ARRAY YES",
                "time_shown ARRAY YES",
                "options jsonb NO"), columns("game_bundle"));
        assertEquals(List.of("game_bundle_id uuid NO", "user_id uuid NO", "player_number integer YES",
                "auto_pass jsonb NO", "notified_to_move boolean NO", "last_seen_at timestamp with time zone NO",
                "notified_ahead boolean NO", "starting_cylon boolean NO"), columns("participant"));
        assertEquals(List.of("game_bundle_id uuid NO", "sequence integer NO", "entry jsonb NO",
                        "recorded_at timestamp with time zone YES"),
                columns("journal_entry"));
        assertEquals(List.of("game_bundle_id uuid NO", "player_number integer NO", "user_id uuid NO",
                "since timestamp with time zone NO", "until timestamp with time zone YES", "reason text YES"),
                columns("seat_holder"));
        assertEquals(List.of("game_bundle_id uuid NO", "user_id uuid NO"), columns("game_ban"));
        assertEquals(List.of("game_bundle_id uuid NO", "kind text NO", "player_number integer NO", "user_id uuid NO",
                "created_at timestamp with time zone NO"), columns("vote"));
        // an admin line has no user, only a seat line has a seat change, and only what was said while the game ran has
        // a place in its journal
        assertEquals(List.of("id bigint NO", "game_bundle_id uuid NO", "user_id uuid YES",
                "player_number integer YES", "text text NO", "created_at timestamp with time zone NO",
                "seat_change text YES", "sequence integer YES", "understood boolean NO"),
                columns("chat_message"));
        assertEquals(List.of("id bigint NO", "game_bundle_id uuid NO", "user_id uuid NO", "sequence integer NO",
                "text text NO", "created_at timestamp with time zone NO"), columns("problem_report"));
        assertEquals(List.of("game_bundle_id uuid NO", "user_id uuid NO", "text text NO"), columns("player_notes"));
        assertEquals(List.of("game_bundle_id uuid NO", "user_id uuid NO", "responses integer NO",
                "waited_seconds bigint NO"), columns("response_time"));
        assertEquals(List.of("endpoint text NO", "user_id uuid NO", "p256dh text NO", "auth text NO",
                "created_at timestamp with time zone NO"), columns("push_subscription"));
    }

    @Test
    void theKeysAreThoseOfThePlan() {
        assertEquals(List.of(
                        "app_user PRIMARY KEY id",
                        "app_user UNIQUE email",
                        "chat_message PRIMARY KEY id",
                        "game_ban PRIMARY KEY game_bundle_id,user_id",
                        "game_bundle PRIMARY KEY id",
                        "journal_entry PRIMARY KEY game_bundle_id,sequence",
                        "login_code PRIMARY KEY user_id",
                        "participant PRIMARY KEY game_bundle_id,user_id",
                        "participant UNIQUE game_bundle_id,player_number",
                        "player_notes PRIMARY KEY game_bundle_id,user_id",
                        "problem_report PRIMARY KEY id",
                        "push_subscription PRIMARY KEY endpoint",
                        "response_time PRIMARY KEY game_bundle_id,user_id",
                        "seat_holder PRIMARY KEY game_bundle_id,player_number,since",
                        "user_identity PRIMARY KEY provider,subject",
                        "vote PRIMARY KEY game_bundle_id,kind,player_number,user_id"),
                jdbc.sql("""
                                SELECT tc.table_name || ' ' || tc.constraint_type || ' '
                                       || string_agg(kcu.column_name, ',' ORDER BY kcu.ordinal_position)
                                FROM information_schema.table_constraints tc
                                JOIN information_schema.key_column_usage kcu ON kcu.constraint_name = tc.constraint_name
                                WHERE tc.table_schema = 'public' AND tc.constraint_type IN ('PRIMARY KEY', 'UNIQUE')
                                  AND tc.table_name IN ('app_user', 'user_identity', 'game_bundle', 'participant', 'journal_entry',
                                                        'seat_holder', 'game_ban', 'vote', 'chat_message', 'problem_report',
                                                        'login_code', 'push_subscription', 'player_notes',
                                                        'response_time')
                                GROUP BY tc.table_name, tc.constraint_type, tc.constraint_name
                                ORDER BY 1""")
                        .query(String.class)
                        .list());
        // a name is one user's whatever its case: an index on an expression, which is no constraint
        assertEquals("CREATE UNIQUE INDEX app_user_name_key ON public.app_user USING btree (lower(name))",
                jdbc.sql("SELECT indexdef FROM pg_indexes WHERE schemaname = 'public' AND indexname = 'app_user_name_key'")
                        .query(String.class)
                        .single());
        assertEquals(List.of(
                        "chat_message.game_bundle_id -> game_bundle",
                        "chat_message.user_id -> app_user",
                        "game_ban.game_bundle_id -> game_bundle",
                        "game_ban.user_id -> app_user",
                        "game_bundle.host_user_id -> app_user",
                        "game_bundle.rematch_id -> game_bundle",
                        "journal_entry.game_bundle_id -> game_bundle",
                        "login_code.user_id -> app_user",
                        "participant.game_bundle_id -> game_bundle",
                        "participant.user_id -> app_user",
                        "player_notes.game_bundle_id -> game_bundle",
                        "player_notes.user_id -> app_user",
                        "problem_report.game_bundle_id -> game_bundle",
                        "problem_report.user_id -> app_user",
                        "push_subscription.user_id -> app_user",
                        "response_time.game_bundle_id -> game_bundle",
                        "response_time.user_id -> app_user",
                        "seat_holder.game_bundle_id -> game_bundle",
                        "seat_holder.user_id -> app_user",
                        "user_identity.user_id -> app_user",
                        "vote.game_bundle_id -> game_bundle",
                        "vote.user_id -> app_user"),
                jdbc.sql("""
                                SELECT tc.table_name || '.' || kcu.column_name || ' -> ' || ccu.table_name
                                FROM information_schema.table_constraints tc
                                JOIN information_schema.key_column_usage kcu ON kcu.constraint_name = tc.constraint_name
                                JOIN information_schema.constraint_column_usage ccu
                                     ON ccu.constraint_name = tc.constraint_name
                                WHERE tc.table_schema = 'public' AND tc.constraint_type = 'FOREIGN KEY'
                                  AND tc.table_name IN ('app_user', 'user_identity', 'game_bundle', 'participant', 'journal_entry',
                                                        'seat_holder', 'game_ban', 'vote', 'chat_message', 'problem_report',
                                                        'login_code', 'push_subscription', 'player_notes',
                                                        'response_time')
                                ORDER BY 1""")
                        .query(String.class)
                        .list());
    }

    // The finished games stay for good, so what isn't asked by a game's id has an index. None on updated_at: every move
    // changes it, and would write every index then.
    @Test
    void theGamesAreIndexedByWhatTheListsAndTheSweepsAskFor() {
        assertEquals(List.of(
                        "CREATE INDEX game_bundle_last_won ON public.game_bundle USING btree (ended_at DESC NULLS LAST, id)"
                                + " WHERE ((mode = 'STANDARD'::text) AND (status = 'FINISHED'::text)"
                                + " AND (end_reason = 'WON'::text))",
                        "CREATE INDEX game_bundle_live ON public.game_bundle USING btree (status)"
                                + " WHERE (status <> 'FINISHED'::text)",
                        "CREATE UNIQUE INDEX game_bundle_pkey ON public.game_bundle USING btree (id)",
                        "CREATE INDEX game_bundle_rematch ON public.game_bundle USING btree (rematch_id)"
                                + " WHERE (rematch_id IS NOT NULL)"),
                jdbc.sql("""
                                SELECT indexdef FROM pg_indexes WHERE schemaname = 'public' AND tablename = 'game_bundle'
                                ORDER BY indexname""")
                        .query(String.class)
                        .list());
    }

    private List<String> columns(String table) {
        return jdbc.sql("""
                        SELECT column_name || ' ' || data_type || ' ' || is_nullable
                        FROM information_schema.columns
                        WHERE table_schema = 'public' AND table_name = :table
                        ORDER BY ordinal_position""")
                .param("table", table)
                .query(String.class)
                .list();
    }
}
