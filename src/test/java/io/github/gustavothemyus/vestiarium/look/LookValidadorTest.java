package io.github.gustavothemyus.vestiarium.look;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.gustavothemyus.vestiarium.peca.PecaResumo;
import io.github.gustavothemyus.vestiarium.peca.Slot;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Uma regra por teste, sem banco (RNF-10). */
class LookValidadorTest {

    private static long seq = 1;

    private static PecaResumo peca(Slot slot) {
        return new PecaResumo(seq++, "p" + seq, slot, null, null, null, true);
    }

    private static List<PecaResumo> look(Slot... slots) {
        var l = new ArrayList<PecaResumo>();
        for (Slot s : slots) {
            l.add(peca(s));
        }
        return l;
    }

    private static String codigo(List<PecaResumo> pecas) {
        return assertThrows(NegocioException.class, () -> LookValidador.validar(pecas)).getCodigo();
    }

    @Test
    void rn01TopoBaseECalcadoSaoValidos() {
        assertDoesNotThrow(() -> LookValidador.validar(look(Slot.TOPO, Slot.BASE, Slot.CALCADO)));
    }

    @Test
    void rn01PecaUnicaECalcadoSaoValidos() {
        assertDoesNotThrow(() -> LookValidador.validar(look(Slot.PECA_UNICA, Slot.CALCADO)));
    }

    @Test
    void rn01SemCalcadoNaoValida() {
        assertEquals("LOOK_INCOMPLETO", codigo(look(Slot.TOPO, Slot.BASE)));
    }

    @Test
    void rn01SemBaseNaoValida() {
        assertEquals("LOOK_INCOMPLETO", codigo(look(Slot.TOPO, Slot.CALCADO)));
    }

    @Test
    void rn02PecaUnicaBloqueiaTopoEBase() {
        assertEquals("LOOK_PECA_UNICA_BLOQUEIA", codigo(look(Slot.PECA_UNICA, Slot.TOPO, Slot.CALCADO)));
        assertEquals("LOOK_PECA_UNICA_BLOQUEIA", codigo(look(Slot.PECA_UNICA, Slot.BASE, Slot.CALCADO)));
    }

    @Test
    void rn03UmaTerceiraPecaUmaBolsaTresAcessorios() {
        assertDoesNotThrow(() -> LookValidador.validar(look(Slot.TOPO, Slot.BASE, Slot.CALCADO, Slot.TERCEIRA_PECA,
                Slot.BOLSA, Slot.ACESSORIO, Slot.ACESSORIO, Slot.ACESSORIO)));
        assertEquals("LOOK_SLOT_DUPLICADO",
                codigo(look(Slot.TOPO, Slot.BASE, Slot.CALCADO, Slot.TERCEIRA_PECA, Slot.TERCEIRA_PECA)));
        assertEquals("LOOK_SLOT_DUPLICADO", codigo(look(Slot.TOPO, Slot.BASE, Slot.CALCADO, Slot.BOLSA, Slot.BOLSA)));
    }

    @Test
    void rn03QuartoAcessorioEBarrado() {
        assertEquals("LOOK_ACESSORIOS_DEMAIS", codigo(look(Slot.TOPO, Slot.BASE, Slot.CALCADO, Slot.ACESSORIO,
                Slot.ACESSORIO, Slot.ACESSORIO, Slot.ACESSORIO)));
    }

    @Test
    void rn03BolsaNaoContaComoAcessorio() {
        // Tres acessorios e uma bolsa cabem juntos: sao slots separados.
        assertDoesNotThrow(() -> LookValidador.validar(look(Slot.PECA_UNICA, Slot.CALCADO, Slot.BOLSA,
                Slot.ACESSORIO, Slot.ACESSORIO, Slot.ACESSORIO)));
    }

    @Test
    void rn04PecaRepetidaEBarrada() {
        var topo = peca(Slot.TOPO);
        var l = new ArrayList<>(look(Slot.BASE, Slot.CALCADO));
        l.add(topo);
        l.add(topo);
        assertEquals("LOOK_PECA_REPETIDA", codigo(l));
    }

    @Test
    void colagemSegueTopoBaseCalcadoComTerceiraPecaDepois() {
        assertEquals(0, LookValidador.ordemDaColagem(Slot.TOPO));
        assertEquals(0, LookValidador.ordemDaColagem(Slot.PECA_UNICA));
        assertEquals(1, LookValidador.ordemDaColagem(Slot.BASE));
        assertEquals(2, LookValidador.ordemDaColagem(Slot.CALCADO));
        assertEquals(3, LookValidador.ordemDaColagem(Slot.TERCEIRA_PECA));
    }
}
