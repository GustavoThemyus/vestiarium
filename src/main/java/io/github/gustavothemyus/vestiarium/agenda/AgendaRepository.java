package io.github.gustavothemyus.vestiarium.agenda;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AgendaRepository {

    public record Linha(Long id, LocalDate data, Long lookId) {
    }

    private final JdbcClient jdbc;

    public AgendaRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Linha> entre(Long usuarioId, LocalDate de, LocalDate ate) {
        return jdbc.sql("SELECT id, data, look_id FROM agenda WHERE usuario_id = :u AND data BETWEEN :de AND :ate "
                        + "ORDER BY data")
                .param("u", usuarioId).param("de", de).param("ate", ate)
                .query((rs, i) -> new Linha(rs.getLong(1), rs.getObject(2, LocalDate.class), rs.getLong(3))).list();
    }

    public Long gravar(Long usuarioId, LocalDate data, Long lookId) {
        return jdbc.sql("INSERT INTO agenda (usuario_id, data, look_id) VALUES (:u, :d, :l) "
                        + "ON CONFLICT (usuario_id, data) DO UPDATE SET look_id = EXCLUDED.look_id RETURNING id")
                .param("u", usuarioId).param("d", data).param("l", lookId).query(Long.class).single();
    }

    public void substituirOcasioes(Long agendaId, Collection<Long> ocasiaoIds) {
        jdbc.sql("DELETE FROM agenda_ocasiao WHERE agenda_id = :a").param("a", agendaId).update();
        for (Long o : ocasiaoIds) {
            jdbc.sql("INSERT INTO agenda_ocasiao (agenda_id, ocasiao_id) VALUES (:a, :o)")
                    .param("a", agendaId).param("o", o).update();
        }
    }

    public Map<Long, List<Long>> ocasioes(Collection<Long> agendaIds) {
        Map<Long, List<Long>> mapa = new HashMap<>();
        if (agendaIds.isEmpty()) {
            return mapa;
        }
        jdbc.sql("SELECT agenda_id, ocasiao_id FROM agenda_ocasiao WHERE agenda_id IN (:ids) ORDER BY ocasiao_id")
                .param("ids", agendaIds)
                .query((rs, i) -> Map.entry(rs.getLong(1), rs.getLong(2))).list()
                .forEach(e -> mapa.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).add(e.getValue()));
        return mapa;
    }

    public int remover(Long usuarioId, LocalDate data) {
        return jdbc.sql("DELETE FROM agenda WHERE usuario_id = :u AND data = :d")
                .param("u", usuarioId).param("d", data).update();
    }

    public long contarOcasioes(Long usuarioId, Collection<Long> ids) {
        if (ids.isEmpty()) {
            return 0;
        }
        return jdbc.sql("SELECT count(*) FROM ocasiao WHERE usuario_id = :u AND id IN (:ids)")
                .param("u", usuarioId).param("ids", ids).query(Long.class).single();
    }
}
