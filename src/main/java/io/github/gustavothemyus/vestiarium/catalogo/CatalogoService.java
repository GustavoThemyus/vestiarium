package io.github.gustavothemyus.vestiarium.catalogo;

import io.github.gustavothemyus.vestiarium.peca.Slot;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;

@Service
public class CatalogoService {

    private static final Pattern HEX = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private final CatalogoRepository repo;

    public CatalogoService(CatalogoRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<CatalogoResposta> listar(TipoCatalogo tipo, Long usuarioId, boolean incluirInativos) {
        return repo.listar(tipo, usuarioId, incluirInativos);
    }

    @Transactional
    public CatalogoResposta criar(TipoCatalogo tipo, Long usuarioId, CatalogoRequest req) {
        CatalogoRequest r = normalizar(tipo, usuarioId, req, true);
        try {
            Long id = repo.inserir(tipo, usuarioId, r);
            return repo.buscar(tipo, usuarioId, id).orElseThrow();
        } catch (DuplicateKeyException e) {
            throw duplicado();
        }
    }

    @Transactional
    public CatalogoResposta atualizar(TipoCatalogo tipo, Long usuarioId, Long id, CatalogoRequest req) {
        CatalogoRequest r = normalizar(tipo, usuarioId, req, false);
        try {
            if (repo.atualizar(tipo, usuarioId, id, r) == 0) {
                throw naoEncontrado();
            }
        } catch (DuplicateKeyException e) {
            throw duplicado();
        }
        return repo.buscar(tipo, usuarioId, id).orElseThrow();
    }

    /**
     * Apaga de vez. RN-25 continua valendo no que ja esta em uso: peca que usa o valor trava a exclusao
     * (e a usuaria desativa em vez de apagar). Sem peca, apaga junto o que dependia so dele.
     */
    @Transactional
    public void excluir(TipoCatalogo tipo, Long usuarioId, Long id) {
        if (!repo.existe(tipo, usuarioId, id, false)) {
            throw naoEncontrado();
        }
        long emUso = repo.contarPecasUsando(tipo, usuarioId, id);
        if (emUso > 0) {
            throw new NegocioException(HttpStatus.CONFLICT, "CATALOGO_EM_USO",
                    "Este valor está em " + emUso + (emUso == 1 ? " peça" : " peças")
                            + ". Desative-o para parar de usar, ou troque nas peças antes de apagar.", null);
        }
        repo.excluir(tipo, usuarioId, id);
    }

    /** Desativar tira o valor das escolhas novas e preserva as pecas antigas (RN-25). */
    @Transactional
    public CatalogoResposta definirAtivo(TipoCatalogo tipo, Long usuarioId, Long id, boolean ativo) {
        if (repo.definirAtivo(tipo, usuarioId, id, ativo) == 0) {
            throw naoEncontrado();
        }
        return repo.buscar(tipo, usuarioId, id).orElseThrow();
    }

    /**
     * Garante que o valor e da usuaria. Valor novo precisa estar ativo; manter o valor que a peca
     * ja tinha e permitido mesmo desativado (RN-25: continua valendo nas pecas antigas).
     */
    @Transactional(readOnly = true)
    public void validarReferencia(TipoCatalogo tipo, Long usuarioId, Long id, Long idAtual, String campo) {
        if (id == null) {
            return;
        }
        boolean mantido = id.equals(idAtual);
        if (!repo.existe(tipo, usuarioId, id, !mantido)) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "CATALOGO_INVALIDO",
                    "Valor de catálogo inexistente ou desativado", campo);
        }
    }

    @Transactional(readOnly = true)
    public CatalogoResposta buscarOuFalhar(TipoCatalogo tipo, Long usuarioId, Long id, String campo) {
        return repo.buscar(tipo, usuarioId, id)
                .orElseThrow(() -> new NegocioException(HttpStatus.BAD_REQUEST, "CATALOGO_INVALIDO",
                        "Valor de catálogo inexistente", campo));
    }

    private CatalogoRequest normalizar(TipoCatalogo tipo, Long usuarioId, CatalogoRequest r, boolean criacao) {
        switch (tipo) {
            case CATEGORIA -> {
                if (r.slotPadrao() == null) {
                    throw invalido("Informe o slot padrão da categoria", "slotPadrao");
                }
                // só calçado pode ser "aberto"; em outro slot o campo não faz sentido
                boolean aberto = r.slotPadrao() == Slot.CALCADO && Boolean.TRUE.equals(r.calcadoAberto());
                return new CatalogoRequest(r.nome(), r.slotPadrao(), null, null, null, aberto);
            }
            case COR -> {
                if (r.hex() == null || !HEX.matcher(r.hex()).matches()) {
                    throw invalido("Informe a cor em hexadecimal, ex.: #1E5BC6", "hex");
                }
            }
            case COMPRIMENTO_MANGA -> {
                if (r.ordem() == null) {
                    if (!criacao) {
                        throw invalido("Informe a ordem do comprimento", "ordem");
                    }
                    return new CatalogoRequest(r.nome(), null, null, null, repo.proximaOrdemManga(usuarioId), null);
                }
            }
            default -> {
            }
        }
        return r;
    }

    private static NegocioException invalido(String msg, String campo) {
        return new NegocioException(HttpStatus.BAD_REQUEST, "VALIDACAO", msg, campo);
    }

    private static NegocioException duplicado() {
        return new NegocioException(HttpStatus.CONFLICT, "CATALOGO_DUPLICADO",
                "Já existe um valor com esse nome", "nome");
    }

    private static NegocioException naoEncontrado() {
        return new NegocioException(HttpStatus.NOT_FOUND, "CATALOGO_NAO_ENCONTRADO",
                "Valor de catálogo não encontrado", null);
    }
}
