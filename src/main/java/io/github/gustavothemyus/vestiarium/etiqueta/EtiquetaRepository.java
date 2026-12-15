package io.github.gustavothemyus.vestiarium.etiqueta;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EtiquetaRepository extends JpaRepository<Etiqueta, Long> {

    List<Etiqueta> findByUsuarioIdOrderByNomeAsc(Long usuarioId);

    Optional<Etiqueta> findByUsuarioIdAndNomeIgnoreCase(Long usuarioId, String nome);

    List<Etiqueta> findByUsuarioIdAndNomeContainingIgnoreCase(Long usuarioId, String trecho);

    long countByUsuarioIdAndIdIn(Long usuarioId, Collection<Long> ids);
}
