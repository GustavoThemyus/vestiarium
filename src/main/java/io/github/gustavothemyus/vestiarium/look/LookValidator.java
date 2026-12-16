package io.github.gustavothemyus.vestiarium.look;

import io.github.gustavothemyus.vestiarium.piece.PieceSummary;
import io.github.gustavothemyus.vestiarium.piece.Slot;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;

/** Dominio puro das regras de composicao (RN-01 a RN-04). Sem banco, para teste unitario rapido. */
public final class LookValidator {

    public static final int MAX_ACCESSORIES = 3;

    private LookValidator() {
    }

    public static void validate(List<PieceSummary> pieces) {
        // RN-04: nenhuma peca aparece duas vezes.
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

        // RN-02: peca unica ocupa TOPO e BASE, que ficam bloqueados enquanto ela estiver no look.
        if (onlyOne > 0 && (top > 0 || base > 0)) {
            fail("LOOK_ONE_PIECE_BLOCKS", "Peça única ocupa topo e base: tire a parte de cima e a de baixo", "pieceIds");
        }
        // RN-03: no maximo uma peca por slot; ate tres acessorios. Bolsa e acessorio sao slots separados.
        for (Slot s : Slot.values()) {
            int n = bySlot.getOrDefault(s, 0);
            if (s == Slot.ACESSORIO) {
                if (n > MAX_ACCESSORIES) {
                    fail("LOOK_TOO_MANY_ACCESSORIES", "No máximo 3 acessórios por look", "pieceIds");
                }
            } else if (n > 1) {
                fail("LOOK_DUPLICATE_SLOT", "Só cabe uma peça em " + label(s), "pieceIds");
            }
        }
        // RN-01: minimo TOPO + BASE + CALCADO, ou PECA_UNICA + CALCADO.
        if (onlyOne == 0 && (top == 0 || base == 0)) {
            fail("LOOK_INCOMPLETE", "Falta parte de cima e parte de baixo (ou uma peça única)", "pieceIds");
        }
        if (bySlot.getOrDefault(Slot.CALCADO, 0) == 0) {
            fail("LOOK_INCOMPLETE", "Falta o calçado", "pieceIds");
        }
    }

    /** Ordem da colagem vertical (RF-19): topo, base, calcado, com a terceira peca ao lado. */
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
