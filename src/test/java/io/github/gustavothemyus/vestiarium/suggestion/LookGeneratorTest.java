package io.github.gustavothemyus.vestiarium.suggestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.gustavothemyus.vestiarium.look.LookValidator;
import io.github.gustavothemyus.vestiarium.piece.PieceSummary;
import io.github.gustavothemyus.vestiarium.piece.Slot;
import io.github.gustavothemyus.vestiarium.shared.Verdict;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** One rule per test (RNF-10): RN-09 to RN-24, plus the RF-24 restrictions. No database. */
class LookGeneratorTest {

    // colors
    static final long WHITE = 1, BLUE = 2, BLACK = 3, VERMELHO = 4, VINHO = 5, NAVY = 6;
    // categories
    static final long CAMISETA = 10, BLUSA = 11, CALCA = 12, TENIS = 13, SANDAL = 14, CARDIGA = 15, REGATA = 16;

    static int nextId = 1;

    static Candidate piece(Slot slot, long category, Long color, Integer formality, Integer band) {
        return new Candidate((long) nextId++, slot.name().toLowerCase() + nextId, slot, category, color, null,
                formality, band, false, true, category == SANDAL, null, 0, null);
    }

    static Candidate com(Candidate c, boolean patterned, boolean wornAlone, LocalDate usage, int times) {
        return new Candidate(c.id(), c.label(), c.slot(), c.categoryId(), c.primaryColorId(), c.secondaryColorId(),
                c.formality(), c.thermalBand(), patterned, wornAlone, c.openFootwear(), usage, times, null);
    }

    static Requirements day(int formality, boolean closed, Set<Long> banned, boolean cold, boolean hot) {
        return new Requirements(formality, closed, banned, cold, hot);
    }

    static final Requirements QUALQUER = day(1, false, Set.of(), false, false);

    static Result generate(List<Candidate> pieces, Requirements ex, Taste taste, Constraints r) {
        return new LookGenerator(ex, taste, r, new Random(42)).generate(pieces);
    }

    static Taste taste(Map<Taste.Pair, Verdict> colors, Map<Taste.Pair, Verdict> pieces) {
        return new Taste(colors, pieces, Map.of(WHITE, "Branco", BLUE, "Azul", BLACK, "Preto", VERMELHO, "Vermelho",
                VINHO, "Vinho", NAVY, "Azul-marinho"));
    }

    static Map<Taste.Pair, Verdict> color(long a, long b, Verdict v) {
        Map<Taste.Pair, Verdict> m = new HashMap<>();
        m.put(Taste.Pair.from(a, b), v);
        return m;
    }

    static List<Candidate> basic(Long topColor, Long bottomColor) {
        return new ArrayList<>(List.of(piece(Slot.TOPO, BLUSA, topColor, 3, 2), piece(Slot.BASE, CALCA, bottomColor, 3, 2),
                piece(Slot.CALCADO, TENIS, BLACK, 3, 2)));
    }

    static boolean contains(SuggestedLook l, Candidate c) {
        return l.items().stream().anyMatch(i -> i.id().equals(c.id()));
    }

    // ---------- composition (RN-01 to RN-04) ----------

    @Test
    void everySuggestedLookPassesCompositionRules() {
        List<Candidate> p = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            p.add(piece(Slot.TOPO, BLUSA, WHITE, 3, 2));
            p.add(piece(Slot.BASE, CALCA, BLUE, 3, 2));
            p.add(piece(Slot.CALCADO, TENIS, BLACK, 3, 2));
            p.add(piece(Slot.TERCEIRA_PECA, CARDIGA, VINHO, 3, 3));
            p.add(piece(Slot.BOLSA, 20, NAVY, 3, null));
            p.add(piece(Slot.PECA_UNICA, 21, VINHO, 3, 2));
        }
        Result r = generate(p, QUALQUER, Taste.empty(), Constraints.none());

