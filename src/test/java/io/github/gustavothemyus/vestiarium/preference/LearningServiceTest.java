package io.github.gustavothemyus.vestiarium.preference;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** RN-22: de quais pares de cores um look aprende. */
class LearningServiceTest {

    @Test
    void takesEachDistinctColorPairOnce() {
        Map<Long, List<Long>> look = new LinkedHashMap<>();
        look.put(1L, List.of(10L, 20L)); // blusa com cor secundária
        look.put(2L, List.of(20L));      // calça
        look.put(3L, List.of(30L));      // tênis

        List<long[]> pairs = LearningService.colorPairs(look);

        // 10-20, 10-30, 20-30; o par 20-20 (mesma cor em duas peças) não conta
        assertEquals(3, pairs.size());
        assertArrayEquals(new long[]{10, 20}, pairs.get(0));
        assertArrayEquals(new long[]{10, 30}, pairs.get(1));
        assertArrayEquals(new long[]{20, 30}, pairs.get(2));
    }

    @Test
    void pieceWithoutColorMakesNoPair() {
        Map<Long, List<Long>> look = new LinkedHashMap<>();
        look.put(1L, List.of(10L));
        look.put(2L, List.of());

        assertEquals(0, LearningService.colorPairs(look).size());
    }
}
