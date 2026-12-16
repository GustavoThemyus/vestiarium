package io.github.gustavothemyus.vestiarium.catalog;

import io.github.gustavothemyus.vestiarium.piece.Slot;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;

@Service
public class CatalogService {

    private static final Pattern HEX = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private final CatalogRepository repo;

    public CatalogService(CatalogRepository repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<CatalogResponse> list(CatalogType type, Long userId, boolean includeInactiveOnes) {
        return repo.list(type, userId, includeInactiveOnes);
    }

    @Transactional
    public CatalogResponse create(CatalogType type, Long userId, CatalogRequest req) {
        CatalogRequest r = normalize(type, userId, req, true);
        try {
            Long id = repo.insert(type, userId, r);
            return repo.find(type, userId, id).orElseThrow();
        } catch (DuplicateKeyException e) {
            throw duplicateOne();
        }
    }

    @Transactional
    public CatalogResponse update(CatalogType type, Long userId, Long id, CatalogRequest req) {
        CatalogRequest r = normalize(type, userId, req, false);
        try {
            if (repo.update(type, userId, id, r) == 0) {
                throw notFound();
            }
        } catch (DuplicateKeyException e) {
            throw duplicateOne();
        }
        return repo.find(type, userId, id).orElseThrow();
    }

    /**
     * Apaga de vez. RN-25 continua valendo no que ja esta em uso: peca que usa o valor trava a exclusao
     * (e a usuaria desativa em vez de apagar). Sem peca, apaga junto o que dependia so dele.
     */
    @Transactional
    public void remove(CatalogType type, Long userId, Long id) {
        if (!repo.exists(type, userId, id, false)) {
            throw notFound();
        }
        long inUse = repo.countPiecesUsing(type, userId, id);
        if (inUse > 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "CATALOG_IN_USE",
                    "Este valor está em " + inUse + (inUse == 1 ? " peça" : " peças")
                            + ". Desative-o para parar de usar, ou troque nas peças antes de apagar.", null);
        }
        repo.remove(type, userId, id);
    }

    /** Desativar tira o valor das escolhas novas e preserva as pecas antigas (RN-25). */
    @Transactional
    public CatalogResponse setActive(CatalogType type, Long userId, Long id, boolean active) {
        if (repo.setActive(type, userId, id, active) == 0) {
            throw notFound();
        }
        return repo.find(type, userId, id).orElseThrow();
    }

    /**
     * Garante que o valor e da usuaria. Valor novo precisa estar ativo; manter o valor que a peca
     * ja tinha e permitido mesmo desativado (RN-25: continua valendo nas pecas antigas).
     */
    @Transactional(readOnly = true)
    public void validateReference(CatalogType type, Long userId, Long id, Long currentId, String field) {
        if (id == null) {
            return;
        }
        boolean kept = id.equals(currentId);
        if (!repo.exists(type, userId, id, !kept)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "CATALOG_INVALID",
                    "Valor de catálogo inexistente ou desativado", field);
        }
    }

    @Transactional(readOnly = true)
    public CatalogResponse findOrFail(CatalogType type, Long userId, Long id, String field) {
        return repo.find(type, userId, id)
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "CATALOG_INVALID",
                        "Valor de catálogo inexistente", field));
    }

    private CatalogRequest normalize(CatalogType type, Long userId, CatalogRequest r, boolean creation) {
        switch (type) {
            case CATEGORY -> {
                if (r.defaultSlot() == null) {
                    throw invalid("Informe o slot padrão da categoria", "defaultSlot");
                }
                // só calçado pode ser "aberto"; em outro slot o campo não faz sentido
                boolean open = r.defaultSlot() == Slot.CALCADO && Boolean.TRUE.equals(r.openFootwear());
                return new CatalogRequest(r.name(), r.defaultSlot(), null, null, null, open);
            }
            case COLOR -> {
                if (r.hex() == null || !HEX.matcher(r.hex()).matches()) {
                    throw invalid("Informe a cor em hexadecimal, ex.: #1E5BC6", "hex");
                }
            }
            case SLEEVE_LENGTH -> {
                if (r.order() == null) {
                    if (!creation) {
                        throw invalid("Informe a ordem do comprimento", "order");
                    }
                    return new CatalogRequest(r.name(), null, null, null, repo.nextSleeveOrder(userId), null);
                }
            }
            default -> {
            }
        }
        return r;
    }

    private static BusinessException invalid(String msg, String field) {
        return new BusinessException(HttpStatus.BAD_REQUEST, "VALIDATION", msg, field);
    }

    private static BusinessException duplicateOne() {
        return new BusinessException(HttpStatus.CONFLICT, "CATALOG_DUPLICATE",
                "Já existe um valor com esse nome", "name");
    }

    private static BusinessException notFound() {
        return new BusinessException(HttpStatus.NOT_FOUND, "CATALOG_NOT_FOUND",
                "Valor de catálogo não encontrado", null);
    }
}
