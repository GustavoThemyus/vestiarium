package io.github.gustavothemyus.vestiarium.suggestion;

import io.github.gustavothemyus.vestiarium.shared.Lang;
import io.github.gustavothemyus.vestiarium.look.LookValidator;
import io.github.gustavothemyus.vestiarium.piece.Slot;
import io.github.gustavothemyus.vestiarium.shared.Verdict;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Rule-based suggestion engine (RN-09 to RN-24). Pure domain: takes the available pieces, what the day requires
 * and the user's taste, and returns up to 5 looks with the reason for each point. Uses no trained model and no
 * database. <p>Flow: filter piece by piece (dress code), build top+bottom or one-piece, add footwear and third
 * piece pruning early any pair marked as "does not match" (RN-16, RN-20), check weather and third piece (RN-13
 * to 15), score (RN-19) and pick 5 varied ones.
 */
public final class LookGenerator {

    /** A look without the third piece only suits a hot place if its band goes up to here (RN-14). */
    static final int HOT_LIMIT = 3;
    /** For a cold place, the effective band (with the third piece, if any) must reach here (RN-14). */
    static final int COLD_LIMIT = 4;
    static final int MAX_PER_SLOT = 20;
    static final int IDLE_PIECES_KEPT = 8;
    static final int FINALISTS = 40;
    static final int MAX_LOOKS = 5;
    static final int MAX_REPEATS_OF_SAME_PIECE = 2;

    static final int LIKED_PAIR_POINTS = 3;
    static final int IDLE_POINTS = 1;
    static final int SPARE_FORMALITY_POINTS = 1;
    /**
     * Accessories are decoration: the app suggests up to 2 per look (the RN-03 limit is 3, so the user can pin
     * one more).
     */
    static final int MAX_SUGGESTED_ACCESSORIES = 2;
    /**
     * A color pair refused down to this weight (RN-22) loses 1 point: it affects the order, never eliminates.
     */
    static final int PENALIZING_WEIGHT = -2;
    static final int REFUSED_PAIR_POINTS = -1;

