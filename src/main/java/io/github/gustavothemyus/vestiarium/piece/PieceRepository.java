package io.github.gustavothemyus.vestiarium.piece;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PieceRepository extends JpaRepository<Piece, Long>, JpaSpecificationExecutor<Piece> {

    Optional<Piece> findByIdAndUserId(Long id, Long userId);
}
