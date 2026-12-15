package io.github.gustavothemyus.vestiarium.sugestao;

import io.github.gustavothemyus.vestiarium.shared.Veredito;
import java.util.Map;
import java.util.Set;

/** Preferência dela em dois níveis (RN-21): par de cores vale para o guarda-roupa todo, par de peças só para as duas. */
public record Gosto(Map<Par, Veredito> cores, Map<Par, Veredito> pecas, Map<Long, String> nomesDeCor,
                    Set<Par> aprendidas, Map<Par, Integer> pesos) {

    /** Sem aprendizado: só o que ela marcou. */
    public Gosto(Map<Par, Veredito> cores, Map<Par, Veredito> pecas, Map<Long, String> nomesDeCor) {
        this(cores, pecas, nomesDeCor, Set.of(), Map.of());
    }

    /** Par sem ordem: (A,B) e (B,A) são o mesmo. */
    public record Par(long a, long b) {
        public static Par de(long x, long y) {
            return new Par(Math.min(x, y), Math.max(x, y));
        }
    }

    public static Gosto vazio() {
        return new Gosto(Map.of(), Map.of(), Map.of());
    }

    String nomeDaCor(Long id) {
        return nomesDeCor.getOrDefault(id, "cor");
    }
}
