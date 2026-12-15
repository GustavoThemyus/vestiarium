package io.github.gustavothemyus.vestiarium.sugestao;

import io.github.gustavothemyus.vestiarium.ocasiao.AmbienteTermico;
import io.github.gustavothemyus.vestiarium.ocasiao.OcasiaoRepository;
import io.github.gustavothemyus.vestiarium.ocasiao.OcasiaoResposta;
import io.github.gustavothemyus.vestiarium.peca.PecaResumo;
import io.github.gustavothemyus.vestiarium.peca.Slot;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import io.github.gustavothemyus.vestiarium.shared.Veredito;
import io.github.gustavothemyus.vestiarium.veredito.VereditoRepository;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Junta o que está no banco (peças disponíveis, ocasiões, gosto) e entrega ao motor de regras. */
@Service
public class SugestaoService {

    /** Estampa "Lisa" ou "Mesclada" é tecido sem desenho: não conta como estampada (RN-17). */
    private static final Set<String> SEM_DESENHO = Set.of("lisa", "mesclada");

    /** Acima disto o dia é quente; abaixo disto, frio (RF-25). Entre os dois o clima não pesa. */
    static final double TEMPERATURA_QUENTE = 28.0;
    static final double TEMPERATURA_FRIA = 15.0;

    private final SugestaoRepository repo;
    private final OcasiaoRepository ocasioes;
    private final VereditoRepository vereditos;

    public SugestaoService(SugestaoRepository repo, OcasiaoRepository ocasioes, VereditoRepository vereditos) {
        this.repo = repo;
        this.ocasioes = ocasioes;
        this.vereditos = vereditos;
    }

    @Transactional(readOnly = true)
    public SugestaoResposta sugerir(Long usuarioId, SugestaoRequest req) {
        return sugerir(usuarioId, req, new Random());
    }

    SugestaoResposta sugerir(Long usuarioId, SugestaoRequest req, Random random) {
        Exigencias doDia = exigenciasDe(usuarioId, new LinkedHashSet<>(req.ocasiaoIds()));
        String clima = descreverClima(req);
        Exigencias exigencias = comClima(doDia, req);
        Set<Long> fixas = new HashSet<>(orVazia(req.pecaFixaIds()));
        validarFixas(usuarioId, fixas);

        Map<Long, String> cores = repo.nomesDeCor(usuarioId);
        List<Candidata> candidatas = repo.pecasDisponiveis(usuarioId).stream().map(p -> candidata(p, cores)).toList();

        Map<Gosto.Par, Veredito> dasPecas = new HashMap<>();
        vereditos.listar(usuarioId, null)
                .forEach(v -> dasPecas.put(Gosto.Par.de(v.pecaAId(), v.pecaBId()), v.veredito()));
        Gosto gosto = new Gosto(repo.preferenciasDeCor(usuarioId), dasPecas, cores,
                repo.preferenciasAprendidas(usuarioId), repo.afinidades(usuarioId));

        Restricoes restricoes = new Restricoes(fixas, new HashSet<>(orVazia(req.excluirCategoriaIds())),
                Boolean.TRUE.equals(req.exigirTerceiraPeca()), !Boolean.FALSE.equals(req.incluirAcessorios()));
        Resultado r = new GeradorDeLooks(exigencias, gosto, restricoes, random).gerar(candidatas);

        List<SugestaoResposta.LookProposto> looks = r.looks().stream().map(l -> new SugestaoResposta.LookProposto(
                l.itens().stream().map(c -> new PecaResumo(c.id(), c.rotulo(), c.slot(), c.categoriaId(),
                        c.corPrimariaId(), c.fotoUrl(), true)).toList(),
                l.pontuacao(), l.motivos(), l.alertas(), l.formalidade(), l.faixaSemTerceira(),
                l.faixaComTerceira(), l.comTerceiraPeca())).toList();
        return new SugestaoResposta(looks, r.avisos(), clima);
    }

    /** RF-25: calor pede base leve, frio pede peças quentes. Soma ao que as ocasiões já exigem. */
    private Exigencias comClima(Exigencias e, SugestaoRequest req) {
        boolean quente = req.temperaturaMaximaC() != null && req.temperaturaMaximaC() >= TEMPERATURA_QUENTE;
        boolean frio = req.temperaturaMinimaC() != null && req.temperaturaMinimaC() <= TEMPERATURA_FRIA;
        return new Exigencias(e.formalidadeMinima(), e.calcadoFechado(), e.categoriasProibidas(),
                e.frio() || frio, e.quente() || quente);
    }

