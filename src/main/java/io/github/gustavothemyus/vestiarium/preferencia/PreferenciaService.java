package io.github.gustavothemyus.vestiarium.preferencia;

import io.github.gustavothemyus.vestiarium.catalogo.CatalogoRepository;
import io.github.gustavothemyus.vestiarium.catalogo.TipoCatalogo;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** RF-32 (marcar gosta ou não gosta entre duas cores) e RF-34 (ver e apagar, inclusive as aprendidas). */
@Service
public class PreferenciaService {

    private final PreferenciaCorRepository repo;
    private final CatalogoRepository catalogos;

    public PreferenciaService(PreferenciaCorRepository repo, CatalogoRepository catalogos) {
        this.repo = repo;
        this.catalogos = catalogos;
    }

    @Transactional(readOnly = true)
    public PreferenciasResposta listar(Long usuarioId) {
        return new PreferenciasResposta(
                repo.listar(usuarioId).stream().map(l -> new PreferenciasResposta.Preferencia(l.id(), l.corAId(),
                        l.corBId(), l.veredito(), l.peso(), l.origem())).toList(),
                repo.observacoes(usuarioId).stream().map(o -> new PreferenciasResposta.Observacao(o.corAId(),
                        o.corBId(), o.peso())).toList());
    }

    @Transactional
    public PreferenciasResposta.Preferencia marcar(Long usuarioId, PreferenciaRequest req) {
        if (req.corAId().equals(req.corBId())) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_ENTITY, "PREFERENCIA_MESMA_COR",
                    "Escolha duas cores diferentes", "corBId");
        }
        for (Long id : List.of(req.corAId(), req.corBId())) {
            if (!catalogos.existe(TipoCatalogo.COR, usuarioId, id, false)) {
                throw new NegocioException(HttpStatus.NOT_FOUND, "COR_NAO_ENCONTRADA", "Cor não encontrada", "corAId");
            }
        }
        Long id = repo.gravarManual(usuarioId, req.corAId(), req.corBId(), req.veredito());
        var l = repo.buscar(usuarioId, id).orElseThrow();
        return new PreferenciasResposta.Preferencia(l.id(), l.corAId(), l.corBId(), l.veredito(), l.peso(), l.origem());
    }

    /** Apagar uma aprendida zera a contagem do par, para ela não voltar sozinha no próximo uso. */
    @Transactional
    public void remover(Long usuarioId, Long id) {
        var l = repo.buscar(usuarioId, id).orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND,
                "PREFERENCIA_NAO_ENCONTRADA", "Preferência não encontrada", null));
        repo.remover(usuarioId, id);
        if (l.origem() == OrigemPreferencia.APRENDIDA) {
            repo.zerarAfinidade(usuarioId, l.corAId(), l.corBId());
        }
    }
}
