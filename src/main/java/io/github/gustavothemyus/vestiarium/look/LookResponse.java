package io.github.gustavothemyus.vestiarium.look;

import io.github.gustavothemyus.vestiarium.piece.PieceSummary;
import java.time.LocalDateTime;
import java.util.List;

public record LookResponse(Long id, String name, boolean favorite, boolean incomplete, List<Long> occasionIds,
                           List<PieceSummary> items, LocalDateTime createdOn) {
}
