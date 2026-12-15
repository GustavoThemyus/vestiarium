package io.github.gustavothemyus.vestiarium.catalogo;

import io.github.gustavothemyus.vestiarium.ocasiao.AmbienteTermico;
import io.github.gustavothemyus.vestiarium.ocasiao.OcasiaoRepository;
import io.github.gustavothemyus.vestiarium.ocasiao.OcasiaoRequest;
import io.github.gustavothemyus.vestiarium.peca.Slot;
import io.github.gustavothemyus.vestiarium.preferencia.OrigemPreferencia;
import io.github.gustavothemyus.vestiarium.preferencia.PreferenciaCorRepository;
import io.github.gustavothemyus.vestiarium.shared.Veredito;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lista inicial de cada conta nova (risco 10: ela nunca comeca do zero). Os catalogos tem usuario_id,
 * entao o seed roda no registro e nao em migration. Ela renomeia, desativa e amplia tudo depois.
 */
@Service
public class SeedInicialService {

    private record CorSeed(String nome, String hex, boolean neutra) {
    }

    private static final List<CorSeed> CORES = List.of(
            new CorSeed("Branco", "#FFFFFF", true), new CorSeed("Preto", "#000000", true),
            new CorSeed("Cinza", "#808080", true), new CorSeed("Cinza claro", "#D3D3D3", true),
            new CorSeed("Grafite", "#383E42", true), new CorSeed("Bege", "#D9C2A0", true),
            new CorSeed("Azul", "#1E5BC6", false), new CorSeed("Azul-marinho", "#14213D", false),
            new CorSeed("Azul-claro", "#8EC5FC", false), new CorSeed("Vermelho", "#D62828", false),
            new CorSeed("Vinho", "#722F37", false), new CorSeed("Rosa", "#F4A6C0", false),
            new CorSeed("Rosé", "#E3AEA9", false),
            new CorSeed("Verde", "#2E8B57", false), new CorSeed("Verde-oliva", "#6B7A2E", false),
            new CorSeed("Amarelo", "#F6C90E", false), new CorSeed("Laranja", "#F28C28", false),
            new CorSeed("Marrom", "#6F4E37", false), new CorSeed("Roxo", "#7B4FA8", false));

    /** Calçados do seed que são abertos (RN-10); ela marca os dela na tela de categorias. */
    private static final java.util.Set<String> CALCADOS_ABERTOS = java.util.Set.of("Sandália");

    private static final Map<String, Slot> CATEGORIAS = new LinkedHashMap<>();

    static {
        for (String n : List.of("Camiseta", "Blusa", "Camisa", "Regata", "Top", "Suéter")) {
            CATEGORIAS.put(n, Slot.TOPO);
        }
        for (String n : List.of("Cardigã", "Blazer", "Casaqueto", "Jaqueta")) {
            CATEGORIAS.put(n, Slot.TERCEIRA_PECA);
        }
        for (String n : List.of("Calça", "Saia", "Short", "Legging")) {
            CATEGORIAS.put(n, Slot.BASE);
        }
        for (String n : List.of("Vestido", "Macacão")) {
            CATEGORIAS.put(n, Slot.PECA_UNICA);
        }
        for (String n : List.of("Tênis", "Sapatilha", "Scarpin", "Sandália", "Bota")) {
            CATEGORIAS.put(n, Slot.CALCADO);
        }
        for (String n : List.of("Bolsa", "Mochila")) {
            CATEGORIAS.put(n, Slot.BOLSA);
        }
        for (String n : List.of("Cinto", "Colar", "Brinco", "Lenço", "Óculos", "Relógio")) {
            CATEGORIAS.put(n, Slot.ACESSORIO);
        }
    }

    private static final List<String> ESTAMPAS =
            List.of("Lisa", "Mesclada", "Listrada", "Xadrez", "Floral", "Poá", "Animal print", "Geométrica");
    private static final List<String> TECIDOS = List.of("Algodão", "Linho", "Jeans", "Malha", "Tricô", "Viscose",
            "Seda", "Couro legítimo", "Couro sintético", "Moletom", "Alfaiataria");
    private static final List<String> MANGAS = List.of("Sem manga", "Curta", "3/4", "Longa", "Não se enquadra");

    private final CatalogoRepository catalogos;
    private final OcasiaoRepository ocasioes;
    private final PreferenciaCorRepository preferencias;

    public SeedInicialService(CatalogoRepository catalogos, OcasiaoRepository ocasioes,
                              PreferenciaCorRepository preferencias) {
        this.catalogos = catalogos;
        this.ocasioes = ocasioes;
        this.preferencias = preferencias;
    }

    @Transactional
    public void criarPara(Long usuarioId) {
        Map<String, Long> cor = new LinkedHashMap<>();
        for (CorSeed c : CORES) {
            cor.put(c.nome(), catalogos.inserir(TipoCatalogo.COR, usuarioId,
                    new CatalogoRequest(c.nome(), null, c.hex(), c.neutra(), null, null)));
        }

        Map<String, Long> categoria = new LinkedHashMap<>();
        CATEGORIAS.forEach((nome, slot) -> categoria.put(nome, catalogos.inserir(TipoCatalogo.CATEGORIA, usuarioId,
                new CatalogoRequest(nome, slot, null, null, null, CALCADOS_ABERTOS.contains(nome)))));

        ESTAMPAS.forEach(n -> catalogos.inserir(TipoCatalogo.ESTAMPA, usuarioId, CatalogoRequest.nome(n)));
        TECIDOS.forEach(n -> catalogos.inserir(TipoCatalogo.TECIDO, usuarioId, CatalogoRequest.nome(n)));
        for (int i = 0; i < MANGAS.size(); i++) {
            catalogos.inserir(TipoCatalogo.COMPRIMENTO_MANGA, usuarioId,
                    new CatalogoRequest(MANGAS.get(i), null, null, null, i + 1, null));
        }

        // RN-10: escritorio exige formalidade 3, proibe camiseta e exige calcado fechado.
        Long escritorio = ocasioes.inserir(usuarioId, new OcasiaoRequest("Escritório", 3, true, AmbienteTermico.FRIO, null));
        ocasioes.substituirProibidas(escritorio, List.of(categoria.get("Camiseta")));
        ocasioes.inserir(usuarioId, new OcasiaoRequest("Faculdade", 2, false, AmbienteTermico.QUENTE, null));
        ocasioes.inserir(usuarioId, new OcasiaoRequest("Missa", 3, false, AmbienteTermico.NEUTRO, null));
        ocasioes.inserir(usuarioId, new OcasiaoRequest("Passeio", 2, false, AmbienteTermico.NEUTRO, null));
        ocasioes.inserir(usuarioId, new OcasiaoRequest("Casa", 1, false, AmbienteTermico.NEUTRO, null));

        // Gosto da Fernanda, marcado por ela (origem MANUAL, RN-21).
        par(usuarioId, cor, "Branco", "Azul", Veredito.COMBINA);
        par(usuarioId, cor, "Vinho", "Azul-marinho", Veredito.COMBINA);
        par(usuarioId, cor, "Preto", "Vermelho", Veredito.NAO_COMBINA);
    }

    private void par(Long usuarioId, Map<String, Long> cor, String a, String b, Veredito v) {
        preferencias.inserir(usuarioId, cor.get(a), cor.get(b), v, 0, OrigemPreferencia.MANUAL);
    }
}