    private static final Comparator<Candidate> PARADA = Comparator
            .comparing(Candidate::lastUse, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparingInt(Candidate::timesUsed)
            .thenComparing(Candidate::id);

    private record Evaluation(boolean eliminated, int points, String reason, String warning) {
        static final Evaluation NEUTRA = new Evaluation(false, 0, null, null);
    }

    private final Requirements ex;
    private final Taste taste;
    private final Constraints rest;
    private final Random rnd;
    private final Map<Taste.Pair, Evaluation> pairs = new HashMap<>();
    private Set<Long> mostIdle = Set.of();
    private boolean cutByTaste;
    private boolean cutByWeather;
    private boolean cutByLayer;

    public LookGenerator(Requirements ex, Taste taste, Constraints rest, Random rnd) {
        this.ex = ex;
        this.taste = taste;
        this.rest = rest;
        this.rnd = rnd;
    }

    public Result generate(List<Candidate> availableOnes) {
        List<Candidate> ok = availableOnes.stream().filter(this::satisfiesAlone).toList();

        for (Long pinnedOne : rest.pinnedPiecesList()) {
            if (ok.stream().noneMatch(c -> c.id().equals(pinnedOne))) {
                return empty("Uma peça que você fixou não está disponível ou não atende a esta ocasião "
                        + "(categoria proibida, formalidade baixa ou calçado aberto).");
            }
        }

        Map<Slot, List<Candidate>> bySlot = new EnumMap<>(Slot.class);
        ok.forEach(c -> bySlot.computeIfAbsent(c.slot(), s -> new ArrayList<>()).add(c));
        mostIdle = bySlot.values().stream().map(l -> Collections.min(l, PARADA).id()).collect(Collectors.toSet());

        Map<Slot, List<Candidate>> pinnedPieces = new EnumMap<>(Slot.class);
        ok.stream().filter(c -> rest.pinnedPiecesList().contains(c.id()))
                .forEach(c -> pinnedPieces.computeIfAbsent(c.slot(), s -> new ArrayList<>()).add(c));
        String conflict = pinnedConflict(pinnedPieces);
        if (conflict != null) {
            return empty(conflict);
        }

        boolean pinnedOnePiece = pinnedPieces.containsKey(Slot.PECA_UNICA);
        boolean pinnedTopOrBottom = pinnedPieces.containsKey(Slot.TOPO) || pinnedPieces.containsKey(Slot.BASE);
        List<Candidate> tops = pinnedOnePiece ? List.of() : list(Slot.TOPO, bySlot, pinnedPieces);
        List<Candidate> bottoms = pinnedOnePiece ? List.of() : list(Slot.BASE, bySlot, pinnedPieces);
        List<Candidate> onlyOnes = pinnedTopOrBottom ? List.of() : list(Slot.PECA_UNICA, bySlot, pinnedPieces);
        List<Candidate> footwearItems = list(Slot.CALCADO, bySlot, pinnedPieces);
        boolean pinnedLayer = pinnedPieces.containsKey(Slot.TERCEIRA_PECA);
        List<Candidate> layers = list(Slot.TERCEIRA_PECA, bySlot, pinnedPieces);
        boolean pinnedBag = pinnedPieces.containsKey(Slot.BOLSA);
        List<Candidate> bags = list(Slot.BOLSA, bySlot, pinnedPieces);

        List<Candidate> extras = new ArrayList<>(pinnedPieces.getOrDefault(Slot.BOLSA, List.of()));
        extras.addAll(pinnedPieces.getOrDefault(Slot.ACESSORIO, List.of()));
        if (extras.stream().filter(e -> e.slot() == Slot.ACESSORIO).count() > LookValidator.MAX_ACCESSORIES) {
            return empty("No máximo 3 acessórios por look.");
        }

        List<String> missing = new ArrayList<>();
        if (footwearItems.isEmpty()) {
            missing.add(Lang.t("Nenhum calçado disponível que atenda a esta ocasião."));
        }
        if (onlyOnes.isEmpty() && (tops.isEmpty() || bottoms.isEmpty())) {
            missing.add(Lang.t("Faltam peças disponíveis de cima e de baixo (ou uma peça única) para esta ocasião."));
        }
        if (!missing.isEmpty()) {
            return new Result(List.of(), missing);
        }

        List<Candidate> layerOptions = new ArrayList<>();
        if (!pinnedLayer && !rest.requireLayer()) {
            layerOptions.add(null);
        }
        layerOptions.addAll(layers);

        List<SuggestedLook> candidates = new ArrayList<>();
        for (List<Candidate> partial : bodies(tops, bottoms, onlyOnes)) {
            for (Candidate footwear : footwearItems) {
                if (!compatible(partial, footwear)) {
                    continue;
                }
                List<Candidate> withFootwear = add(partial, footwear);
                for (Candidate layer : layerOptions) {
                    if (layer != null && !compatible(withFootwear, layer)) {
                        continue;
                    }
                    List<Candidate> items = layer == null ? withFootwear : add(withFootwear, layer);
                    List<Candidate> allOnes = mergeExtras(items, extras);
                    if (allOnes == null) {
                        continue;
                    }
                    SuggestedLook look = build(allOnes);
                    if (look != null) {
                        candidates.add(look);
                    }
                }
            }
        }

        if (candidates.isEmpty()) {
            return new Result(List.of(), reasonsNothingWasLeft());
        }

        Collections.shuffle(candidates, rnd);
        candidates.sort(Comparator.comparingInt(SuggestedLook::score).reversed());
        List<SuggestedLook> finalistas = new ArrayList<>(candidates.subList(0, Math.min(FINALISTS, candidates.size())));
        boolean lookHasBag = pinnedBag;
        if (!lookHasBag && !bags.isEmpty()) {
            finalistas = finalistas.stream().map(l -> withBestBag(l, bags)).collect(Collectors.toList());
            finalistas.sort(Comparator.comparingInt(SuggestedLook::score).reversed());
        }
        if (rest.includeAccessories()) {
            List<Candidate> pinned = pinnedPieces.getOrDefault(Slot.ACESSORIO, List.of());
            List<Candidate> accessories = throttle(bySlot.getOrDefault(Slot.ACESSORIO, List.of())).stream()
                    .filter(a -> !pinned.contains(a)).toList();
            if (!accessories.isEmpty()) {
                finalistas = finalistas.stream().map(l -> withAccessories(l, accessories)).collect(Collectors.toList());
                finalistas.sort(Comparator.comparingInt(SuggestedLook::score).reversed());
            }
        }
        return new Result(vary(finalistas), List.of());
    }

    // ---------- per-piece filters (RN-09, RN-10) ----------

    private boolean satisfiesAlone(Candidate c) {
        if (ex.bannedCategories().contains(c.categoryId()) || rest.excludedCategories().contains(c.categoryId())) {
            return false;
        }
        if (c.formality() != null && c.formality() < ex.minimumFormality()) {
            return false;
        }
        return !(c.slot() == Slot.CALCADO && ex.closedFootwear() && c.openFootwear());
    }

    private String pinnedConflict(Map<Slot, List<Candidate>> pinnedPieces) {
        for (Map.Entry<Slot, List<Candidate>> e : pinnedPieces.entrySet()) {
            if (e.getKey() != Slot.ACESSORIO && e.getValue().size() > 1) {
                return Lang.t("Você fixou mais de uma peça na mesma posição.");
            }
        }
        if (pinnedPieces.containsKey(Slot.PECA_UNICA) && (pinnedPieces.containsKey(Slot.TOPO) || pinnedPieces.containsKey(Slot.BASE))) {
            return Lang.t("Peça única ocupa a parte de cima e a de baixo: não dá para fixar as três.");
        }
        return null;
    }

    private List<Candidate> list(Slot slot, Map<Slot, List<Candidate>> bySlot, Map<Slot, List<Candidate>> pinnedPieces) {
        if (pinnedPieces.containsKey(slot)) {
            return pinnedPieces.get(slot);
        }
        return throttle(bySlot.getOrDefault(slot, List.of()));
    }

    /**
     * Keeps the longest-idle ones and fills up with random picks, so a large wardrobe does not explode into
     * combinations.
     */
    private List<Candidate> throttle(List<Candidate> l) {
        if (l.size() <= MAX_PER_SLOT) {
            return l;
        }
        List<Candidate> sortedOne = new ArrayList<>(l);
        Collections.shuffle(sortedOne, rnd);
        sortedOne.sort(PARADA);
        List<Candidate> chosenOnes = new ArrayList<>(sortedOne.subList(0, IDLE_PIECES_KEPT));
        List<Candidate> rest = new ArrayList<>(sortedOne.subList(IDLE_PIECES_KEPT, sortedOne.size()));
        Collections.shuffle(rest, rnd);
        chosenOnes.addAll(rest.subList(0, MAX_PER_SLOT - IDLE_PIECES_KEPT));
        return chosenOnes;
    }

    // ---------- assembly ----------

    private List<List<Candidate>> bodies(List<Candidate> tops, List<Candidate> bottoms, List<Candidate> onlyOnes) {
        List<List<Candidate>> bodies = new ArrayList<>();
        for (Candidate t : tops) {
            for (Candidate b : bottoms) {
                if (evaluate(t, b).eliminated()) {
                    cutByTaste = true;
                    continue;
                }
                bodies.add(List.of(t, b));
            }
        }
        onlyOnes.forEach(u -> bodies.add(List.of(u)));
        return bodies;
    }

    private List<Candidate> add(List<Candidate> items, Candidate newOne) {
        List<Candidate> r = new ArrayList<>(items);
        r.add(newOne);
        return r;
    }

    /** Adds the pinned bag and accessories, checking the pairs; null if any breaks a rule. */
    private List<Candidate> mergeExtras(List<Candidate> items, List<Candidate> extras) {
        List<Candidate> r = new ArrayList<>(items);
        for (Candidate e : extras) {
            if (!compatible(r, e)) {
                return null;
            }
            r.add(e);
        }
        return r;
    }

    private boolean compatible(List<Candidate> currentOnes, Candidate newOne) {
        for (Candidate a : currentOnes) {
            if (evaluate(a, newOne).eliminated()) {
                cutByTaste = true;
                return false;
            }
        }
        return true;
    }

    /**
     * Completes the look with the highest-scoring bag; a bag that breaks no rule goes in even without an extra
     * point.
     */
    private SuggestedLook withBestBag(SuggestedLook base, List<Candidate> bags) {
        SuggestedLook best = null;
        for (Candidate bag : bags) {
            if (!compatible(base.items(), bag)) {
                continue;
            }
            SuggestedLook com = build(add(base.items(), bag));
            if (com != null && (best == null || com.score() > best.score())) {
                best = com;
            }
        }
        return best != null ? best : base;
    }

    /**
     * Completes with up to {@link #MAX_SUGGESTED_ACCESSORIES} accessories that break no rule, the highest
     * scoring ones.
     */
    private SuggestedLook withAccessories(SuggestedLook base, List<Candidate> accessories) {
        SuggestedLook current = base;
        long alreadyHas = base.items().stream().filter(i -> i.slot() == Slot.ACESSORIO).count();
        for (long n = alreadyHas; n < MAX_SUGGESTED_ACCESSORIES; n++) {
            SuggestedLook best = null;
            for (Candidate a : accessories) {
                if (current.items().contains(a) || !compatible(current.items(), a)) {
                    continue;
                }
                SuggestedLook com = build(add(current.items(), a));
                if (com != null && (best == null || com.score() > best.score())) {
                    best = com;
                }
            }
            if (best == null) {
                break;
            }
            current = best;
        }
        return current;
    }

    /** Checks the whole look and scores it; null if it breaks dress code, weather or third piece. */
    private SuggestedLook build(List<Candidate> items) {
        Candidate layer = items.stream().filter(i -> i.slot() == Slot.TERCEIRA_PECA).findFirst().orElse(null);

        Integer formality = items.stream().map(Candidate::formality).filter(f -> f != null)
                .min(Comparator.naturalOrder()).orElse(null); // RN-11: the lowest one sets the level of the whole look
        if (formality != null && formality < ex.minimumFormality()) {
            return null;
        }
        if (layer == null && rest.requireLayer()) {
            cutByLayer = true;
            return null;
        }
        boolean needsLayer = items.stream().anyMatch(
                i -> (i.slot() == Slot.TOPO || i.slot() == Slot.PECA_UNICA) && !i.wornAlone());
        if (layer == null && needsLayer && ex.minimumFormality() >= 3) { // RN-15
            cutByLayer = true;
            return null;
        }

        Integer without = items.stream().filter(i -> i.slot() == Slot.TOPO || i.slot() == Slot.BASE
                        || i.slot() == Slot.PECA_UNICA)
                .map(Candidate::thermalBand).filter(f -> f != null).max(Comparator.naturalOrder()).orElse(null);
        Integer com = null;
        if (layer != null) {
            com = without == null ? null : layer.thermalBand() == null ? without
                    : Math.min(5, without + layer.thermalBand() - 1);
        }
        List<String> warnings = new ArrayList<>();
        if (without != null) {
            Integer effective = com != null ? com : without;
            if (ex.hot() && without > HOT_LIMIT || ex.cold() && effective < COLD_LIMIT) { // RN-14
                cutByWeather = true;
                return null;
            }
        } else if (ex.hot() || ex.cold()) {
            warnings.add(Lang.t("Sem faixa térmica cadastrada nas peças: não deu para conferir o clima."));
        }

        List<String> reasons = new ArrayList<>();
        int points = 0;
        Set<String> pairWarnings = new LinkedHashSet<>();
        for (int i = 0; i < items.size(); i++) {
            for (int j = i + 1; j < items.size(); j++) {
                Evaluation a = evaluate(items.get(i), items.get(j));
                points += a.points();
                if (a.reason() != null) {
                    reasons.add(a.reason());
                }
                if (a.warning() != null) {
                    pairWarnings.add(a.warning());
                }
            }
        }
        warnings.addAll(pairWarnings);

        Candidate idle = items.stream().filter(i -> mostIdle.contains(i.id())).findFirst().orElse(null);
        if (idle != null) {
            points += IDLE_POINTS;
            reasons.add(Lang.t("{0} está parada há mais tempo (+{1})", idle.label(), IDLE_POINTS));
        }
        if (formality != null && formality > ex.minimumFormality()) {
            points += SPARE_FORMALITY_POINTS;
            reasons.add(Lang.t("Formalidade {0}, acima do mínimo {1} (+{2})", formality, ex.minimumFormality(),
                    SPARE_FORMALITY_POINTS));
        }
        if (items.stream().anyMatch(i -> i.formality() == null)) {
            warnings.add(Lang.t("Há peça sem formalidade cadastrada: ela não entra na conta do dress code."));
        }

        List<Candidate> sortedList = new ArrayList<>(items);
        sortedList.sort(Comparator.comparingInt(i -> LookValidator.collageOrder(i.slot())));
        return new SuggestedLook(sortedList, points, reasons, warnings, formality, without, com, layer != null);
    }

    // ---------- pairs (RN-16 to RN-21) ----------

    private Evaluation evaluate(Candidate a, Candidate b) {
        return pairs.computeIfAbsent(Taste.Pair.from(a.id(), b.id()), k -> calculate(a, b));
    }

    private Evaluation calculate(Candidate a, Candidate b) {
        Verdict specific = taste.pieces().get(Taste.Pair.from(a.id(), b.id())); // RN-21: the specific beats the general
        if (specific == Verdict.NAO_COMBINA) {
            return new Evaluation(true, 0, null, null);
        }
        if (specific == Verdict.COMBINA) {
            return new Evaluation(false, LIKED_PAIR_POINTS,
                    Lang.t("{0} com {1}: você marcou que combinam (+{2})", a.label(), b.label(), LIKED_PAIR_POINTS), null);
        }
        String positive = null;
        String refusedOne = null;
        int refusedWeight = 0;
        for (Long x : a.colors()) {
            for (Long y : b.colors()) {
                if (x.equals(y)) {
                    continue;
                }
                Verdict v = taste.colors().get(Taste.Pair.from(x, y));
                if (v == Verdict.NAO_COMBINA) { // RN-20: eliminates the look, does not just take a point
                    return new Evaluation(true, 0, null, null);
                }
                if (v == Verdict.COMBINA && positive == null) {
                    boolean learned = taste.learnedOnes().contains(Taste.Pair.from(x, y));
                    positive = Lang.t(learned ? "{0} com {1}: você costuma usar junto (+{2})"
                            : "{0} com {1}: você gosta dessa combinação (+{2})",
                            Lang.t(taste.colorNameOf(x)), Lang.t(taste.colorNameOf(y)), LIKED_PAIR_POINTS);
                } else if (v == null) {
                    Integer weight = taste.weights().get(Taste.Pair.from(x, y));
                    if (weight != null && weight <= PENALIZING_WEIGHT && (refusedOne == null || weight < refusedWeight)) {
                        refusedOne = Lang.t(weight == -1 ? "{0} com {1}: você recusou essa combinação {2} vez ({3})"
                                : "{0} com {1}: você recusou essa combinação {2} vezes ({3})",
                                Lang.t(taste.colorNameOf(x)), Lang.t(taste.colorNameOf(y)), -weight,
                                REFUSED_PAIR_POINTS);
                        refusedWeight = weight;
                    }
                }
            }
        }
        String warning = a.patterned() && b.patterned() // RN-17
                ? Lang.t("{0} e {1} são estampadas: confira se não brigam.", a.label(), b.label()) : null;
        if (positive != null) {
            return new Evaluation(false, LIKED_PAIR_POINTS, positive, warning);
        }
        if (refusedOne != null) { // a positive preference always beats a refusal; there is none here
            return new Evaluation(false, REFUSED_PAIR_POINTS, refusedOne, warning);
        }
        return warning == null ? Evaluation.NEUTRA : new Evaluation(false, 0, null, warning);
    }

    // ---------- choosing the 5 ----------

    /** Takes the best ones, without repeating the same top or bottom more than twice. */
    private List<SuggestedLook> vary(List<SuggestedLook> sortedList) {
        List<SuggestedLook> chosen = new ArrayList<>();
        Map<Long, Integer> usages = new HashMap<>();
        for (SuggestedLook l : sortedList) {
            if (chosen.size() == MAX_LOOKS) {
                break;
            }
            Set<Long> ids = mainOnes(l);
            if (ids.stream().allMatch(id -> usages.getOrDefault(id, 0) < MAX_REPEATS_OF_SAME_PIECE)) {
                chosen.add(l);
                ids.forEach(id -> usages.merge(id, 1, Integer::sum));
            }
        }
        Set<SuggestedLook> alreadySet = new HashSet<>(chosen);
        for (SuggestedLook l : sortedList) {
            if (chosen.size() == MAX_LOOKS) {
                break;
            }
            if (alreadySet.add(l)) {
                chosen.add(l);
            }
        }
        chosen.sort(Comparator.comparingInt(SuggestedLook::score).reversed());
        return chosen;
    }

    private Set<Long> mainOnes(SuggestedLook l) {
        return l.items().stream()
                .filter(i -> i.slot() == Slot.TOPO || i.slot() == Slot.BASE || i.slot() == Slot.PECA_UNICA)
                .map(Candidate::id).collect(Collectors.toSet());
    }

    private Result empty(String notice) {
        return new Result(List.of(), List.of(Lang.t(notice)));
    }

    private List<String> reasonsNothingWasLeft() {
        List<String> m = new ArrayList<>();
        if (cutByTaste) {
            m.add(Lang.t("Combinações foram descartadas por pares de peças ou de cores que você marcou como não combinam."));
        }
        if (cutByWeather) {
            m.add(Lang.t("Combinações foram descartadas pelo clima: ambiente frio pede peças mais quentes e ambiente quente "
                    + "pede peças leves. Confira a faixa térmica das peças."));
        }
        if (cutByLayer) {
            m.add(Lang.t("Combinações foram descartadas por faltar terceira peça (pedida por você ou exigida pela "
                    + "formalidade) ou por não haver terceira peça disponível."));
        }
        if (m.isEmpty()) {
            m.add(Lang.t("Nenhuma combinação passou nas regras desta ocasião com as peças disponíveis."));
        }
        return m;
    }
}
