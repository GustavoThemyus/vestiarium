package io.github.gustavothemyus.vestiarium.look;

import io.github.gustavothemyus.vestiarium.shared.Lang;
import io.github.gustavothemyus.vestiarium.piece.PieceSummary;
import io.github.gustavothemyus.vestiarium.piece.Slot;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;

/** Pure domain of the composition rules (RN-01 to RN-04). No database, for fast unit tests. */
public final class LookValidator {

    public static final int MAX_ACCESSORIES = 3;

    private LookValidator() {
    }

    public static void validate(List<PieceSummary> pieces) {
        // RN-04: no piece appears twice.
        Set<Long> seen = new HashSet<>();
        for (PieceSummary p : pieces) {
            if (!seen.add(p.id())) {
                fail("LOOK_REPEATED_PIECE", "A mesma peça não pode aparecer duas vezes no look", "pieceIds");
            }
        }

        Map<Slot, Integer> bySlot = new EnumMap<>(Slot.class);
        for (PieceSummary p : pieces) {
            bySlot.merge(p.slot(), 1, Integer::sum);
        }
        int top = bySlot.getOrDefault(Slot.TOPO, 0);
        int base = bySlot.getOrDefault(Slot.BASE, 0);
        int onlyOne = bySlot.getOrDefault(Slot.PECA_UNICA, 0);

        // RN-02: a one-piece takes TOPO and BASE, which stay blocked while it is in the look.
        if (onlyOne > 0 && (top > 0 || base > 0)) {
            fail("LOOK_ONE_PIECE_BLOCKS", "Peça única ocupa topo e base: tire a parte de cima e a de baixo", "pieceIds");
        }
        // RN-03: at most one piece per slot; up to three accessories. Bag and accessory are separate slots.
        for (Slot s : Slot.values()) {
            int n = bySlot.getOrDefault(s, 0);
            if (s == Slot.ACESSORIO) {
                if (n > MAX_ACCESSORIES) {
                    fail("LOOK_TOO_MANY_ACCESSORIES", "No máximo 3 acessórios por look", "pieceIds");
                }
            } else if (n > 1) {
                fail("LOOK_DUPLICATE_SLOT", Lang.t("Só cabe uma peça em {0}", Lang.t(label(s))), "pieceIds");
            }
        }
        // RN-01: at least TOPO + BASE + CALCADO, or PECA_UNICA + CALCADO.
        if (onlyOne == 0 && (top == 0 || base == 0)) {
            fail("LOOK_INCOMPLETE", "Falta parte de cima e parte de baixo (ou uma peça única)", "pieceIds");
        }
        if (bySlot.getOrDefault(Slot.CALCADO, 0) == 0) {
            fail("LOOK_INCOMPLETE", "Falta o calçado", "pieceIds");
        }
    }

    /** Order of the vertical collage (RF-19): top, bottom, footwear, with the third piece on the side. */
    public static int collageOrder(Slot s) {
        return switch (s) {
            case TOPO, PECA_UNICA -> 0;
            case BASE -> 1;
            case CALCADO -> 2;
            case TERCEIRA_PECA -> 3;
            case BOLSA -> 4;
            case ACESSORIO -> 5;
        };
    }

    static String label(Slot s) {
        return switch (s) {
            case TOPO -> "parte de cima";
            case BASE -> "parte de baixo";
            case PECA_UNICA -> "peça única";
            case TERCEIRA_PECA -> "terceira peça";
            case CALCADO -> "calçado";
            case BOLSA -> "bolsa";
            case ACESSORIO -> "acessório";
        };
    }

    private static void fail(String code, String message, String field) {
        throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, code, message, field);
    }
}
