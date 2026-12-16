package io.github.gustavothemyus.vestiarium.tag;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TagRepository extends JpaRepository<Tag, Long> {

    List<Tag> findByUserIdOrderByNameAsc(Long userId);

    Optional<Tag> findByUserIdAndNameIgnoreCase(Long userId, String name);

    List<Tag> findByUserIdAndNameContainingIgnoreCase(Long userId, String snippet);

    long countByUserIdAndIdIn(Long userId, Collection<Long> ids);
}
