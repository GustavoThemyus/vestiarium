package io.github.gustavothemyus.vestiarium.peca;

import io.github.gustavothemyus.vestiarium.catalogo.CatalogoService;
import io.github.gustavothemyus.vestiarium.catalogo.TipoCatalogo;
import io.github.gustavothemyus.vestiarium.etiqueta.Etiqueta;
import io.github.gustavothemyus.vestiarium.etiqueta.EtiquetaRepository;
import io.github.gustavothemyus.vestiarium.foto.FotoStorage;
import io.github.gustavothemyus.vestiarium.look.LookRepository;
import io.github.gustavothemyus.vestiarium.shared.NegocioException;
import io.github.gustavothemyus.vestiarium.shared.PaginaResposta;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PecaService {

    private final PecaRepository pecas;
    private final EtiquetaRepository etiquetas;
    private final CatalogoService catalogo;
    private final LookRepository looksRepo;
    private final FotoStorage fotos;

    public PecaService(PecaRepository pecas, EtiquetaRepository etiquetas, CatalogoService catalogo,
                       LookRepository looksRepo, FotoStorage fotos) {
        this.fotos = fotos;
        this.pecas = pecas;
        this.etiquetas = etiquetas;
        this.catalogo = catalogo;
        this.looksRepo = looksRepo;
    }

    /** Todo acesso filtra pelo usuario na camada de servico (RNF-06). */
    @Transactional(readOnly = true)
    public PaginaResposta<PecaResposta> listar(Long usuarioId, PecaFiltro filtro, int page, int size) {
        Collection<Long> etiquetasDaBusca = List.of();
        if (filtro.busca() != null && !filtro.busca().isBlank()) {
            etiquetasDaBusca = etiquetas.findByUsuarioIdAndNomeContainingIgnoreCase(usuarioId, filtro.busca().trim())
                    .stream().map(Etiqueta::getId).toList();
        }
        var pagina = pecas.findAll(PecaSpecs.de(usuarioId, filtro, etiquetasDaBusca),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("id").descending()));
        return PaginaResposta.de(pagina.map(PecaResposta::de));
    }

    @Transactional(readOnly = true)
    public PecaResposta detalhar(Long usuarioId, Long id) {
        return PecaResposta.de(buscar(usuarioId, id));
    }

    @Transactional
    public PecaResposta criar(Long usuarioId, PecaRequest req) {
        Peca p = new Peca(usuarioId);
        preencher(usuarioId, p, req);
        return PecaResposta.de(pecas.save(p));
    }

    @Transactional
    public PecaResposta atualizar(Long usuarioId, Long id, PecaRequest req) {
        Peca p = buscar(usuarioId, id);
        preencher(usuarioId, p, req);
        return PecaResposta.de(p);
    }

    /**
     * RF-08 / RN-26: se a peca esta em looks salvos, so exclui com confirmacao e marca esses looks como
     * incompletos em vez de apaga-los.
     */
    @Transactional
    public void excluir(Long usuarioId, Long id, boolean confirmar) {
        Peca p = buscar(usuarioId, id);
        var looks = looksRepo.looksComPeca(usuarioId, id);
        if (!looks.isEmpty()) {
            if (!confirmar) {
                String nomes = looks.stream().map(l -> l.nome() == null ? "sem nome" : l.nome())
                        .collect(java.util.stream.Collectors.joining(", "));
                throw new NegocioException(HttpStatus.CONFLICT, "PECA_EM_LOOKS",
                        "Esta peça está em " + looks.size() + " look(s) salvo(s) (" + nomes
                                + "). Excluir deixa esses looks incompletos.", null);
            }
            looksRepo.marcarIncompletos(looks.stream().map(LookRepository.LookLinha::id).toList());
        }
        String foto = p.getFotoUrl();
        pecas.delete(p);
        fotos.remover(foto);
    }

    public static final int FOTO_MAX_BYTES = 1024 * 1024;

    /** Guarda a foto no bucket e aponta a peca para ela. A tela ja manda JPEG de ate 300 KB (RNF-04). */
    @Transactional
    public PecaResposta definirFoto(Long usuarioId, Long id, byte[] bytes) {
        Peca p = buscar(usuarioId, id);
        if (bytes == null || bytes.length == 0) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "FOTO_INVALIDA", "Envie a foto da peça", "arquivo");
        }
        if (bytes.length > FOTO_MAX_BYTES) {
            throw new NegocioException(HttpStatus.PAYLOAD_TOO_LARGE, "FOTO_GRANDE", "A foto passa de 1 MB", "arquivo");
        }
        String tipo = tipoDaImagem(bytes);
        if (tipo == null) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "FOTO_INVALIDA",
                    "Use uma imagem JPEG, PNG ou WebP", "arquivo");
        }
        String anterior = p.getFotoUrl();
        String url = fotos.enviar(usuarioId, bytes, tipo);
        p.definirFoto(url);
        fotos.remover(anterior);
        return PecaResposta.de(p);
    }

    /** Confere os primeiros bytes, em vez de confiar no tipo que o cliente declarou. */
    public static String tipoDaImagem(byte[] b) {
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    /** Dados minimos para desenhar looks; ignora ids que nao sao do usuario. */
    @Transactional(readOnly = true)
    public List<PecaResumo> resumos(Long usuarioId, Collection<Long> ids) {
        return pecas.findAllById(ids).stream()
                .filter(p -> p.getUsuarioId().equals(usuarioId)).map(PecaResumo::de).toList();
    }

    /** RN-07: usar um look marca todas as pecas de uma vez. */
    @Transactional
    public void definirDisponibilidadeEmLote(Long usuarioId, Collection<Long> ids, boolean disponivel) {
        pecas.findAllById(ids).stream().filter(p -> p.getUsuarioId().equals(usuarioId))
                .forEach(p -> p.definirDisponivel(disponivel));
    }

    /** RF-26 / RN-05 / RN-06: marcar ou desmarcar uso, livre e manual. */
    @Transactional
    public PecaResposta definirDisponibilidade(Long usuarioId, Long id, boolean disponivel) {
        Peca p = buscar(usuarioId, id);
        p.definirDisponivel(disponivel);
        return PecaResposta.de(p);
    }

    private Peca buscar(Long usuarioId, Long id) {
        return pecas.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new NegocioException(HttpStatus.NOT_FOUND, "PECA_NAO_ENCONTRADA",
                        "Peça não encontrada", null));
    }

    private void preencher(Long usuarioId, Peca p, PecaRequest r) {
        // Valor novo precisa estar ativo; o que a peca ja tinha continua valendo mesmo desativado (RN-25).
        catalogo.validarReferencia(TipoCatalogo.CATEGORIA, usuarioId, r.categoriaId(), p.getCategoriaId(), "categoriaId");
        catalogo.validarReferencia(TipoCatalogo.COR, usuarioId, r.corPrimariaId(), p.getCorPrimariaId(), "corPrimariaId");
        catalogo.validarReferencia(TipoCatalogo.COR, usuarioId, r.corSecundariaId(), p.getCorSecundariaId(), "corSecundariaId");
        catalogo.validarReferencia(TipoCatalogo.ESTAMPA, usuarioId, r.estampaId(), p.getEstampaId(), "estampaId");
        catalogo.validarReferencia(TipoCatalogo.TECIDO, usuarioId, r.tecidoId(), p.getTecidoId(), "tecidoId");
        catalogo.validarReferencia(TipoCatalogo.COMPRIMENTO_MANGA, usuarioId, r.comprimentoMangaId(),
                p.getComprimentoMangaId(), "comprimentoMangaId");

        Slot slot = r.slot() != null ? r.slot()
                : catalogo.buscarOuFalhar(TipoCatalogo.CATEGORIA, usuarioId, r.categoriaId(), "categoriaId").slotPadrao();

        Set<Long> etiquetaIds = new HashSet<>(r.etiquetaIds() == null ? List.of() : r.etiquetaIds());
        if (!etiquetaIds.isEmpty() && etiquetas.countByUsuarioIdAndIdIn(usuarioId, etiquetaIds) != etiquetaIds.size()) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "ETIQUETA_INVALIDA",
                    "Etiqueta inexistente", "etiquetaIds");
        }

        p.aplicar(r, slot);
        p.substituirEtiquetas(etiquetaIds);
    }
}
