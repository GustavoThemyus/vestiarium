package io.github.gustavothemyus.vestiarium.ocasiao;

import io.github.gustavothemyus.vestiarium.catalogo.CatalogoService;
import io.github.gustavothemyus.vestiarium.catalogo.TipoCatalogo;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OcasiaoService {

    private final OcasiaoRepository repo;
    private final CatalogoService catalogo;

    public OcasiaoService(OcasiaoRepository repo, CatalogoService catalogo) {
        this.repo = repo;
        this.catalogo = catalogo;
    }

    @Transactional(readOnly = true)
    public List<OcasiaoResposta> listar(Long usuarioId, boolean incluirInativas) {
        return repo.listar(usuarioId, incluirInativas);
    }

    @Transactional
    public OcasiaoResposta criar(Long usuarioId, OcasiaoRequest req) {
        List<Long> proibidas = validarCategorias(usuarioId, req);
        Long id;
        try {
            id = repo.inserir(usuarioId, req);
        } catch (DuplicateKeyException e) {
            throw duplicada();
        }
        repo.substituirProibidas(id, proibidas);
        return repo.buscar(usuarioId, id).orElseThrow();
    }

    @Transactional
    public OcasiaoResposta atualizar(Long usuarioId, Long id, OcasiaoRequest req) {
        List<Long> proibidas = validarCategorias(usuarioId, req);
        try {
            if (repo.atualizar(usuarioId, id, req) == 0) {
                throw naoEncontrada();
            }
        } catch (DuplicateKeyException e) {
            throw duplicada();
        }
        repo.substituirProibidas(id, proibidas);
        return repo.buscar(usuarioId, id).orElseThrow();
    }

    /** RN-25: ocasiao tambem so e desativada, nunca apagada. */
    @Transactional
    public OcasiaoResposta definirAtivo(Long usuarioId, Long id, boolean ativo) {
        if (repo.definirAtivo(usuarioId, id, ativo) == 0) {
            throw naoEncontrada();
        }
        return repo.buscar(usuarioId, id).orElseThrow();
    }

    private List<Long> validarCategorias(Long usuarioId, OcasiaoRequest req) {
        List<Long> ids = req.categoriasProibidasIds() == null ? List.of()
                : req.categoriasProibidasIds().stream().distinct().toList();
        for (Long c : ids) {
            // categoria desativada pode continuar proibida: idAtual = c libera esse caso
            catalogo.validarReferencia(TipoCatalogo.CATEGORIA, usuarioId, c, c, "categoriasProibidasIds");
        }
        return ids;
    }

    private static NegocioException duplicada() {
        return new NegocioException(HttpStatus.CONFLICT, "OCASIAO_DUPLICADA",
                "Já existe uma ocasião com esse nome", "nome");
    }

    private static NegocioException naoEncontrada() {
        return new NegocioException(HttpStatus.NOT_FOUND, "OCASIAO_NAO_ENCONTRADA", "Ocasião não encontrada", null);
    }
}