    private String descreverClima(SugestaoRequest req) {
        Double max = req.temperaturaMaximaC();
        Double min = req.temperaturaMinimaC();
        if (max == null && min == null) {
            return null;
        }
        List<String> partes = new ArrayList<>();
        if (max != null && max >= TEMPERATURA_QUENTE) {
            partes.add("máxima de " + Math.round(max) + " °C: só base leve");
        }
        if (min != null && min <= TEMPERATURA_FRIA) {
            partes.add("mínima de " + Math.round(min) + " °C: pede terceira peça quente");
        }
        return partes.isEmpty() ? "Clima ameno: sem exigência extra" : "Clima do dia, " + String.join("; ", partes);
    }

    /** RN-24: o dia com várias ocasiões soma as exigências de todas, então o look atende todas ao mesmo tempo. */
    private Exigencias exigenciasDe(Long usuarioId, Set<Long> ids) {
        int formalidade = 1;
        boolean fechado = false;
        boolean frio = false;
        boolean quente = false;
        Set<Long> proibidas = new HashSet<>();
        for (Long id : ids) {
            OcasiaoResposta o = ocasioes.buscar(usuarioId, id).orElseThrow(() -> new NegocioException(
                    HttpStatus.NOT_FOUND, "OCASIAO_NAO_ENCONTRADA", "Ocasião não encontrada", "ocasiaoIds"));
            if (!o.ativo()) {
                throw new NegocioException(HttpStatus.UNPROCESSABLE_ENTITY, "OCASIAO_INATIVA",
                        "A ocasião \"" + o.nome() + "\" está desativada", "ocasiaoIds");
            }
            formalidade = Math.max(formalidade, o.formalidadeMinima());
            fechado |= o.exigeCalcadoFechado();
            frio |= o.ambienteTermico() == AmbienteTermico.FRIO;
            quente |= o.ambienteTermico() == AmbienteTermico.QUENTE;
            proibidas.addAll(o.categoriasProibidasIds());
        }
        return new Exigencias(formalidade, fechado, proibidas, frio, quente);
    }

    private void validarFixas(Long usuarioId, Set<Long> fixas) {
        Map<Long, Boolean> disponibilidade = repo.disponibilidadeDe(usuarioId, fixas);
        for (Long id : fixas) {
            Boolean disponivel = disponibilidade.get(id);
            if (disponivel == null) {
                throw new NegocioException(HttpStatus.NOT_FOUND, "PECA_NAO_ENCONTRADA", "Peça não encontrada",
                        "pecaFixaIds");
            }
            if (!disponivel) {
                throw new NegocioException(HttpStatus.UNPROCESSABLE_ENTITY, "PECA_INDISPONIVEL",
                        "Uma peça fixada está em uso e indisponível", "pecaFixaIds");
            }
        }
    }

    private Candidata candidata(SugestaoRepository.PecaLinha p, Map<Long, String> cores) {
        String corNome = p.corPrimariaId() == null ? null : cores.get(p.corPrimariaId());
        String base = p.nome() != null && !p.nome().isBlank() ? p.nome()
                : (p.categoria() != null ? p.categoria() : "Peça");
        // "Blusa (branco)": evita errar a concordância de gênero ("blusa branco")
        String rotulo = p.nome() != null && !p.nome().isBlank() || corNome == null ? base
                : base + " (" + corNome.toLowerCase() + ")";
        boolean estampada = p.estampa() != null && !SEM_DESENHO.contains(semAcento(p.estampa()));
        boolean aberto = p.slot() == Slot.CALCADO && p.calcadoAberto();
        return new Candidata(p.id(), rotulo, p.slot(), p.categoriaId(), p.corPrimariaId(), p.corSecundariaId(),
                p.formalidade(), p.faixaTermica(), estampada, p.vesteSozinha(), aberto, p.ultimoUso(),
                p.vezesUsada(), p.fotoUrl());
    }

    private static String semAcento(String t) {
        return Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase().trim();
    }

    private static <T> List<T> orVazia(List<T> l) {
        return l == null ? new ArrayList<>() : l;
    }
}
