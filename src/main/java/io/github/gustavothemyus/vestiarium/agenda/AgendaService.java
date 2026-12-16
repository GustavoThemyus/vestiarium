package io.github.gustavothemyus.vestiarium.agenda;

import io.github.gustavothemyus.vestiarium.look.LookResposta;
import io.github.gustavothemyus.vestiarium.look.LookService;
import io.github.gustavothemyus.vestiarium.shared.Datas;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** RF-27. RN-08: agendar nao reserva nem bloqueia peca hoje; so registra qual look vale em qual dia. */
@Service
public class AgendaService {

    static final int DIAS = 30;

    private final AgendaRepository agenda;
    private final LookService looks;

    public AgendaService(AgendaRepository agenda, LookService looks) {
        this.agenda = agenda;
        this.looks = looks;
    }

    /** Trinta dias a partir de {@code inicio} (padrao: hoje), com os dias livres incluidos. */
    @Transactional(readOnly = true)
    public List<AgendaDia> proximosDias(Long usuarioId, LocalDate inicio) {
        LocalDate de = inicio != null ? inicio : Datas.hoje();
        LocalDate ate = de.plusDays(DIAS - 1L);
        var linhas = agenda.entre(usuarioId, de, ate);
        Map<LocalDate, AgendaRepository.Linha> porData = linhas.stream()
                .collect(Collectors.toMap(AgendaRepository.Linha::data, Function.identity()));
        Map<Long, LookResposta> looksPorId = looks.detalharVarios(usuarioId,
                linhas.stream().map(AgendaRepository.Linha::lookId).distinct().toList())
                .stream().collect(Collectors.toMap(LookResposta::id, Function.identity()));
        Map<Long, List<Long>> ocasioes = agenda.ocasioes(linhas.stream().map(AgendaRepository.Linha::id).toList());

        List<AgendaDia> dias = new ArrayList<>();
        for (int i = 0; i < DIAS; i++) {
            LocalDate d = de.plusDays(i);
            var linha = porData.get(d);
            dias.add(linha == null ? new AgendaDia(d, List.of(), null)
                    : new AgendaDia(d, ocasioes.getOrDefault(linha.id(), List.of()), looksPorId.get(linha.lookId())));
        }
        return dias;
    }

    @Transactional
    public AgendaDia agendar(Long usuarioId, LocalDate data, AgendaRequest req) {
        if (data.isBefore(Datas.hoje())) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_ENTITY, "DATA_PASSADA",
                    "Só dá para agendar para hoje ou datas futuras", "data");
        }
        if (data.isAfter(Datas.hoje().plusDays(DIAS - 1L))) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_ENTITY, "DATA_LONGE",
                    "A agenda vai até " + DIAS + " dias à frente", "data");
        }
        LookResposta look = looks.detalhar(usuarioId, req.lookId());
        if (look.incompleto()) {
            throw new NegocioException(HttpStatus.CONFLICT, "LOOK_INCOMPLETO",
                    "Este look perdeu peças. Edite-o antes de agendar.", "lookId");
        }
        List<Long> ocasioes = req.ocasiaoIds() == null ? look.ocasiaoIds()
                : new ArrayList<>(new LinkedHashSet<>(req.ocasiaoIds()));
        if (agenda.contarOcasioes(usuarioId, ocasioes) != ocasioes.size()) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "OCASIAO_INVALIDA", "Ocasião inexistente", "ocasiaoIds");
        }
        Long id = agenda.gravar(usuarioId, data, look.id());
        agenda.substituirOcasioes(id, ocasioes);
        return new AgendaDia(data, ocasioes, look);
    }

    @Transactional
    public void remover(Long usuarioId, LocalDate data) {
        agenda.remover(usuarioId, data);
    }
}
