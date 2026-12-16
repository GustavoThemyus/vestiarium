package io.github.gustavothemyus.vestiarium.catalog;

import io.github.gustavothemyus.vestiarium.occasion.ThermalEnvironment;
import io.github.gustavothemyus.vestiarium.occasion.OccasionRepository;
import io.github.gustavothemyus.vestiarium.occasion.OccasionRequest;
import io.github.gustavothemyus.vestiarium.piece.Slot;
import io.github.gustavothemyus.vestiarium.preference.PreferenceOrigin;
import io.github.gustavothemyus.vestiarium.preference.ColorPreferenceRepository;
import io.github.gustavothemyus.vestiarium.shared.Verdict;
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
public class InitialSeedService {

    private record ColorSeed(String name, String hex, boolean neutral) {
    }

    private static final List<ColorSeed> COLORS = List.of(
            new ColorSeed("Branco", "#FFFFFF", true), new ColorSeed("Preto", "#000000", true),
            new ColorSeed("Cinza", "#808080", true), new ColorSeed("Cinza claro", "#D3D3D3", true),
            new ColorSeed("Grafite", "#383E42", true), new ColorSeed("Bege", "#D9C2A0", true),
            new ColorSeed("Azul", "#1E5BC6", false), new ColorSeed("Azul-marinho", "#14213D", false),
            new ColorSeed("Azul-claro", "#8EC5FC", false), new ColorSeed("Vermelho", "#D62828", false),
            new ColorSeed("Vinho", "#722F37", false), new ColorSeed("Rosa", "#F4A6C0", false),
            new ColorSeed("Rosé", "#E3AEA9", false),
            new ColorSeed("Verde", "#2E8B57", false), new ColorSeed("Verde-oliva", "#6B7A2E", false),
            new ColorSeed("Amarelo", "#F6C90E", false), new ColorSeed("Laranja", "#F28C28", false),
            new ColorSeed("Marrom", "#6F4E37", false), new ColorSeed("Roxo", "#7B4FA8", false));

    /** Calçados do seed que são abertos (RN-10); ela marca os dela na tela de categorias. */
    private static final java.util.Set<String> OPEN_FOOTWEAR = java.util.Set.of("Sandália");

    private static final Map<String, Slot> CATEGORIES = new LinkedHashMap<>();

    static {
        for (String n : List.of("Camiseta", "Blusa", "Camisa", "Regata", "Top", "Suéter")) {
            CATEGORIES.put(n, Slot.TOPO);
        }
        for (String n : List.of("Cardigã", "Blazer", "Casaqueto", "Jaqueta")) {
            CATEGORIES.put(n, Slot.TERCEIRA_PECA);
        }
        for (String n : List.of("Calça", "Saia", "Short", "Legging")) {
            CATEGORIES.put(n, Slot.BASE);
        }
        for (String n : List.of("Vestido", "Macacão")) {
            CATEGORIES.put(n, Slot.PECA_UNICA);
        }
        for (String n : List.of("Tênis", "Sapatilha", "Scarpin", "Sandália", "Bota")) {
            CATEGORIES.put(n, Slot.CALCADO);
        }
        for (String n : List.of("Bolsa", "Mochila")) {
            CATEGORIES.put(n, Slot.BOLSA);
        }
        for (String n : List.of("Cinto", "Colar", "Brinco", "Lenço", "Óculos", "Relógio")) {
            CATEGORIES.put(n, Slot.ACESSORIO);
        }
    }

    private static final List<String> PATTERNS =
            List.of("Lisa", "Mesclada", "Listrada", "Xadrez", "Floral", "Poá", "Animal print", "Geométrica");
    private static final List<String> FABRICS = List.of("Algodão", "Linho", "Jeans", "Malha", "Tricô", "Viscose",
            "Seda", "Couro legítimo", "Couro sintético", "Moletom", "Alfaiataria");
    private static final List<String> SLEEVES = List.of("Sem manga", "Curta", "3/4", "Longa", "Não se enquadra");

    private final CatalogRepository catalogs;
    private final OccasionRepository occasions;
    private final ColorPreferenceRepository preferences;

    public InitialSeedService(CatalogRepository catalogs, OccasionRepository occasions,
                              ColorPreferenceRepository preferences) {
        this.catalogs = catalogs;
        this.occasions = occasions;
        this.preferences = preferences;
    }

    @Transactional
    public void createFor(Long userId) {
        Map<String, Long> color = new LinkedHashMap<>();
        for (ColorSeed c : COLORS) {
            color.put(c.name(), catalogs.insert(CatalogType.COLOR, userId,
                    new CatalogRequest(c.name(), null, c.hex(), c.neutral(), null, null)));
        }

        Map<String, Long> category = new LinkedHashMap<>();
        CATEGORIES.forEach((name, slot) -> category.put(name, catalogs.insert(CatalogType.CATEGORY, userId,
                new CatalogRequest(name, slot, null, null, null, OPEN_FOOTWEAR.contains(name)))));

        PATTERNS.forEach(n -> catalogs.insert(CatalogType.PATTERN, userId, CatalogRequest.name(n)));
        FABRICS.forEach(n -> catalogs.insert(CatalogType.FABRIC, userId, CatalogRequest.name(n)));
        for (int i = 0; i < SLEEVES.size(); i++) {
            catalogs.insert(CatalogType.SLEEVE_LENGTH, userId,
                    new CatalogRequest(SLEEVES.get(i), null, null, null, i + 1, null));
        }

        // RN-10: escritorio exige formalidade 3, proibe camiseta e exige calcado fechado.
        Long office = occasions.insert(userId, new OccasionRequest("Escritório", 3, true, ThermalEnvironment.FRIO, null));
        occasions.replaceBanned(office, List.of(category.get("Camiseta")));
        occasions.insert(userId, new OccasionRequest("Faculdade", 2, false, ThermalEnvironment.QUENTE, null));
        occasions.insert(userId, new OccasionRequest("Missa", 3, false, ThermalEnvironment.NEUTRO, null));
        occasions.insert(userId, new OccasionRequest("Passeio", 2, false, ThermalEnvironment.NEUTRO, null));
        occasions.insert(userId, new OccasionRequest("Casa", 1, false, ThermalEnvironment.NEUTRO, null));

        // Gosto da Fernanda, marcado por ela (origem MANUAL, RN-21).
        pair(userId, color, "Branco", "Azul", Verdict.COMBINA);
        pair(userId, color, "Vinho", "Azul-marinho", Verdict.COMBINA);
        pair(userId, color, "Preto", "Vermelho", Verdict.NAO_COMBINA);
    }

    private void pair(Long userId, Map<String, Long> color, String a, String b, Verdict v) {
        preferences.insert(userId, color.get(a), color.get(b), v, 0, PreferenceOrigin.MANUAL);
    }
}
