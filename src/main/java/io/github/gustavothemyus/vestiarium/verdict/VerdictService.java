package io.github.gustavothemyus.vestiarium.verdict;

import io.github.gustavothemyus.vestiarium.piece.PieceSummary;
import io.github.gustavothemyus.vestiarium.piece.PieceService;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** RF-21: o que ela decide sobre um par de pecas vale mais que a regra de cor (RN-21, usado na Fase 3). */
@Service
public class VerdictService {

    private final VerdictRepository repo;
    private final PieceService pieces;

    public VerdictService(VerdictRepository repo, PieceService pieces) {
        this.repo = repo;
        this.pieces = pieces;
    }

    @Transactional
    public VerdictResponse register(Long userId, VerdictRequest req) {
        if (req.pieceAId().equals(req.pieceBId())) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "VERDICT_SAME_PIECE",
                    "Escolha duas peças diferentes", "pieceBId");
        }
        Long lesser = Math.min(req.pieceAId(), req.pieceBId());
        Long greater = Math.max(req.pieceAId(), req.pieceBId());
        if (pieces.summaries(userId, List.of(lesser, greater)).size() != 2) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "PIECE_NOT_FOUND", "Peça não encontrada", "pieceAId");
        }
        Long id = repo.save(userId, lesser, greater, req.verdict());
        return build(userId, List.of(new VerdictRepository.Row(id, lesser, greater, req.verdict()))).get(0);
    }

    @Transactional(readOnly = true)
    public List<VerdictResponse> list(Long userId, Long pieceId) {
        return build(userId, repo.list(userId, pieceId));
    }

    @Transactional
    public void removeItem(Long userId, Long id) {
        if (repo.removeItem(userId, id) == 0) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "VERDICT_NOT_FOUND", "Veredito não encontrado", null);
        }
    }

    private List<VerdictResponse> build(Long userId, List<VerdictRepository.Row> rows) {
        var ids = rows.stream().flatMap(l -> java.util.stream.Stream.of(l.pieceAId(), l.pieceBId())).distinct().toList();
        Map<Long, PieceSummary> byId = pieces.summaries(userId, ids).stream()
                .collect(Collectors.toMap(PieceSummary::id, Function.identity()));
        return rows.stream().map(l -> new VerdictResponse(l.id(), byId.get(l.pieceAId()), byId.get(l.pieceBId()),
                l.verdict())).toList();
    }
}
