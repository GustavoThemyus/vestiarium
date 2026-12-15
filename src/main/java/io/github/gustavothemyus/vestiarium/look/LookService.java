package io.github.gustavothemyus.vestiarium.look;

import io.github.gustavothemyus.vestiarium.look.LookRepository.ItemLinha;
import io.github.gustavothemyus.vestiarium.look.LookRepository.LookLinha;
import io.github.gustavothemyus.vestiarium.peca.PecaResumo;
import io.github.gustavothemyus.vestiarium.preferencia.AprendizadoService;
import io.github.gustavothemyus.vestiarium.peca.PecaService;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LookService {

    private final LookRepository looks;
    private final PecaService pecas;
    private final AprendizadoService aprendizado;

    public LookService(LookRepository looks, PecaService pecas, AprendizadoService aprendizado) {
        this.looks = looks;
        this.pecas = pecas;
        this.aprendizado = aprendizado;
    }

    @Transactional(readOnly = true)
    public List<LookResposta> listar(Long usuarioId, boolean somenteFavoritos) {
        return montar(usuarioId, looks.listar(usuarioId, somenteFavoritos));
    }

    @Transactional(readOnly = true)
    public LookResposta detalhar(Long usuarioId, Long id) {
        return montar(usuarioId, List.of(buscar(usuarioId, id))).get(0);
    }

    @Transactional(readOnly = true)
    public List<LookResposta> detalharVarios(Long usuarioId, Collection<Long> ids) {
        return montar(usuarioId, looks.buscarVarios(usuarioId, ids));
    }

    @Transactional
    public LookResposta criar(Long usuarioId, LookRequest req) {
        var itens = validarComposicao(usuarioId, req);
        var ocasioes = validarOcasioes(usuarioId, req.ocasiaoIds());
        Long id = looks.inserir(usuarioId, nomeOuNulo(req.nome()));
        gravar(id, itens, ocasioes);
        return detalhar(usuarioId, id);
    }

    @Transactional
    public LookResposta atualizar(Long usuarioId, Long id, LookRequest req) {
        buscar(usuarioId, id);
        var itens = validarComposicao(usuarioId, req);
        var ocasioes = validarOcasioes(usuarioId, req.ocasiaoIds());
        looks.atualizar(usuarioId, id, nomeOuNulo(req.nome()));
        gravar(id, itens, ocasioes);
        return detalhar(usuarioId, id);
    }

    @Transactional
    public void excluir(Long usuarioId, Long id) {
        buscar(usuarioId, id);
        looks.excluir(usuarioId, id);
    }

    /** RF-22 (opcional). */
    @Transactional
    public LookResposta favoritar(Long usuarioId, Long id, boolean favorito) {
        buscar(usuarioId, id);
        looks.definirFavorito(usuarioId, id, favorito);
        return detalhar(usuarioId, id);
    }

    /** RN-07: marca todas as pecas do look como usadas de uma vez. */
    @Transactional
    public LookResposta usar(Long usuarioId, Long id) {
        LookLinha l = buscar(usuarioId, id);
        if (l.incompleto()) {
            throw new NegocioException(HttpStatus.CONFLICT, "LOOK_INCOMPLETO",
                    "Este look perdeu peças. Edite-o antes de usar.", null);
        }
        List<Long> ids = idsDasPecas(id);
        pecas.definirDisponibilidadeEmLote(usuarioId, ids, false);
        aprendizado.confirmar(usuarioId, ids); // RN-22: look usado reforça os pares de cores dele
        return detalhar(usuarioId, id);
    }

    /** RN-06: desmarcar e livre e manual; aqui libera o look inteiro de uma vez. */
    @Transactional
    public LookResposta liberar(Long usuarioId, Long id) {
        buscar(usuarioId, id);
        pecas.definirDisponibilidadeEmLote(usuarioId, idsDasPecas(id), true);
        return detalhar(usuarioId, id);
    }

    public LookLinha buscar(Long usuarioId, Long id) {
        return looks.buscar(usuarioId, id).orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND,
                "LOOK_NAO_ENCONTRADO", "Look não encontrado", null));
    }

    private List<Long> idsDasPecas(Long lookId) {
        return looks.itens(List.of(lookId)).stream().map(ItemLinha::pecaId).toList();
    }

    private List<PecaResumo> validarComposicao(Long usuarioId, LookRequest req) {
        List<Long> ids = req.pecaIds();
        if (new HashSet<>(ids).size() != ids.size()) {
            throw new NegocioException(HttpStatus.UNPROCESSABLE_ENTITY, "LOOK_PECA_REPETIDA",
                    "A mesma peça não pode aparecer duas vezes no look", "pecaIds");
        }
        List<PecaResumo> encontradas = pecas.resumos(usuarioId, ids);
        if (encontradas.size() != ids.size()) {
            throw new NegocioException(HttpStatus.NOT_FOUND, "PECA_NAO_ENCONTRADA", "Peça não encontrada", "pecaIds");
        }
        LookValidador.validar(encontradas);
        return encontradas;
    }

    private List<Long> validarOcasioes(Long usuarioId, List<Long> ids) {
        List<Long> unicas = ids == null ? List.of() : new ArrayList<>(new LinkedHashSet<>(ids));
        if (looks.contarOcasioes(usuarioId, unicas) != unicas.size()) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "OCASIAO_INVALIDA", "Ocasião inexistente", "ocasiaoIds");
        }
        return unicas;
    }

    private void gravar(Long id, List<PecaResumo> itens, List<Long> ocasioes) {
        looks.substituirItens(id, itens.stream().map(p -> new ItemLinha(id, p.id(), p.slot())).toList());
        looks.substituirOcasioes(id, ocasioes);
    }

    private static String nomeOuNulo(String nome) {
        return nome == null || nome.isBlank() ? null : nome.trim();
    }

    private List<LookResposta> montar(Long usuarioId, List<LookLinha> linhas) {
        if (linhas.isEmpty()) {
            return List.of();
        }
        List<Long> ids = linhas.stream().map(LookLinha::id).toList();
        List<ItemLinha> itens = looks.itens(ids);
        Map<Long, PecaResumo> resumos = pecas.resumos(usuarioId, itens.stream().map(ItemLinha::pecaId).distinct().toList())
                .stream().collect(Collectors.toMap(PecaResumo::id, Function.identity()));
        Map<Long, List<Long>> ocasioes = looks.ocasioes(ids);
        Map<Long, List<PecaResumo>> porLook = itens.stream().collect(Collectors.groupingBy(ItemLinha::lookId,
                Collectors.mapping(i -> resumos.get(i.pecaId()), Collectors.toList())));
        return linhas.stream().map(l -> new LookResposta(l.id(), l.nome(), l.favorito(), l.incompleto(),
                ocasioes.getOrDefault(l.id(), List.of()),
                porLook.getOrDefault(l.id(), List.of()).stream()
                        .filter(java.util.Objects::nonNull)
                        .sorted(Comparator.comparingInt(p -> LookValidador.ordemDaColagem(p.slot()))).toList(),
                l.criadoEm())).toList();
    }
}
