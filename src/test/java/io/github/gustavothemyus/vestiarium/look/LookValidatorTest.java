package io.github.gustavothemyus.vestiarium.look;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.gustavothemyus.vestiarium.piece.PieceSummary;
import io.github.gustavothemyus.vestiarium.piece.Slot;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** One rule per test, no database (RNF-10). */
class LookValidatorTest {

    private static long seq = 1;

    private static PieceSummary piece(Slot slot) {
        return new PieceSummary(seq++, "p" + seq, slot, null, null, null, true);
    }

    private static List<PieceSummary> look(Slot... slots) {
        var l = new ArrayList<PieceSummary>();
        for (Slot s : slots) {
            l.add(piece(s));
        }
        return l;
    }

    private static String code(List<PieceSummary> pieces) {
        return assertThrows(BusinessException.class, () -> LookValidator.validate(pieces)).getCode();
    }

    @Test
    void rn01TopBottomAndFootwearAreValid() {
        assertDoesNotThrow(() -> LookValidator.validate(look(Slot.TOPO, Slot.BASE, Slot.CALCADO)));
    }

    @Test
    void rn01OnePieceAndFootwearAreValid() {
        assertDoesNotThrow(() -> LookValidator.validate(look(Slot.PECA_UNICA, Slot.CALCADO)));
    }

    @Test
    void rn01WithoutFootwearIsInvalid() {
        assertEquals("LOOK_INCOMPLETE", code(look(Slot.TOPO, Slot.BASE)));
    }

    @Test
    void rn01WithoutBottomIsInvalid() {
        assertEquals("LOOK_INCOMPLETE", code(look(Slot.TOPO, Slot.CALCADO)));
    }

    @Test
    void rn02OnePieceBlocksTopAndBottom() {
        assertEquals("LOOK_ONE_PIECE_BLOCKS", code(look(Slot.PECA_UNICA, Slot.TOPO, Slot.CALCADO)));
        assertEquals("LOOK_ONE_PIECE_BLOCKS", code(look(Slot.PECA_UNICA, Slot.BASE, Slot.CALCADO)));
    }

    @Test
    void rn03OneLayerOneBagThreeAccessories() {
        assertDoesNotThrow(() -> LookValidator.validate(look(Slot.TOPO, Slot.BASE, Slot.CALCADO, Slot.TERCEIRA_PECA,
                Slot.BOLSA, Slot.ACESSORIO, Slot.ACESSORIO, Slot.ACESSORIO)));
        assertEquals("LOOK_DUPLICATE_SLOT",
                code(look(Slot.TOPO, Slot.BASE, Slot.CALCADO, Slot.TERCEIRA_PECA, Slot.TERCEIRA_PECA)));
        assertEquals("LOOK_DUPLICATE_SLOT", code(look(Slot.TOPO, Slot.BASE, Slot.CALCADO, Slot.BOLSA, Slot.BOLSA)));
    }

    @Test
    void rn03FourthAccessoryIsBlocked() {
        assertEquals("LOOK_TOO_MANY_ACCESSORIES", code(look(Slot.TOPO, Slot.BASE, Slot.CALCADO, Slot.ACESSORIO,
                Slot.ACESSORIO, Slot.ACESSORIO, Slot.ACESSORIO)));
    }

    @Test
    void rn03BagIsNotAnAccessory() {
        // Three accessories and a bag fit together: they are separate slots.
        assertDoesNotThrow(() -> LookValidator.validate(look(Slot.PECA_UNICA, Slot.CALCADO, Slot.BOLSA,
                Slot.ACESSORIO, Slot.ACESSORIO, Slot.ACESSORIO)));
    }

    @Test
    void rn04RepeatedPieceIsBlocked() {
        var top = piece(Slot.TOPO);
        var l = new ArrayList<>(look(Slot.BASE, Slot.CALCADO));
        l.add(top);
        l.add(top);
        assertEquals("LOOK_REPEATED_PIECE", code(l));
    }

    @Test
    void collageOrderIsTopBottomFootwearThenLayer() {
        assertEquals(0, LookValidator.collageOrder(Slot.TOPO));
        assertEquals(0, LookValidator.collageOrder(Slot.PECA_UNICA));
        assertEquals(1, LookValidator.collageOrder(Slot.BASE));
        assertEquals(2, LookValidator.collageOrder(Slot.CALCADO));
        assertEquals(3, LookValidator.collageOrder(Slot.TERCEIRA_PECA));
    }
}
