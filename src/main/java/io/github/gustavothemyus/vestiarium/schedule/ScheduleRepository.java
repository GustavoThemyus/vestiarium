package io.github.gustavothemyus.vestiarium.schedule;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ScheduleRepository {

    public record Row(Long id, LocalDate date, Long lookId) {
    }

    private final JdbcClient jdbc;

    public ScheduleRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Row> entre(Long userId, LocalDate from, LocalDate to) {
        return jdbc.sql("SELECT id, data, look_id FROM agenda WHERE usuario_id = :u AND data BETWEEN :de AND :ate "
                        + "ORDER BY data")
                .param("u", userId).param("de", from).param("ate", to)
                .query((rs, i) -> new Row(rs.getLong(1), rs.getObject(2, LocalDate.class), rs.getLong(3))).list();
    }

    public Long save(Long userId, LocalDate date, Long lookId) {
        return jdbc.sql("INSERT INTO agenda (usuario_id, data, look_id) VALUES (:u, :d, :l) "
                        + "ON CONFLICT (usuario_id, data) DO UPDATE SET look_id = EXCLUDED.look_id RETURNING id")
                .param("u", userId).param("d", date).param("l", lookId).query(Long.class).single();
    }

    public void replaceOccasions(Long scheduleId, Collection<Long> occasionIds) {
        jdbc.sql("DELETE FROM agenda_ocasiao WHERE agenda_id = :a").param("a", scheduleId).update();
        for (Long o : occasionIds) {
            jdbc.sql("INSERT INTO agenda_ocasiao (agenda_id, ocasiao_id) VALUES (:a, :o)")
                    .param("a", scheduleId).param("o", o).update();
        }
    }

    public Map<Long, List<Long>> occasions(Collection<Long> scheduleIds) {
        Map<Long, List<Long>> map = new HashMap<>();
        if (scheduleIds.isEmpty()) {
            return map;
        }
        jdbc.sql("SELECT agenda_id, ocasiao_id FROM agenda_ocasiao WHERE agenda_id IN (:ids) ORDER BY ocasiao_id")
                .param("ids", scheduleIds)
                .query((rs, i) -> Map.entry(rs.getLong(1), rs.getLong(2))).list()
                .forEach(e -> map.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue()));
        return map;
    }

    public int removeItem(Long userId, LocalDate date) {
        return jdbc.sql("DELETE FROM agenda WHERE usuario_id = :u AND data = :d")
                .param("u", userId).param("d", date).update();
    }

    public long countOccasions(Long userId, Collection<Long> ids) {
        if (ids.isEmpty()) {
            return 0;
        }
        return jdbc.sql("SELECT count(*) FROM ocasiao WHERE usuario_id = :u AND id IN (:ids)")
                .param("u", userId).param("ids", ids).query(Long.class).single();
    }
}
