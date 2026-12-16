package io.github.gustavothemyus.vestiarium.occasion;

import java.util.List;

public record OccasionResponse(Long id, String name, int minimumFormality, boolean requiresClosedFootwear, ThermalEnvironment thermalEnvironment,
                              boolean active,
                              List<Long> bannedCategoryIds) {
}
