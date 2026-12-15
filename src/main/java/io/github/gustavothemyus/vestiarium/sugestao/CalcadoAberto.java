package io.github.gustavothemyus.vestiarium.sugestao;

import java.text.Normalizer;
import java.util.Set;

/**
 * "Exige calçado fechado" (RN-10) precisa saber qual calçado é aberto. A categoria ainda não tem esse atributo,
 * então reconhecemos pelo nome. Categoria criada por ela com outro nome conta como fechada.
 */
public final class CalcadoAberto {

    private static final Set<String> NOMES = Set.of("sandalia", "chinelo", "rasteira", "rasteirinha", "papete",
            "tamanco", "slide", "havaianas", "mule", "peep toe");

    private CalcadoAberto() {
    }

    public static boolean porNome(String nomeDaCategoria) {
        if (nomeDaCategoria == null) {
            return false;
        }
        String n = Normalizer.normalize(nomeDaCategoria, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase().trim();
        return NOMES.stream().anyMatch(n::contains);
    }
}
