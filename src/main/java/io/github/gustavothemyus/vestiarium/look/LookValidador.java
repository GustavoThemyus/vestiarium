package io.github.gustavothemyus.vestiarium.look;

import io.github.gustavothemyus.vestiarium.peca.PecaResumo;
import io.github.gustavothemyus.vestiarium.peca.Slot;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;

/** Dominio puro das regras de composicao (RN-01 a RN-04). Sem banco, para teste unitario rapido. */
public final class LookValidador {

    public static final int MAX_ACESSORIOS = 3;

    private LookValidador() {
    }

    public static void validar(List<PecaResumo> pecas) {
        // RN-04: nenhuma peca aparece duas vezes.
        Set<Long> vistos = new HashSet<>();
        for (PecaResumo p : pecas) {
            if (!vistos.add(p.id())) {
                falhar("LOOK_PECA_REPETIDA", "A mesma peça não pode aparecer duas vezes no look", "pecaIds");
            }
        }

        Map<Slot, Integer> porSlot = new EnumMap<>(Slot.class);
        for (PecaResumo p : pecas) {
            porSlot.merge(p.slot(), 1, Integer::sum);
        }
        int topo = porSlot.getOrDefault(Slot.TOPO, 0);
        int base = porSlot.getOrDefault(Slot.BASE, 0);
        int unica = porSlot.getOrDefault(Slot.PECA_UNICA, 0);

        // RN-02: peca unica ocupa TOPO e BASE, que ficam bloqueados enquanto ela estiver no look.
        if (unica > 0 && (topo > 0 || base > 0)) {
            falhar("LOOK_PECA_UNICA_BLOQUEIA", "Peça única ocupa topo e base: tire a parte de cima e a de baixo", "pecaIds");
        }
        // RN-03: no maximo uma peca por slot; ate tres acessorios. Bolsa e acessorio sao slots separados.
        for (Slot s : Slot.values()) {
            int n = porSlot.getOrDefault(s, 0);
            if (s == Slot.ACESSORIO) {
                if (n > MAX_ACESSORIOS) {
                    falhar("LOOK_ACESSORIOS_DEMAIS", "No máximo 3 acessórios por look", "pecaIds");
                }
            } else if (n > 1) {
                falhar("LOOK_SLOT_DUPLICADO", "Só cabe uma peça em " + rotulo(s), "pecaIds");
            }
        }
        // RN-01: minimo TOPO + BASE + CALCADO, ou PECA_UNICA + CALCADO.
        if (unica == 0 && (topo == 0 || base == 0)) {
            falhar("LOOK_INCOMPLETO", "Falta parte de cima e parte de baixo (ou uma peça única)", "pecaIds");
        }
        if (porSlot.getOrDefault(Slot.CALCADO, 0) == 0) {
            falhar("LOOK_INCOMPLETO", "Falta o calçado", "pecaIds");
        }
    }

    /** Ordem da colagem vertical (RF-19): topo, base, calcado, com a terceira peca ao lado. */
    public static int ordemDaColagem(Slot s) {
        return switch (s) {
            case TOPO, PECA_UNICA -> 0;
            case BASE -> 1;
            case CALCADO -> 2;
            case TERCEIRA_PECA -> 3;
            case BOLSA -> 4;
            case ACESSORIO -> 5;
        };
    }

    static String rotulo(Slot s) {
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

    private static void falhar(String codigo, String mensagem, String campo) {
        throw new NegocioException(HttpStatus.UNPROCESSABLE_ENTITY, codigo, mensagem, campo);
    }
}
