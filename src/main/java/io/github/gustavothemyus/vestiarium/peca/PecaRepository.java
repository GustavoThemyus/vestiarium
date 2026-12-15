package io.github.gustavothemyus.vestiarium.peca;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PecaRepository extends JpaRepository<Peca, Long>, JpaSpecificationExecutor<Peca> {

    Optional<Peca> findByIdAndUsuarioId(Long id, Long usuarioId);
}
