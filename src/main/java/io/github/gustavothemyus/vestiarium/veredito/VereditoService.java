package io.github.gustavothemyus.vestiarium.veredito;

import io.github.gustavothemyus.vestiarium.peca.PecaResumo;
import io.github.gustavothemyus.vestiarium.peca.PecaService;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** RF-21: o que ela decide sobre um par de pecas vale mais que a regra de cor (RN-21, usado na Fase 3). */
@Service
public class VereditoService {

    private final VereditoRepository repo;
    private final PecaService pecas;

    public VereditoService(VereditoRepository repo, PecaService pecas) {
        this.repo = repo;
        this.pecas = pecas;
    }

    @Transactional
    public VereditoResposta registrar(Long usuarioId, VereditoRequest req) {
        if (req.pecaAId().equals(req.pecaBId())) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_ENTITY, "VEREDITO_MESMA_PECA",
                    "Escolha duas peças diferentes", "pecaBId");
        }
        Long menor = Math.min(req.pecaAId(), req.pecaBId());
        Long maior = Math.max(req.pecaAId(), req.pecaBId());
        if (pecas.resumos(usuarioId, List.of(menor, maior)).size() != 2) {
            throw new NegocioException(HttpStatus.NOT_FOUND, "PECA_NAO_ENCONTRADA", "Peça não encontrada", "pecaAId");
        }
        Long id = repo.gravar(usuarioId, menor, maior, req.veredito());
        return montar(usuarioId, List.of(new VereditoRepository.Linha(id, menor, maior, req.veredito()))).get(0);
    }

    @Transactional(readOnly = true)
    public List<VereditoResposta> listar(Long usuarioId, Long pecaId) {
        return montar(usuarioId, repo.listar(usuarioId, pecaId));
    }

    @Transactional
    public void remover(Long usuarioId, Long id) {
        if (repo.remover(usuarioId, id) == 0) {
            throw new NegocioException(HttpStatus.NOT_FOUND, "VEREDITO_NAO_ENCONTRADO", "Veredito não encontrado", null);
        }
    }

    private List<VereditoResposta> montar(Long usuarioId, List<VereditoRepository.Linha> linhas) {
        var ids = linhas.stream().flatMap(l -> java.util.stream.Stream.of(l.pecaAId(), l.pecaBId())).distinct().toList();
        Map<Long, PecaResumo> porId = pecas.resumos(usuarioId, ids).stream()
                .collect(Collectors.toMap(PecaResumo::id, Function.identity()));
        return linhas.stream().map(l -> new VereditoResposta(l.id(), porId.get(l.pecaAId()), porId.get(l.pecaBId()),
                l.veredito())).toList();
    }
}
