package io.github.gustavothemyus.vestiarium.stats;

import io.github.gustavothemyus.vestiarium.piece.Slot;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StatsService {

    private final JdbcClient jdbc;

    public StatsService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Sorts by most used; with {@code neverOnly}, lists just the ones that never left the wardrobe. */
    @Transactional(readOnly = true)
    public StatsResponse calculate(Long userId, boolean neverOnly) {
        List<StatsResponse.Item> all = jdbc.sql(
                        "SELECT id, nome, categoria_id, slot, cor_primaria_id, foto_url, vezes_usada, ultimo_uso "
                                + "FROM peca WHERE usuario_id = :u ORDER BY vezes_usada DESC, ultimo_uso DESC NULLS LAST, id")
                .param("u", userId)
                .query((rs, i) -> new StatsResponse.Item(rs.getLong("id"), rs.getString("nome"),
                        (Long) rs.getObject("categoria_id"), Slot.valueOf(rs.getString("slot")),
                        (Long) rs.getObject("cor_primaria_id"), rs.getString("foto_url"), rs.getInt("vezes_usada"),
                        rs.getObject("ultimo_uso", LocalDate.class), rs.getInt("vezes_usada") == 0))
                .list();
        int never = (int) all.stream().filter(StatsResponse.Item::neverUsed).count();
        int usages = all.stream().mapToInt(StatsResponse.Item::timesUsed).sum();
        var items = neverOnly ? all.stream().filter(StatsResponse.Item::neverUsed).toList() : all;
        return new StatsResponse(all.size(), never, usages, items);
    }
}
