package io.github.gustavothemyus.vestiarium.suggestion;

import io.github.gustavothemyus.vestiarium.shared.Lang;
import io.github.gustavothemyus.vestiarium.occasion.ThermalEnvironment;
import io.github.gustavothemyus.vestiarium.occasion.OccasionRepository;
import io.github.gustavothemyus.vestiarium.occasion.OccasionResponse;
import io.github.gustavothemyus.vestiarium.piece.PieceSummary;
import io.github.gustavothemyus.vestiarium.piece.Slot;
import io.github.gustavothemyus.vestiarium.shared.BusinessException;
import io.github.gustavothemyus.vestiarium.shared.Verdict;
import io.github.gustavothemyus.vestiarium.verdict.VerdictRepository;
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

/** Gathers what is in the database (available pieces, occasions, taste) and hands it to the rules engine. */
@Service
public class SuggestionService {

    /**
     * A "Lisa" (solid) or "Mesclada" (heathered) pattern is fabric without a design: it does not count as
     * patterned (RN-17).
     */
    private static final Set<String> PLAIN = Set.of("lisa", "mesclada");

    /** Above this the day is hot; below this, cold (RF-25). In between, the weather does not count. */
    static final double HOT_TEMPERATURE = 28.0;
    static final double COLD_TEMPERATURE = 15.0;

    private final SuggestionRepository repo;
    private final OccasionRepository occasions;
    private final VerdictRepository verdicts;

    public SuggestionService(SuggestionRepository repo, OccasionRepository occasions, VerdictRepository verdicts) {
        this.repo = repo;
        this.occasions = occasions;
        this.verdicts = verdicts;
    }

    @Transactional(readOnly = true)
    public SuggestionResponse suggest(Long userId, SuggestionRequest req) {
        return suggest(userId, req, new Random());
    }

    SuggestionResponse suggest(Long userId, SuggestionRequest req, Random random) {
        Requirements ofDay = requirementsOf(userId, new LinkedHashSet<>(req.occasionIds()));
        String weather = describeWeather(req);
        Requirements requirements = withWeather(ofDay, req);
        Set<Long> pinnedPieces = new HashSet<>(orEmpty(req.pinnedPieceIds()));
        validatePinned(userId, pinnedPieces);

        Map<Long, String> colors = repo.colorNames(userId);
        List<Candidate> candidateList = repo.availablePieces(userId).stream().map(p -> candidate(p, colors)).toList();

        Map<Taste.Pair, Verdict> fromPieces = new HashMap<>();
        verdicts.list(userId, null)
                .forEach(v -> fromPieces.put(Taste.Pair.from(v.pieceAId(), v.pieceBId()), v.verdict()));
        Taste taste = new Taste(repo.colorPreferences(userId), fromPieces, colors,
                repo.learnedPreferences(userId), repo.affinities(userId));

        Constraints constraints = new Constraints(pinnedPieces, new HashSet<>(orEmpty(req.excludedCategoryIds())),
                Boolean.TRUE.equals(req.requireLayer()), !Boolean.FALSE.equals(req.includeAccessories()));
        Result r = new LookGenerator(requirements, taste, constraints, random).generate(candidateList);

        List<SuggestionResponse.ProposedLook> looks = r.looks().stream().map(l -> new SuggestionResponse.ProposedLook(
                l.items().stream().map(c -> new PieceSummary(c.id(), c.label(), c.slot(), c.categoryId(),
                        c.primaryColorId(), c.photoUrl(), true)).toList(),
                l.score(), l.reasons(), l.warnings(), l.formality(), l.bandWithoutLayer(),
                l.bandWithLayer(), l.withLayer())).toList();
        return new SuggestionResponse(looks, r.notices(), weather);
    }

    /**
     * RF-25: heat asks for a light bottom, cold asks for warm pieces. Adds to what the occasions already
     * require.
     */
    private Requirements withWeather(Requirements e, SuggestionRequest req) {
        boolean hot = req.maxTemperatureC() != null && req.maxTemperatureC() >= HOT_TEMPERATURE;
        boolean cold = req.minTemperatureC() != null && req.minTemperatureC() <= COLD_TEMPERATURE;
        return new Requirements(e.minimumFormality(), e.closedFootwear(), e.bannedCategories(),
                e.cold() || cold, e.hot() || hot);
    }

