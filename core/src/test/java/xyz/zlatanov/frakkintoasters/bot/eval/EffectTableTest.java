package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.SneakyThrows;
import lombok.val;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code bot/effects.txt} is what the followup builders do now: a card changed there changes the table in the same
 * change. After such a change run {@code ./gradlew :core:test --tests '*EffectTableTest' -DupdateEffects=true} and
 * check the new table in.
 */
class EffectTableTest {

    private static final Path TABLE = Path.of(System.getProperty("projectDir", "."), "src/main/resources/bot/effects.txt");

    @Test
    @SneakyThrows
    void theCheckedInTableIsWhatTheCardsDo() {
        val generated = EffectTableGenerator.generate();
        assertTrue(generated.failures().isEmpty(), "Outcomes that couldn't be measured:\n"
                + String.join("\n", generated.failures()));
        val current = generated.table().format();
        if (Boolean.getBoolean("updateEffects")) {
            Files.createDirectories(TABLE.getParent());
            Files.writeString(TABLE, current, StandardCharsets.UTF_8);
            return; // the classpath still holds the table it replaced
        }
        assertEquals(current, EffectTable.standard().format(), "bot/effects.txt is out of step with the cards: rerun "
                + "this test with -DupdateEffects=true and check the table in");
    }

    @Test
    void theTableReadsBackAsItWasWritten() {
        val table = EffectTable.standard();
        assertEquals(table.rows(), EffectTable.parse(table.format()).rows());
    }
}
