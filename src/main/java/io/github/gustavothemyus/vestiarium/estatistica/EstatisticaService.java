package io.github.gustavothemyus.vestiarium.estatistica;

import io.github.gustavothemyus.vestiarium.peca.Slot;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EstatisticaService {

    private final JdbcClient jdbc;

    public EstatisticaService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Ordena por mais usadas; com {@code somenteNunca}, lista so as que nunca sairam do armario. */
    @Transactional(readOnly = true)
    public EstatisticaResposta calcular(Long usuarioId, boolean somenteNunca) {
        List<EstatisticaResposta.Item> todas = jdbc.sql(
                        "SELECT id, nome, categoria_id, slot, cor_primaria_id, foto_url, vezes_usada, ultimo_uso "
                                + "FROM peca WHERE usuario_id = :u ORDER BY vezes_usada DESC, ultimo_uso DESC NULLS LAST, id")
                .param("u", usuarioId)
                .query((rs, i) -> new EstatisticaResposta.Item(rs.getLong("id"), rs.getString("nome"),
                        (Long) rs.getObject("categoria_id"), Slot.valueOf(rs.getString("slot")),
                        (Long) rs.getObject("cor_primaria_id"), rs.getString("foto_url"), rs.getInt("vezes_usada"),
                        rs.getObject("ultimo_uso", LocalDate.class), rs.getInt("vezes_usada") == 0))
                .list();
        int nunca = (int) todas.stream().filter(EstatisticaResposta.Item::nuncaUsada).count();
        int usos = todas.stream().mapToInt(EstatisticaResposta.Item::vezesUsada).sum();
        var itens = somenteNunca ? todas.stream().filter(EstatisticaResposta.Item::nuncaUsada).toList() : todas;
        return new EstatisticaResposta(todas.size(), nunca, usos, itens);
    }
}