        assertEquals(5, r.looks().size());
        for (SuggestedLook l : r.looks()) {
            List<PieceSummary> summaries = l.items().stream()
                    .map(c -> new PieceSummary(c.id(), c.label(), c.slot(), c.categoryId(), c.primaryColorId(), null, true))
                    .toList();
            LookValidator.validate(summaries); // RN-01 to RN-04: does not throw
        }
    }

    // ---------- dress code (RN-09 to RN-12) ----------

    @Test
    void categoryBannedForOccasionNeverAppears() {
        List<Candidate> p = basic(WHITE, BLUE);
        Candidate tshirt = piece(Slot.TOPO, CAMISETA, BLACK, 3, 2);
        p.add(tshirt);

        Result r = generate(p, day(1, false, Set.of(CAMISETA), false, false), Taste.empty(), Constraints.none());

        assertFalse(r.looks().isEmpty());
        r.looks().forEach(l -> assertFalse(contains(l, tshirt), "camiseta é proibida no escritório (RN-10)"));
    }

    @Test
    void lookFormalityIsTheLowestAndPiecesBelowMinimumAreOut() {
        List<Candidate> p = basic(WHITE, BLUE);
        Candidate informal = piece(Slot.TOPO, BLUSA, BLACK, 2, 2);
        p.add(informal);

        Result r = generate(p, day(3, false, Set.of(), false, false), Taste.empty(), Constraints.none());

        assertEquals(1, r.looks().size());
        assertFalse(contains(r.looks().get(0), informal), "formalidade 2 puxaria o look abaixo do mínimo 3 (RN-11)");
        assertEquals(3, r.looks().get(0).formality());
    }

    @Test
    void closedFootwearOccasionGetsNoSandal() {
        List<Candidate> p = basic(WHITE, BLUE);
        Candidate sandal = piece(Slot.CALCADO, SANDAL, WHITE, 3, 1);
        p.add(sandal);

        Result closed = generate(p, day(1, true, Set.of(), false, false), Taste.empty(), Constraints.none());
        Result free = generate(p, QUALQUER, Taste.empty(), Constraints.none());

        closed.looks().forEach(l -> assertFalse(contains(l, sandal)));
        assertTrue(free.looks().stream().anyMatch(l -> contains(l, sandal)));
    }

    // ---------- compatibility (RN-16 to RN-21) ----------

    @Test
    void clashingPiecePairNeverAppearsTogether() {
        List<Candidate> p = basic(WHITE, BLUE);
        Candidate otherBottom = piece(Slot.BASE, CALCA, VINHO, 3, 2);
        p.add(otherBottom);
        Candidate top = p.get(0);
        Map<Taste.Pair, Verdict> pieces = color(top.id(), otherBottom.id(), Verdict.NAO_COMBINA);

        Result r = generate(p, QUALQUER, taste(Map.of(), pieces), Constraints.none());

        assertFalse(r.looks().isEmpty());
        r.looks().forEach(l -> assertFalse(contains(l, top) && contains(l, otherBottom), "RN-16"));
    }

    @Test
    void dislikedColorPairEliminatesTheWholeLook() {
        List<Candidate> p = new ArrayList<>(List.of(piece(Slot.TOPO, BLUSA, BLACK, 3, 2),
                piece(Slot.BASE, CALCA, VERMELHO, 3, 2), piece(Slot.CALCADO, TENIS, WHITE, 3, 2)));

        Result r = generate(p, QUALQUER, taste(color(BLACK, VERMELHO, Verdict.NAO_COMBINA), Map.of()),
                Constraints.none());

        assertTrue(r.looks().isEmpty(), "preto com vermelho não aparece (RN-20)");
        assertFalse(r.notices().isEmpty());
    }

    @Test
    void neutralColorMatchesAllUnlessMarkedOtherwise() {
        // black (neutral) with red passes when there is no record against it (RN-18)
        List<Candidate> p = new ArrayList<>(List.of(piece(Slot.TOPO, BLUSA, BLACK, 3, 2),
                piece(Slot.BASE, CALCA, VERMELHO, 3, 2), piece(Slot.CALCADO, TENIS, WHITE, 3, 2)));

        assertEquals(1, generate(p, QUALQUER, Taste.empty(), Constraints.none()).looks().size());
    }

    @Test
    void piecePairVerdictBeatsColorPreference() { // RN-21
        Candidate top = piece(Slot.TOPO, BLUSA, BLACK, 3, 2);
        Candidate base = piece(Slot.BASE, CALCA, VERMELHO, 3, 2);
        List<Candidate> p = new ArrayList<>(List.of(top, base, piece(Slot.CALCADO, TENIS, WHITE, 3, 2)));
        var dislikedColors = color(BLACK, VERMELHO, Verdict.NAO_COMBINA);

        Result released = generate(p, QUALQUER, taste(dislikedColors, color(top.id(), base.id(), Verdict.COMBINA)),
                Constraints.none());
        assertEquals(1, released.looks().size(), "par de peças COMBINA vence a cor NAO_COMBINA");

        var likedColors = color(BLACK, VERMELHO, Verdict.COMBINA);
        Result blocked = generate(p, QUALQUER, taste(likedColors, color(top.id(), base.id(), Verdict.NAO_COMBINA)),
                Constraints.none());
        assertTrue(blocked.looks().isEmpty(), "par de peças NAO_COMBINA vence a cor COMBINA");
    }

    @Test
    void twoPatternedPiecesWarnUnlessPairAlreadyMatches() { // RN-17
        Candidate top = com(piece(Slot.TOPO, BLUSA, WHITE, 3, 2), true, true, null, 0);
        Candidate base = com(piece(Slot.BASE, CALCA, BLUE, 3, 2), true, true, null, 0);
        List<Candidate> p = new ArrayList<>(List.of(top, base, piece(Slot.CALCADO, TENIS, BLACK, 3, 2)));

        Result r = generate(p, QUALQUER, Taste.empty(), Constraints.none());
        assertEquals(1, r.looks().size(), "alerta não elimina");
        assertTrue(r.looks().get(0).warnings().stream().anyMatch(a -> a.contains("estampadas")));

        Result matches = generate(p, QUALQUER, taste(Map.of(), color(top.id(), base.id(), Verdict.COMBINA)),
                Constraints.none());
        assertTrue(matches.looks().get(0).warnings().stream().noneMatch(a -> a.contains("estampadas")));
    }

    // ---------- scoring (RN-19) ----------

    @Test
    void scoreAddsLikedColorVerdictIdleAndSpareFormality() {
        Candidate top = com(piece(Slot.TOPO, BLUSA, WHITE, 4, 2), false, true, LocalDate.of(2026, 1, 1), 5);
        Candidate base = com(piece(Slot.BASE, CALCA, BLUE, 4, 2), false, true, LocalDate.of(2026, 1, 1), 5);
        Candidate footwear = com(piece(Slot.CALCADO, TENIS, BLACK, 4, 2), false, true, LocalDate.of(2026, 1, 1), 5);
        List<Candidate> p = new ArrayList<>(List.of(top, base, footwear));

        // no taste at all: only the spare formality (4 > 3) and the idle piece (the only one in each position)
        SuggestedLook neutralOne = generate(p, day(3, false, Set.of(), false, false), Taste.empty(), Constraints.none())
                .looks().get(0);
        assertEquals(LookGenerator.IDLE_POINTS + LookGenerator.SPARE_FORMALITY_POINTS, neutralOne.score());

        // + positive color (white with blue) = +3
        SuggestedLook withColor = generate(p, day(3, false, Set.of(), false, false),
                taste(color(WHITE, BLUE, Verdict.COMBINA), Map.of()), Constraints.none()).looks().get(0);
        assertEquals(neutralOne.score() + 3, withColor.score());
        assertTrue(withColor.reasons().stream().anyMatch(m -> m.contains("Branco com Azul")), "RN-23: mostra o motivo");

        // + positive verdict for the piece pair = +3 (replaces the color of the same pair, RN-21)
        SuggestedLook withVerdict = generate(p, day(3, false, Set.of(), false, false),
                taste(color(WHITE, BLUE, Verdict.COMBINA), color(top.id(), base.id(), Verdict.COMBINA)),
                Constraints.none()).looks().get(0);
        assertEquals(neutralOne.score() + 3, withVerdict.score(), "o par conta uma vez: específico vence geral");
    }

    @Test
    void rankingPrefersLikedColorLook() {
        Candidate whiteTop = piece(Slot.TOPO, BLUSA, WHITE, 3, 2);
        Candidate wineTop = piece(Slot.TOPO, BLUSA, VINHO, 3, 2);
        Candidate base = piece(Slot.BASE, CALCA, BLUE, 3, 2);
        List<Candidate> p = new ArrayList<>(List.of(whiteTop, wineTop, base, piece(Slot.CALCADO, TENIS, BLACK, 3, 2)));

        Result r = generate(p, QUALQUER, taste(color(WHITE, BLUE, Verdict.COMBINA), Map.of()), Constraints.none());

        assertEquals(2, r.looks().size());
        assertTrue(contains(r.looks().get(0), whiteTop), "branco com azul vem primeiro (RF-30)");
    }

    // ---------- learning (RN-22, RN-23) ----------

    static Taste weightedTaste(Map<Taste.Pair, Verdict> colors, java.util.Set<Taste.Pair> learnedOnes,
                               Map<Taste.Pair, Integer> weights) {
        return new Taste(colors, Map.of(), Map.of(WHITE, "Branco", BLUE, "Azul", BLACK, "Preto", VERMELHO, "Vermelho",
                VINHO, "Vinho", NAVY, "Azul-marinho"), learnedOnes, weights);
    }

    @Test
    void learnedPairScoresAndShowsItWasLearned() {
        List<Candidate> p = basic(WHITE, BLUE);
        var pair = Taste.Pair.from(WHITE, BLUE);

        SuggestedLook l = generate(p, QUALQUER, weightedTaste(color(WHITE, BLUE, Verdict.COMBINA), Set.of(pair), Map.of()),
                Constraints.none()).looks().get(0);

        assertTrue(l.reasons().stream().anyMatch(m -> m.contains("costuma usar junto") && m.contains("+3")),
                l.reasons().toString());
    }

    @Test
    void repeatedlyRefusedPairLosesAPointButStays() {
        Candidate whiteTop = piece(Slot.TOPO, BLUSA, WHITE, 3, 2);
        Candidate wineTop = piece(Slot.TOPO, BLUSA, VINHO, 3, 2);
        Candidate base = piece(Slot.BASE, CALCA, BLUE, 3, 2);
        List<Candidate> p = new ArrayList<>(List.of(whiteTop, wineTop, base, piece(Slot.CALCADO, TENIS, BLACK, 3, 2)));
        var weights = Map.of(Taste.Pair.from(WHITE, BLUE), -2);

        Result r = generate(p, QUALQUER, weightedTaste(Map.of(), Set.of(), weights), Constraints.none());

        assertEquals(2, r.looks().size(), "recusa não elimina (só 'não gosta' marcado por ela elimina)");
        assertTrue(contains(r.looks().get(0), wineTop), "o par recusado vai para o fim");
        SuggestedLook refused = r.looks().get(1);
        assertEquals(r.looks().get(0).score() + LookGenerator.REFUSED_PAIR_POINTS, refused.score(),
                "o desconto é de 1 ponto e só neste look");
        assertTrue(refused.reasons().stream().anyMatch(m -> m.contains("recusou essa combinação 2 vezes") && m.contains("-1")),
                refused.reasons().toString());
    }

    @Test
    void fewRefusalsDoNotPenalizeLikedPair() {
        List<Candidate> p = basic(WHITE, BLUE);
        var pair = Taste.Pair.from(WHITE, BLUE);

        SuggestedLook oneRefusal = generate(p, QUALQUER, weightedTaste(Map.of(), Set.of(), Map.of(pair, -1)),
                Constraints.none()).looks().get(0);
        assertTrue(oneRefusal.reasons().stream().noneMatch(m -> m.contains("recusou")), "uma recusa só não pesa");

        SuggestedLook likesButRefused = generate(p, QUALQUER,
                weightedTaste(color(WHITE, BLUE, Verdict.COMBINA), Set.of(), Map.of(pair, -4)),
                Constraints.none()).looks().get(0);
        assertTrue(likesButRefused.reasons().stream().noneMatch(m -> m.contains("recusou")),
                "o que ela marcou como gosto vence a contagem de recusa");
    }

    // ---------- weather and third piece (RN-13 to RN-15, RN-24) ----------

    @Test
    void oppositeWeatherOccasionsOnlyGetLooksWithBridgingLayer() {
        // office (cold) + college (hot): light bottom that, with the third piece, stands the cold (RN-14, RN-24)
        Candidate light = piece(Slot.TOPO, BLUSA, WHITE, 3, 1);
        Candidate heavy = piece(Slot.TOPO, BLUSA, BLUE, 3, 5);
        Candidate base = piece(Slot.BASE, CALCA, NAVY, 3, 2);
        Candidate cardiga = piece(Slot.TERCEIRA_PECA, CARDIGA, VINHO, 3, 3);
        List<Candidate> p = new ArrayList<>(List.of(light, heavy, base, cardiga, piece(Slot.CALCADO, TENIS, BLACK, 3, 2)));

        Result r = generate(p, day(3, true, Set.of(), true, true), Taste.empty(), Constraints.none());

        assertEquals(1, r.looks().size());
        SuggestedLook l = r.looks().get(0);
        assertTrue(l.withLayer());
        assertTrue(contains(l, light) && !contains(l, heavy), "base pesada não aguenta o ambiente quente");
        assertTrue(l.bandWithoutLayer() <= LookGenerator.HOT_LIMIT);
        assertTrue(l.bandWithLayer() >= LookGenerator.COLD_LIMIT);
    }

    @Test
    void noLayerMeansNoLookForOppositeWeatherAndExplains() {
        List<Candidate> p = basic(WHITE, BLUE);

        Result r = generate(p, day(1, false, Set.of(), true, true), Taste.empty(), Constraints.none());

        assertTrue(r.looks().isEmpty());
        assertTrue(r.notices().stream().anyMatch(a -> a.contains("clima")));
    }

    @Test
    void pieceNotWornAloneNeedsLayerOnFormalOccasion() { // RN-15
        Candidate tankTop = com(piece(Slot.TOPO, REGATA, WHITE, 3, 1), false, false, null, 0);
        Candidate cardiga = piece(Slot.TERCEIRA_PECA, CARDIGA, VINHO, 3, 3);
        List<Candidate> p = new ArrayList<>(List.of(tankTop, piece(Slot.BASE, CALCA, BLUE, 3, 2),
                piece(Slot.CALCADO, TENIS, BLACK, 3, 2), cardiga));

        Result formal = generate(p, day(3, false, Set.of(), false, false), Taste.empty(), Constraints.none());
        assertFalse(formal.looks().isEmpty());
        formal.looks().forEach(l -> assertTrue(l.withLayer()));

        Result casual = generate(p, day(2, false, Set.of(), false, false), Taste.empty(), Constraints.none());
        assertTrue(casual.looks().stream().anyMatch(l -> !l.withLayer()), "abaixo de 3 pode ir sozinha");
    }

    @Test
    void completesLookWithCompatibleBagEvenWithoutExtraPoints() {
        List<Candidate> p = basic(WHITE, BLUE);
        Candidate bag = piece(Slot.BOLSA, 20, NAVY, 3, null);
        p.add(bag);

        Result r = generate(p, QUALQUER, Taste.empty(), Constraints.none());

        assertEquals(1, r.looks().size());
        assertTrue(contains(r.looks().get(0), bag), "RN-03: bolsa é slot próprio e completa o look");
    }

    @Test
    void clashingBagIsLeftOutButLookStillComes() {
        List<Candidate> p = basic(WHITE, BLUE);
        Candidate bag = piece(Slot.BOLSA, 20, VERMELHO, 3, null);
        p.add(bag);

        Result r = generate(p, QUALQUER, taste(Map.of(), color(p.get(0).id(), bag.id(), Verdict.NAO_COMBINA)),
                Constraints.none());

        assertEquals(1, r.looks().size());
        assertFalse(contains(r.looks().get(0), bag));
    }

    // ---------- accessories ----------

    static final Constraints WITH_ACCESSORIES = new Constraints(Set.of(), Set.of(), false, true);
    static final long BRINCO = 30;

    @Test
    void completesLookWithUpToTwoAvailableAccessories() {
        List<Candidate> p = basic(WHITE, BLUE);
        for (int i = 0; i < 4; i++) {
            p.add(piece(Slot.ACESSORIO, BRINCO, NAVY, 3, null));
        }

        SuggestedLook l = generate(p, QUALQUER, Taste.empty(), WITH_ACCESSORIES).looks().get(0);

        assertEquals(LookGenerator.MAX_SUGGESTED_ACCESSORIES,
                l.items().stream().filter(c -> c.slot() == Slot.ACESSORIO).count());
    }

    @Test
    void withoutAccessoryRequestSuggestsNone() {
        List<Candidate> p = basic(WHITE, BLUE);
        p.add(piece(Slot.ACESSORIO, BRINCO, NAVY, 3, null));

        SuggestedLook l = generate(p, QUALQUER, Taste.empty(), Constraints.none()).looks().get(0);

        assertTrue(l.items().stream().noneMatch(c -> c.slot() == Slot.ACESSORIO));
    }

    @Test
    void accessoryClashingWithAPieceIsLeftOut() {
        List<Candidate> p = basic(WHITE, BLUE);
        Candidate bad = piece(Slot.ACESSORIO, BRINCO, VERMELHO, 3, null);
        Candidate good = piece(Slot.ACESSORIO, BRINCO, NAVY, 3, null);
        p.add(bad);
        p.add(good);

        SuggestedLook l = generate(p, QUALQUER, taste(Map.of(), color(p.get(0).id(), bad.id(), Verdict.NAO_COMBINA)),
                WITH_ACCESSORIES).looks().get(0);

        assertFalse(contains(l, bad));
        assertTrue(contains(l, good));
    }

    @Test
    void pinnedAccessoryCountsTowardLimitAndAnotherCompletesTheLook() {
        List<Candidate> p = basic(WHITE, BLUE);
        Candidate pinnedValue = piece(Slot.ACESSORIO, BRINCO, NAVY, 3, null);
        p.add(pinnedValue);
        p.add(piece(Slot.ACESSORIO, BRINCO, NAVY, 3, null));
        p.add(piece(Slot.ACESSORIO, BRINCO, NAVY, 3, null));

        SuggestedLook l = generate(p, QUALQUER, Taste.empty(),
                new Constraints(Set.of(pinnedValue.id()), Set.of(), false, true)).looks().get(0);

        assertTrue(contains(l, pinnedValue));
        assertEquals(2, l.items().stream().filter(c -> c.slot() == Slot.ACESSORIO).count(), "1 fixado + 1 sugerido");
    }

    // ---------- restrictions (RF-24) ----------

    @Test
    void pinningKeepsPieceInEveryLook() {
        Candidate pinnedOne = piece(Slot.TOPO, BLUSA, WHITE, 3, 2);
        List<Candidate> p = new ArrayList<>(List.of(pinnedOne, piece(Slot.TOPO, BLUSA, BLUE, 3, 2),
                piece(Slot.BASE, CALCA, NAVY, 3, 2), piece(Slot.BASE, CALCA, VINHO, 3, 2),
                piece(Slot.CALCADO, TENIS, BLACK, 3, 2)));

        Result r = generate(p, QUALQUER, Taste.empty(), new Constraints(Set.of(pinnedOne.id()), Set.of(), false));

        assertEquals(2, r.looks().size());
        r.looks().forEach(l -> assertTrue(contains(l, pinnedOne)));
    }

    @Test
    void pinningUnsuitablePieceWarnsInsteadOfHiding() {
        Candidate tshirt = piece(Slot.TOPO, CAMISETA, WHITE, 3, 2);
        List<Candidate> p = basic(BLUE, NAVY);
        p.add(tshirt);

        Result r = generate(p, day(1, false, Set.of(CAMISETA), false, false), Taste.empty(),
                new Constraints(Set.of(tshirt.id()), Set.of(), false));

        assertTrue(r.looks().isEmpty());
        assertTrue(r.notices().get(0).contains("fixou"));
    }

    @Test
    void deleteCategoryAndRemovePieceFromLooks() {
        Candidate cardiga = piece(Slot.TERCEIRA_PECA, CARDIGA, VINHO, 3, 3);
        List<Candidate> p = basic(WHITE, BLUE);
        p.add(cardiga);

        Result r = generate(p, QUALQUER, Taste.empty(), new Constraints(Set.of(), Set.of(CARDIGA), false));

        r.looks().forEach(l -> assertFalse(contains(l, cardiga)));
    }

    @Test
    void requiringLayerDiscardsLooksWithoutIt() {
        List<Candidate> p = basic(WHITE, BLUE);
        p.add(piece(Slot.TERCEIRA_PECA, CARDIGA, VINHO, 3, 3));

        Result r = generate(p, QUALQUER, Taste.empty(), new Constraints(Set.of(), Set.of(), true));

        assertEquals(1, r.looks().size());
        assertTrue(r.looks().get(0).withLayer());
    }

    // ---------- generation ----------

    @Test
    void warnsWhenNoFootwearIsAvailable() {
        List<Candidate> p = new ArrayList<>(List.of(piece(Slot.TOPO, BLUSA, WHITE, 3, 2), piece(Slot.BASE, CALCA, BLUE, 3, 2)));

        Result r = generate(p, QUALQUER, Taste.empty(), Constraints.none());

        assertTrue(r.looks().isEmpty());
        assertTrue(r.notices().get(0).contains("calçado"));
    }

    @Test
    void returnsAtMostFiveLooksWithoutRepeatingAPieceMoreThanTwice() {
        List<Candidate> p = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            p.add(piece(Slot.TOPO, BLUSA, WHITE, 3, 2));
            p.add(piece(Slot.BASE, CALCA, BLUE, 3, 2));
        }
        p.add(piece(Slot.CALCADO, TENIS, BLACK, 3, 2));
        p.add(piece(Slot.CALCADO, TENIS, WHITE, 3, 2));

        Result r = generate(p, QUALQUER, Taste.empty(), Constraints.none());

        assertEquals(5, r.looks().size());
        Map<Long, Integer> usages = new HashMap<>();
        r.looks().forEach(l -> l.items().stream().filter(i -> i.slot() == Slot.TOPO || i.slot() == Slot.BASE)
                .forEach(i -> usages.merge(i.id(), 1, Integer::sum)));
        assertTrue(usages.values().stream().allMatch(n -> n <= 2), usages.toString());
    }

    @Test
    void bigWardrobeGeneratesFast() {
        List<Candidate> p = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            p.add(piece(Slot.TOPO, BLUSA, (long) (i % 6) + 1, 3, 2));
            p.add(piece(Slot.BASE, CALCA, (long) (i % 6) + 1, 3, 2));
            p.add(piece(Slot.CALCADO, TENIS, (long) (i % 6) + 1, 3, 2));
            p.add(piece(Slot.TERCEIRA_PECA, CARDIGA, (long) (i % 6) + 1, 3, 3));
            p.add(piece(Slot.BOLSA, 20, (long) (i % 6) + 1, 3, null));
        }
        long start = System.nanoTime();
        Result r = generate(p, day(3, false, Set.of(), true, true), Taste.empty(), Constraints.none());
        long ms = (System.nanoTime() - start) / 1_000_000;

        assertEquals(5, r.looks().size());
        assertTrue(ms < 2000, "levou " + ms + " ms");
    }
}
