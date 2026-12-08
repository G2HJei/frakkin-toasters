package xyz.zlatanov.frakkintoasters.backend.journal;

import lombok.val;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ValueCodecTest {

    private final ValueCodec codec = new JournalCodec().values();

    // as the projections have them: a null list of cards says they are hidden, an empty one that there are none
    private record Sample(int count, long total, boolean flag, Integer seat, List<String> shown, List<String> hidden,
                          Set<String> names, Map<String, Integer> byName, String text) {
    }

    @Test
    void aComponentAtTheEmptyValueOfItsTypeIsLeftOutAndReadsAsThatValue() {
        val empty = new Sample(0, 0L, false, null, List.of(), null, Set.of(), Map.of(), null);

        val json = codec.write(empty, Sample.class);

        assertEquals("{\"hidden\":null}", JournalCodec.stringify(json));
        assertEquals(empty, codec.read(json, Sample.class));
    }

    @Test
    void anyOtherValueIsWritten() {
        val full = new Sample(2, 3L, true, 0, List.of("a"), List.of(), Set.of("b"), Map.of("c", 1), "");

        val json = codec.write(full, Sample.class);

        assertEquals("{\"count\":2,\"total\":3,\"flag\":true,\"seat\":0,\"shown\":[\"a\"],\"names\":[\"b\"],"
                + "\"byName\":{\"c\":1},\"text\":\"\"}", JournalCodec.stringify(json));
        assertEquals(full, codec.read(json, Sample.class));
    }

    @Test
    void aRowThatWritesEveryComponentReadsTheSame() {
        val json = JournalCodec.parse("{\"count\":0,\"total\":0,\"flag\":false,\"seat\":null,\"shown\":[],\"hidden\":null,"
                + "\"names\":[],\"byName\":{},\"text\":null}");

        assertEquals(new Sample(0, 0L, false, null, List.of(), null, Set.of(), Map.of(), null), codec.read(json, Sample.class));
    }
}
