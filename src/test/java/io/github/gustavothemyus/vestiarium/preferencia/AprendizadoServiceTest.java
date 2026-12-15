package io.github.gustavothemyus.vestiarium.preferencia;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** RN-22: de quais pares de cores um look aprende. */
class AprendizadoServiceTest {

    @Test
    void pegaCadaParDeCoresDiferentesEntrePecasDiferentesUmaVezSo() {
        Map<Long, List<Long>> look = new LinkedHashMap<>();
        look.put(1L, List.of(10L, 20L)); // blusa com cor secundária
        look.put(2L, List.of(20L));      // calça
        look.put(3L, List.of(30L));      // tênis

        List<long[]> pares = AprendizadoService.paresDeCores(look);

        // 10-20, 10-30, 20-30; o par 20-20 (mesma cor em duas peças) não conta
        assertEquals(3, pares.size());
        assertArrayEquals(new long[]{10, 20}, pares.get(0));
        assertArrayEquals(new long[]{10, 30}, pares.get(1));
        assertArrayEquals(new long[]{20, 30}, pares.get(2));
    }

    @Test
    void pecaSemCorNaoGeraPar() {
        Map<Long, List<Long>> look = new LinkedHashMap<>();
        look.put(1L, List.of(10L));
        look.put(2L, List.of());

        assertEquals(0, AprendizadoService.paresDeCores(look).size());
    }
}
