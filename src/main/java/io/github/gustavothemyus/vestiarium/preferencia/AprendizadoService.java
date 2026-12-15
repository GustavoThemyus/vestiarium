package io.github.gustavothemyus.vestiarium.preferencia;

import io.github.gustavothemyus.vestiarium.shared.Veredito;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * RN-22: aprende por contagem, sem modelo treinado. Look usado soma 1 a cada par de cores; recusa tira 1.
 * Com {@value #CONFIRMACOES_PARA_APRENDER} confirmações o par vira preferência positiva APRENDIDA.
 * Preferência MANUAL nunca é alterada (RN-21, RN-23) e recusa nunca cria "não gosta" sozinha.
 */
@Service
public class AprendizadoService {

    public static final int CONFIRMACOES_PARA_APRENDER = 3;
    /** Limite inferior da contagem, para uma sequência de recusas não exigir dezenas de usos para recuperar. */
    public static final int PISO = -5;

    private final PreferenciaCorRepository repo;

    public AprendizadoService(PreferenciaCorRepository repo) {
        this.repo = repo;
    }

    /** O look foi usado: cada par de cores dele ganha 1. */
    @Transactional
    public void confirmar(Long usuarioId, Collection<Long> pecaIds) {
        aplicar(usuarioId, pecaIds, +1);
    }

    /** O look sugerido foi recusado: cada par de cores dele perde 1. */
    @Transactional
    public void recusar(Long usuarioId, Collection<Long> pecaIds) {
        aplicar(usuarioId, pecaIds, -1);
    }

    private void aplicar(Long usuarioId, Collection<Long> pecaIds, int delta) {
        for (long[] par : paresDeCores(usuarioId, pecaIds)) {
            Optional<PreferenciaCorRepository.Linha> existente = repo.buscarPorPar(usuarioId, par[0], par[1]);
            if (existente.isPresent() && existente.get().origem() == OrigemPreferencia.MANUAL) {
                continue; // o que ela marcou vale sempre; não conta nem aprende por cima
            }
            int peso = repo.somarAfinidade(usuarioId, par[0], par[1], delta, PISO);
            if (peso >= CONFIRMACOES_PARA_APRENDER) {
                if (existente.isPresent()) {
                    repo.atualizarPeso(usuarioId, existente.get().id(), peso);
                } else {
                    repo.inserir(usuarioId, par[0], par[1], Veredito.COMBINA, peso, OrigemPreferencia.APRENDIDA);
                }
            } else if (existente.isPresent()) {
                repo.remover(usuarioId, existente.get().id()); // caiu abaixo de 3: deixa de ser preferência
            }
        }
    }

    /** Pares de cores diferentes entre peças diferentes, cada par uma vez só por look. */
    static List<long[]> paresDeCores(Map<Long, List<Long>> coresPorPeca) {
        List<List<Long>> listas = new ArrayList<>(coresPorPeca.values());
        Set<String> vistos = new LinkedHashSet<>();
        List<long[]> pares = new ArrayList<>();
        for (int i = 0; i < listas.size(); i++) {
            for (int j = i + 1; j < listas.size(); j++) {
                for (Long x : listas.get(i)) {
                    for (Long y : listas.get(j)) {
                        if (!x.equals(y) && vistos.add(Math.min(x, y) + ":" + Math.max(x, y))) {
                            pares.add(new long[]{Math.min(x, y), Math.max(x, y)});
                        }
                    }
                }
            }
        }
        return pares;
    }

    private List<long[]> paresDeCores(Long usuarioId, Collection<Long> pecaIds) {
        return paresDeCores(repo.coresDasPecas(usuarioId, new LinkedHashSet<>(pecaIds)));
    }
}