    private String describeWeather(SuggestionRequest req) {
        Double max = req.maxTemperatureC();
        Double min = req.minTemperatureC();
        if (max == null && min == null) {
            return null;
        }
        List<String> parts = new ArrayList<>();
        if (max != null && max >= HOT_TEMPERATURE) {
            parts.add(Lang.t("máxima de {0} °C: só base leve", Math.round(max)));
        }
        if (min != null && min <= COLD_TEMPERATURE) {
            parts.add(Lang.t("mínima de {0} °C: pede terceira peça quente", Math.round(min)));
        }
        return parts.isEmpty() ? Lang.t("Clima ameno: sem exigência extra") : Lang.t("Clima do dia, {0}", String.join("; ", parts));
    }

    /**
     * RN-24: a day with several occasions adds up all their requirements, so the look satisfies all of them at
     * once.
     */
    private Requirements requirementsOf(Long userId, Set<Long> ids) {
        int formality = 1;
        boolean closed = false;
        boolean cold = false;
        boolean hot = false;
        Set<Long> banned = new HashSet<>();
        for (Long id : ids) {
            OccasionResponse o = occasions.find(userId, id).orElseThrow(() -> new BusinessException(
                    HttpStatus.NOT_FOUND, "OCCASION_NOT_FOUND", "Ocasião não encontrada", "occasionIds"));
            if (!o.active()) {
                throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "OCCASION_INACTIVE",
                        Lang.t("A ocasião \"{0}\" está desativada", Lang.t(o.name())), "occasionIds");
            }
            formality = Math.max(formality, o.minimumFormality());
            closed |= o.requiresClosedFootwear();
            cold |= o.thermalEnvironment() == ThermalEnvironment.FRIO;
            hot |= o.thermalEnvironment() == ThermalEnvironment.QUENTE;
            banned.addAll(o.bannedCategoryIds());
        }
        return new Requirements(formality, closed, banned, cold, hot);
    }

    private void validatePinned(Long userId, Set<Long> pinnedPieces) {
        Map<Long, Boolean> availability = repo.availabilityOf(userId, pinnedPieces);
        for (Long id : pinnedPieces) {
            Boolean available = availability.get(id);
            if (available == null) {
                throw new BusinessException(HttpStatus.NOT_FOUND, "PIECE_NOT_FOUND", "Peça não encontrada",
                        "pinnedPieceIds");
            }
            if (!available) {
                throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "PIECE_UNAVAILABLE",
                        "Uma peça fixada está em uso e indisponível", "pinnedPieceIds");
            }
        }
    }

    private Candidate candidate(SuggestionRepository.PieceRow p, Map<Long, String> colors) {
        String colorName = p.primaryColorId() == null ? null : colors.get(p.primaryColorId());
        String base = p.name() != null && !p.name().isBlank() ? p.name()
                : Lang.t(p.category() != null ? p.category() : "Peça");
        // "Blusa (branco)": avoids getting Portuguese gender agreement wrong ("blusa branco")
        String label = p.name() != null && !p.name().isBlank() || colorName == null ? base
                : base + " (" + Lang.t(colorName).toLowerCase() + ")";
        boolean patterned = p.pattern() != null && !PLAIN.contains(withoutAccents(p.pattern()));
        boolean open = p.slot() == Slot.CALCADO && p.openFootwear();
        return new Candidate(p.id(), label, p.slot(), p.categoryId(), p.primaryColorId(), p.secondaryColorId(),
                p.formality(), p.thermalBand(), patterned, p.wornAlone(), open, p.lastUse(),
                p.timesUsed(), p.photoUrl());
    }

    private static String withoutAccents(String t) {
        return Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase().trim();
    }

    private static <T> List<T> orEmpty(List<T> l) {
        return l == null ? new ArrayList<>() : l;
    }
}
