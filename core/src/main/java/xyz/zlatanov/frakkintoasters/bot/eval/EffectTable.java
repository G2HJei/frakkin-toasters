package xyz.zlatanov.frakkintoasters.bot.eval;

import lombok.SneakyThrows;
import lombok.val;

import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * What each outcome of a card does, as {@code EffectTableGenerator} measured it through the real processors on one
 * mid-game test game (agents/bots.md, "Evaluation"): an estimate, which is all a heuristic needs. The cards' text stays in
 * the followup builders; {@code EffectTableTest} fails while {@code bot/effects.txt} is out of step with them.
 */
public final class EffectTable {

    public static final String RESOURCE = "/bot/effects.txt";

    static final String HEADER = """
            # What each outcome of a card does: the change of each measure, averaged over the die where it rolls one.
            # Written by EffectTableGenerator, never by hand:
            # ./gradlew :core:test --tests '*EffectTableTest' -DupdateEffects=true
            """;

    private static EffectTable standard;

    private final SortedMap<EffectKey, Effect> rows;

    public EffectTable(Map<EffectKey, Effect> rows) {
        this.rows = Collections.unmodifiableSortedMap(new TreeMap<>(rows));
    }

    /**
     * The table checked in with the code.
     */
    public static synchronized EffectTable standard() {
        if (standard == null) {
            standard = parse(read());
        }
        return standard;
    }

    @SneakyThrows
    private static String read() {
        try (val in = EffectTable.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new UncheckedIOException(new java.io.FileNotFoundException(RESOURCE));
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /**
     * @return {@link Effect#NONE} for an outcome the table doesn't hold
     */
    public Effect effect(EffectKey key) {
        return rows.getOrDefault(key, Effect.NONE);
    }

    public boolean has(EffectKey key) {
        return rows.containsKey(key);
    }

    public SortedMap<EffectKey, Effect> rows() {
        return rows;
    }

    public static EffectTable parse(String text) {
        val rows = new TreeMap<EffectKey, Effect>();
        for (val line : text.split("\\R")) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            val colon = line.indexOf(':');
            rows.put(EffectKey.parse(line.substring(0, colon)), Effect.parse(line.substring(colon + 1)));
        }
        return new EffectTable(rows);
    }

    public String format() {
        val out = new StringBuilder(HEADER);
        rows.forEach((key, effect) -> out.append(key).append(": ").append(effect).append('\n'));
        return out.toString();
    }
}
