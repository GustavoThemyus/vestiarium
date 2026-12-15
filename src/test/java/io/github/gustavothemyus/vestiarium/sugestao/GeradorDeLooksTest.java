package io.github.gustavothemyus.vestiarium.sugestao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.gustavothemyus.vestiarium.look.LookValidador;
import io.github.gustavothemyus.vestiarium.peca.PecaResumo;
import io.github.gustavothemyus.vestiarium.peca.Slot;
import io.github.gustavothemyus.vestiarium.shared.Veredito;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Uma regra por teste (RNF-10): RN-09 a RN-24, mais as restrições de RF-24. Sem banco. */
class GeradorDeLooksTest {

    // cores
    static final long BRANCO = 1, AZUL = 2, PRETO = 3, VERMELHO = 4, VINHO = 5, MARINHO = 6;
    // categorias
    static final long CAMISETA = 10, BLUSA = 11, CALCA = 12, TENIS = 13, SANDALIA = 14, CARDIGA = 15, REGATA = 16;

    static int proximoId = 1;

    static Candidata peca(Slot slot, long categoria, Long cor, Integer formalidade, Integer faixa) {
        return new Candidata((long) proximoId++, slot.name().toLowerCase() + proximoId, slot, categoria, cor, null,
                formalidade, faixa, false, true, categoria == SANDALIA, null, 0, null);
    }

    static Candidata com(Candidata c, boolean estampada, boolean vesteSozinha, LocalDate uso, int vezes) {
        return new Candidata(c.id(), c.rotulo(), c.slot(), c.categoriaId(), c.corPrimariaId(), c.corSecundariaId(),
                c.formalidade(), c.faixaTermica(), estampada, vesteSozinha, c.calcadoAberto(), uso, vezes, null);
    }

    static Exigencias dia(int formalidade, boolean fechado, Set<Long> proibidas, boolean frio, boolean quente) {
        return new Exigencias(formalidade, fechado, proibidas, frio, quente);
    }

    static final Exigencias QUALQUER = dia(1, false, Set.of(), false, false);

    static Resultado gerar(List<Candidata> pecas, Exigencias ex, Gosto gosto, Restricoes r) {
        return new GeradorDeLooks(ex, gosto, r, new Random(42)).gerar(pecas);
    }

    static Gosto gosto(Map<Gosto.Par, Veredito> cores, Map<Gosto.Par, Veredito> pecas) {
        return new Gosto(cores, pecas, Map.of(BRANCO, "Branco", AZUL, "Azul", PRETO, "Preto", VERMELHO, "Vermelho",
                VINHO, "Vinho", MARINHO, "Azul-marinho"));
    }

    static Map<Gosto.Par, Veredito> cor(long a, long b, Veredito v) {
        Map<Gosto.Par, Veredito> m = new HashMap<>();
        m.put(Gosto.Par.de(a, b), v);
        return m;
    }

    static List<Candidata> basico(Long corTopo, Long corBase) {
        return new ArrayList<>(List.of(peca(Slot.TOPO, BLUSA, corTopo, 3, 2), peca(Slot.BASE, CALCA, corBase, 3, 2),
                peca(Slot.CALCADO, TENIS, PRETO, 3, 2)));
    }

    static boolean contem(LookSugerido l, Candidata c) {
        return l.itens().stream().anyMatch(i -> i.id().equals(c.id()));
    }

    // ---------- composição (RN-01 a RN-04) ----------

    @Test
    void todoLookSugeridoPassaNasRegrasDeComposicao() {
        List<Candidata> p = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            p.add(peca(Slot.TOPO, BLUSA, BRANCO, 3, 2));
            p.add(peca(Slot.BASE, CALCA, AZUL, 3, 2));
            p.add(peca(Slot.CALCADO, TENIS, PRETO, 3, 2));
            p.add(peca(Slot.TERCEIRA_PECA, CARDIGA, VINHO, 3, 3));
            p.add(peca(Slot.BOLSA, 20, MARINHO, 3, null));
            p.add(peca(Slot.PECA_UNICA, 21, VINHO, 3, 2));
        }
        Resultado r = gerar(p, QUALQUER, Gosto.vazio(), Restricoes.nenhuma());

        assertEquals(5, r.looks().size());
        for (LookSugerido l : r.looks()) {
            List<PecaResumo> resumos = l.itens().stream()
                    .map(c -> new PecaResumo(c.id(), c.rotulo(), c.slot(), c.categoriaId(), c.corPrimariaId(), null, true))
                    .toList();
            LookValidador.validar(resumos); // RN-01 a RN-04: não lança
        }
    }

    // ---------- dress code (RN-09 a RN-12) ----------

    @Test
    void categoriaProibidaNaOcasiaoNuncaAparece() {
        List<Candidata> p = basico(BRANCO, AZUL);
        Candidata camiseta = peca(Slot.TOPO, CAMISETA, PRETO, 3, 2);
        p.add(camiseta);

        Resultado r = gerar(p, dia(1, false, Set.of(CAMISETA), false, false), Gosto.vazio(), Restricoes.nenhuma());

        assertFalse(r.looks().isEmpty());
        r.looks().forEach(l -> assertFalse(contem(l, camiseta), "camiseta é proibida no escritório (RN-10)"));
    }

    @Test
    void formalidadeDoLookEAMenorDasPecasEPecaAbaixoDoMinimoFicaDeFora() {
        List<Candidata> p = basico(BRANCO, AZUL);
        Candidata informal = peca(Slot.TOPO, BLUSA, PRETO, 2, 2);
        p.add(informal);

        Resultado r = gerar(p, dia(3, false, Set.of(), false, false), Gosto.vazio(), Restricoes.nenhuma());

        assertEquals(1, r.looks().size());
        assertFalse(contem(r.looks().get(0), informal), "formalidade 2 puxaria o look abaixo do mínimo 3 (RN-11)");
        assertEquals(3, r.looks().get(0).formalidade());
    }

    @Test
    void ocasiaoQueExigeCalcadoFechadoNaoRecebeSandalia() {
        List<Candidata> p = basico(BRANCO, AZUL);
        Candidata sandalia = peca(Slot.CALCADO, SANDALIA, BRANCO, 3, 1);
        p.add(sandalia);

        Resultado fechado = gerar(p, dia(1, true, Set.of(), false, false), Gosto.vazio(), Restricoes.nenhuma());
        Resultado livre = gerar(p, QUALQUER, Gosto.vazio(), Restricoes.nenhuma());

        fechado.looks().forEach(l -> assertFalse(contem(l, sandalia)));
        assertTrue(livre.looks().stream().anyMatch(l -> contem(l, sandalia)));
    }

    // ---------- compatibilidade (RN-16 a RN-21) ----------

    @Test
    void parDePecasQueNaoCombinaNuncaApareceJunto() {
        List<Candidata> p = basico(BRANCO, AZUL);
        Candidata outraBase = peca(Slot.BASE, CALCA, VINHO, 3, 2);
        p.add(outraBase);
        Candidata topo = p.get(0);
        Map<Gosto.Par, Veredito> pecas = cor(topo.id(), outraBase.id(), Veredito.NAO_COMBINA);

        Resultado r = gerar(p, QUALQUER, gosto(Map.of(), pecas), Restricoes.nenhuma());

        assertFalse(r.looks().isEmpty());
        r.looks().forEach(l -> assertFalse(contem(l, topo) && contem(l, outraBase), "RN-16"));
    }

    @Test
    void parDeCoresQueElaNaoGostaEliminaOLookInteiro() {
        List<Candidata> p = new ArrayList<>(List.of(peca(Slot.TOPO, BLUSA, PRETO, 3, 2),
                peca(Slot.BASE, CALCA, VERMELHO, 3, 2), peca(Slot.CALCADO, TENIS, BRANCO, 3, 2)));

        Resultado r = gerar(p, QUALQUER, gosto(cor(PRETO, VERMELHO, Veredito.NAO_COMBINA), Map.of()),
                Restricoes.nenhuma());

        assertTrue(r.looks().isEmpty(), "preto com vermelho não aparece (RN-20)");
        assertFalse(r.avisos().isEmpty());
    }

    @Test
    void corNeutraCombinaComTudoExcetoSeElaMarcouQueNao() {
        // preto (neutra) com vermelho passa quando não há registro contrário (RN-18)
        List<Candidata> p = new ArrayList<>(List.of(peca(Slot.TOPO, BLUSA, PRETO, 3, 2),
                peca(Slot.BASE, CALCA, VERMELHO, 3, 2), peca(Slot.CALCADO, TENIS, BRANCO, 3, 2)));

        assertEquals(1, gerar(p, QUALQUER, Gosto.vazio(), Restricoes.nenhuma()).looks().size());
    }

    @Test
    void vereditoDoParDePecasVenceAPreferenciaDeCor() { // RN-21
        Candidata topo = peca(Slot.TOPO, BLUSA, PRETO, 3, 2);
        Candidata base = peca(Slot.BASE, CALCA, VERMELHO, 3, 2);
        List<Candidata> p = new ArrayList<>(List.of(topo, base, peca(Slot.CALCADO, TENIS, BRANCO, 3, 2)));
        var coresNao = cor(PRETO, VERMELHO, Veredito.NAO_COMBINA);

        Resultado liberado = gerar(p, QUALQUER, gosto(coresNao, cor(topo.id(), base.id(), Veredito.COMBINA)),
                Restricoes.nenhuma());
        assertEquals(1, liberado.looks().size(), "par de peças COMBINA vence a cor NAO_COMBINA");

        var coresSim = cor(PRETO, VERMELHO, Veredito.COMBINA);
        Resultado barrado = gerar(p, QUALQUER, gosto(coresSim, cor(topo.id(), base.id(), Veredito.NAO_COMBINA)),
                Restricoes.nenhuma());
        assertTrue(barrado.looks().isEmpty(), "par de peças NAO_COMBINA vence a cor COMBINA");
    }

    @Test
    void duasPecasEstampadasGeramAlertaSalvoSeOParJaCombina() { // RN-17
        Candidata topo = com(peca(Slot.TOPO, BLUSA, BRANCO, 3, 2), true, true, null, 0);
        Candidata base = com(peca(Slot.BASE, CALCA, AZUL, 3, 2), true, true, null, 0);
        List<Candidata> p = new ArrayList<>(List.of(topo, base, peca(Slot.CALCADO, TENIS, PRETO, 3, 2)));

        Resultado r = gerar(p, QUALQUER, Gosto.vazio(), Restricoes.nenhuma());
        assertEquals(1, r.looks().size(), "alerta não elimina");
        assertTrue(r.looks().get(0).alertas().stream().anyMatch(a -> a.contains("estampadas")));

        Resultado combina = gerar(p, QUALQUER, gosto(Map.of(), cor(topo.id(), base.id(), Veredito.COMBINA)),
                Restricoes.nenhuma());
        assertTrue(combina.looks().get(0).alertas().stream().noneMatch(a -> a.contains("estampadas")));
    }

    // ---------- pontuação (RN-19) ----------

    @Test
    void pontuacaoSomaCorPositivaVereditoParadaEFormalidadeFolgada() {
        Candidata topo = com(peca(Slot.TOPO, BLUSA, BRANCO, 4, 2), false, true, LocalDate.of(2026, 1, 1), 5);
        Candidata base = com(peca(Slot.BASE, CALCA, AZUL, 4, 2), false, true, LocalDate.of(2026, 1, 1), 5);
        Candidata calcado = com(peca(Slot.CALCADO, TENIS, PRETO, 4, 2), false, true, LocalDate.of(2026, 1, 1), 5);
        List<Candidata> p = new ArrayList<>(List.of(topo, base, calcado));

        // sem gosto nenhum: só a formalidade folgada (4 > 3) e a parada (única de cada posição)
        LookSugerido neutro = gerar(p, dia(3, false, Set.of(), false, false), Gosto.vazio(), Restricoes.nenhuma())
                .looks().get(0);
        assertEquals(GeradorDeLooks.PONTOS_PARADA + GeradorDeLooks.PONTOS_FORMALIDADE_FOLGADA, neutro.pontuacao());

        // + cor positiva (branco com azul) = +3
        LookSugerido comCor = gerar(p, dia(3, false, Set.of(), false, false),
                gosto(cor(BRANCO, AZUL, Veredito.COMBINA), Map.of()), Restricoes.nenhuma()).looks().get(0);
        assertEquals(neutro.pontuacao() + 3, comCor.pontuacao());
        assertTrue(comCor.motivos().stream().anyMatch(m -> m.contains("Branco com Azul")), "RN-23: mostra o motivo");

        // + veredito positivo do par de peças = +3 (substitui a cor do mesmo par, RN-21)
        LookSugerido comVeredito = gerar(p, dia(3, false, Set.of(), false, false),
                gosto(cor(BRANCO, AZUL, Veredito.COMBINA), cor(topo.id(), base.id(), Veredito.COMBINA)),
                Restricoes.nenhuma()).looks().get(0);
        assertEquals(neutro.pontuacao() + 3, comVeredito.pontuacao(), "o par conta uma vez: específico vence geral");
    }

    @Test
    void rankingPrefereOLookComPreferenciaDeCorPositiva() {
        Candidata topoBranco = peca(Slot.TOPO, BLUSA, BRANCO, 3, 2);
        Candidata topoVinho = peca(Slot.TOPO, BLUSA, VINHO, 3, 2);
        Candidata base = peca(Slot.BASE, CALCA, AZUL, 3, 2);
        List<Candidata> p = new ArrayList<>(List.of(topoBranco, topoVinho, base, peca(Slot.CALCADO, TENIS, PRETO, 3, 2)));

        Resultado r = gerar(p, QUALQUER, gosto(cor(BRANCO, AZUL, Veredito.COMBINA), Map.of()), Restricoes.nenhuma());

        assertEquals(2, r.looks().size());
        assertTrue(contem(r.looks().get(0), topoBranco), "branco com azul vem primeiro (RF-30)");
    }

    // ---------- aprendizado (RN-22, RN-23) ----------

    static Gosto gostoComPesos(Map<Gosto.Par, Veredito> cores, java.util.Set<Gosto.Par> aprendidas,
                               Map<Gosto.Par, Integer> pesos) {
        return new Gosto(cores, Map.of(), Map.of(BRANCO, "Branco", AZUL, "Azul", PRETO, "Preto", VERMELHO, "Vermelho",
                VINHO, "Vinho", MARINHO, "Azul-marinho"), aprendidas, pesos);
    }

    @Test
    void parAprendidoPontuaComoPreferenciaEMostraQueFoiAprendido() {
        List<Candidata> p = basico(BRANCO, AZUL);
        var par = Gosto.Par.de(BRANCO, AZUL);

        LookSugerido l = gerar(p, QUALQUER, gostoComPesos(cor(BRANCO, AZUL, Veredito.COMBINA), Set.of(par), Map.of()),
                Restricoes.nenhuma()).looks().get(0);

        assertTrue(l.motivos().stream().anyMatch(m -> m.contains("costuma usar junto") && m.contains("+3")),
                l.motivos().toString());
    }

    @Test
    void parRecusadoVariasVezesPerdeUmPontoMasNaoEhEliminado() {
        Candidata topoBranco = peca(Slot.TOPO, BLUSA, BRANCO, 3, 2);
        Candidata topoVinho = peca(Slot.TOPO, BLUSA, VINHO, 3, 2);
        Candidata base = peca(Slot.BASE, CALCA, AZUL, 3, 2);
        List<Candidata> p = new ArrayList<>(List.of(topoBranco, topoVinho, base, peca(Slot.CALCADO, TENIS, PRETO, 3, 2)));
        var pesos = Map.of(Gosto.Par.de(BRANCO, AZUL), -2);

        Resultado r = gerar(p, QUALQUER, gostoComPesos(Map.of(), Set.of(), pesos), Restricoes.nenhuma());

        assertEquals(2, r.looks().size(), "recusa não elimina (só 'não gosta' marcado por ela elimina)");
        assertTrue(contem(r.looks().get(0), topoVinho), "o par recusado vai para o fim");
        LookSugerido recusado = r.looks().get(1);
        assertEquals(r.looks().get(0).pontuacao() + GeradorDeLooks.PONTOS_PAR_RECUSADO, recusado.pontuacao(),
                "o desconto é de 1 ponto e só neste look");
        assertTrue(recusado.motivos().stream().anyMatch(m -> m.contains("recusou essa combinação 2 vezes") && m.contains("-1")),
                recusado.motivos().toString());
    }

    @Test
    void recusaPoucaNaoDescontaENemPesaQuandoElaGostaDoPar() {
        List<Candidata> p = basico(BRANCO, AZUL);
        var par = Gosto.Par.de(BRANCO, AZUL);

        LookSugerido umaRecusa = gerar(p, QUALQUER, gostoComPesos(Map.of(), Set.of(), Map.of(par, -1)),
                Restricoes.nenhuma()).looks().get(0);
        assertTrue(umaRecusa.motivos().stream().noneMatch(m -> m.contains("recusou")), "uma recusa só não pesa");

        LookSugerido gostaERecusou = gerar(p, QUALQUER,
                gostoComPesos(cor(BRANCO, AZUL, Veredito.COMBINA), Set.of(), Map.of(par, -4)),
                Restricoes.nenhuma()).looks().get(0);
        assertTrue(gostaERecusou.motivos().stream().noneMatch(m -> m.contains("recusou")),
                "o que ela marcou como gosto vence a contagem de recusa");
    }

    // ---------- clima e terceira peça (RN-13 a RN-15, RN-24) ----------

    @Test
    void ocasioesComClimaOpostoSoRecebemLookComTerceiraPecaQueFazAPonte() {
        // escritório (frio) + faculdade (quente): base leve e, com a terceira peça, aguenta o frio (RN-14, RN-24)
        Candidata leve = peca(Slot.TOPO, BLUSA, BRANCO, 3, 1);
        Candidata pesado = peca(Slot.TOPO, BLUSA, AZUL, 3, 5);
        Candidata base = peca(Slot.BASE, CALCA, MARINHO, 3, 2);
        Candidata cardiga = peca(Slot.TERCEIRA_PECA, CARDIGA, VINHO, 3, 3);
        List<Candidata> p = new ArrayList<>(List.of(leve, pesado, base, cardiga, peca(Slot.CALCADO, TENIS, PRETO, 3, 2)));

        Resultado r = gerar(p, dia(3, true, Set.of(), true, true), Gosto.vazio(), Restricoes.nenhuma());

        assertEquals(1, r.looks().size());
        LookSugerido l = r.looks().get(0);
        assertTrue(l.comTerceiraPeca());
        assertTrue(contem(l, leve) && !contem(l, pesado), "base pesada não aguenta o ambiente quente");
        assertTrue(l.faixaSemTerceira() <= GeradorDeLooks.LIMITE_QUENTE);
        assertTrue(l.faixaComTerceira() >= GeradorDeLooks.LIMITE_FRIO);
    }

    @Test
    void semTerceiraPecaDisponivelNaoHaLookParaClimaOpostoEOAvisoExplica() {
        List<Candidata> p = basico(BRANCO, AZUL);

        Resultado r = gerar(p, dia(1, false, Set.of(), true, true), Gosto.vazio(), Restricoes.nenhuma());

        assertTrue(r.looks().isEmpty());
        assertTrue(r.avisos().stream().anyMatch(a -> a.contains("clima")));
    }

    @Test
    void pecaQueNaoVesteSozinhaPedeTerceiraPecaEmOcasiaoFormal() { // RN-15
        Candidata regata = com(peca(Slot.TOPO, REGATA, BRANCO, 3, 1), false, false, null, 0);
        Candidata cardiga = peca(Slot.TERCEIRA_PECA, CARDIGA, VINHO, 3, 3);
        List<Candidata> p = new ArrayList<>(List.of(regata, peca(Slot.BASE, CALCA, AZUL, 3, 2),
                peca(Slot.CALCADO, TENIS, PRETO, 3, 2), cardiga));

        Resultado formal = gerar(p, dia(3, false, Set.of(), false, false), Gosto.vazio(), Restricoes.nenhuma());
        assertFalse(formal.looks().isEmpty());
        formal.looks().forEach(l -> assertTrue(l.comTerceiraPeca()));

        Resultado casual = gerar(p, dia(2, false, Set.of(), false, false), Gosto.vazio(), Restricoes.nenhuma());
        assertTrue(casual.looks().stream().anyMatch(l -> !l.comTerceiraPeca()), "abaixo de 3 pode ir sozinha");
    }

    @Test
    void completaOLookComBolsaQuandoHaUmaCompativelEMesmoSemPontoExtra() {
        List<Candidata> p = basico(BRANCO, AZUL);
        Candidata bolsa = peca(Slot.BOLSA, 20, MARINHO, 3, null);
        p.add(bolsa);

        Resultado r = gerar(p, QUALQUER, Gosto.vazio(), Restricoes.nenhuma());

        assertEquals(1, r.looks().size());
        assertTrue(contem(r.looks().get(0), bolsa), "RN-03: bolsa é slot próprio e completa o look");
    }

    @Test
    void bolsaQueNaoCombinaComUmaPecaNaoEntraMasOLookSai() {
        List<Candidata> p = basico(BRANCO, AZUL);
        Candidata bolsa = peca(Slot.BOLSA, 20, VERMELHO, 3, null);
        p.add(bolsa);

        Resultado r = gerar(p, QUALQUER, gosto(Map.of(), cor(p.get(0).id(), bolsa.id(), Veredito.NAO_COMBINA)),
                Restricoes.nenhuma());

        assertEquals(1, r.looks().size());
        assertFalse(contem(r.looks().get(0), bolsa));
    }

    // ---------- acessórios ----------

    static final Restricoes COM_ACESSORIOS = new Restricoes(Set.of(), Set.of(), false, true);
    static final long BRINCO = 30;

    @Test
    void completaOLookComAteDoisAcessoriosEntreOsDisponiveis() {
        List<Candidata> p = basico(BRANCO, AZUL);
        for (int i = 0; i < 4; i++) {
            p.add(peca(Slot.ACESSORIO, BRINCO, MARINHO, 3, null));
        }

        LookSugerido l = gerar(p, QUALQUER, Gosto.vazio(), COM_ACESSORIOS).looks().get(0);

        assertEquals(GeradorDeLooks.MAX_ACESSORIOS_SUGERIDOS,
                l.itens().stream().filter(c -> c.slot() == Slot.ACESSORIO).count());
    }

    @Test
    void semOPedidoDeAcessoriosNaoSugereNenhum() {
        List<Candidata> p = basico(BRANCO, AZUL);
        p.add(peca(Slot.ACESSORIO, BRINCO, MARINHO, 3, null));

        LookSugerido l = gerar(p, QUALQUER, Gosto.vazio(), Restricoes.nenhuma()).looks().get(0);

        assertTrue(l.itens().stream().noneMatch(c -> c.slot() == Slot.ACESSORIO));
    }

    @Test
    void acessorioQueNaoCombinaComUmaPecaDoLookNaoEntra() {
        List<Candidata> p = basico(BRANCO, AZUL);
        Candidata ruim = peca(Slot.ACESSORIO, BRINCO, VERMELHO, 3, null);
        Candidata bom = peca(Slot.ACESSORIO, BRINCO, MARINHO, 3, null);
        p.add(ruim);
        p.add(bom);

        LookSugerido l = gerar(p, QUALQUER, gosto(Map.of(), cor(p.get(0).id(), ruim.id(), Veredito.NAO_COMBINA)),
                COM_ACESSORIOS).looks().get(0);

        assertFalse(contem(l, ruim));
        assertTrue(contem(l, bom));
    }

    @Test
    void acessorioFixadoContaNoLimiteEOutroCompletaOLook() {
        List<Candidata> p = basico(BRANCO, AZUL);
        Candidata fixo = peca(Slot.ACESSORIO, BRINCO, MARINHO, 3, null);
        p.add(fixo);
        p.add(peca(Slot.ACESSORIO, BRINCO, MARINHO, 3, null));
        p.add(peca(Slot.ACESSORIO, BRINCO, MARINHO, 3, null));

        LookSugerido l = gerar(p, QUALQUER, Gosto.vazio(),
                new Restricoes(Set.of(fixo.id()), Set.of(), false, true)).looks().get(0);

        assertTrue(contem(l, fixo));
        assertEquals(2, l.itens().stream().filter(c -> c.slot() == Slot.ACESSORIO).count(), "1 fixado + 1 sugerido");
    }

    // ---------- restrições (RF-24) ----------

    @Test
    void fixarPecaMantemElaEmTodosOsLooks() {
        Candidata fixa = peca(Slot.TOPO, BLUSA, BRANCO, 3, 2);
        List<Candidata> p = new ArrayList<>(List.of(fixa, peca(Slot.TOPO, BLUSA, AZUL, 3, 2),
                peca(Slot.BASE, CALCA, MARINHO, 3, 2), peca(Slot.BASE, CALCA, VINHO, 3, 2),
                peca(Slot.CALCADO, TENIS, PRETO, 3, 2)));

        Resultado r = gerar(p, QUALQUER, Gosto.vazio(), new Restricoes(Set.of(fixa.id()), Set.of(), false));

        assertEquals(2, r.looks().size());
        r.looks().forEach(l -> assertTrue(contem(l, fixa)));
    }

    @Test
    void fixarPecaQueNaoAtendeAOcasiaoAvisaEmVezDeSumir() {
        Candidata camiseta = peca(Slot.TOPO, CAMISETA, BRANCO, 3, 2);
        List<Candidata> p = basico(AZUL, MARINHO);
        p.add(camiseta);

        Resultado r = gerar(p, dia(1, false, Set.of(CAMISETA), false, false), Gosto.vazio(),
                new Restricoes(Set.of(camiseta.id()), Set.of(), false));

        assertTrue(r.looks().isEmpty());
        assertTrue(r.avisos().get(0).contains("fixou"));
    }

    @Test
    void excluirCategoriaETirarAPecaDosLooks() {
        Candidata cardiga = peca(Slot.TERCEIRA_PECA, CARDIGA, VINHO, 3, 3);
        List<Candidata> p = basico(BRANCO, AZUL);
        p.add(cardiga);

        Resultado r = gerar(p, QUALQUER, Gosto.vazio(), new Restricoes(Set.of(), Set.of(CARDIGA), false));

        r.looks().forEach(l -> assertFalse(contem(l, cardiga)));
    }

    @Test
    void exigirTerceiraPecaDescartaLooksSemEla() {
        List<Candidata> p = basico(BRANCO, AZUL);
        p.add(peca(Slot.TERCEIRA_PECA, CARDIGA, VINHO, 3, 3));

        Resultado r = gerar(p, QUALQUER, Gosto.vazio(), new Restricoes(Set.of(), Set.of(), true));

        assertEquals(1, r.looks().size());
        assertTrue(r.looks().get(0).comTerceiraPeca());
    }

    // ---------- geração ----------

    @Test
    void semCalcadoDisponivelAvisaOQueFalta() {
        List<Candidata> p = new ArrayList<>(List.of(peca(Slot.TOPO, BLUSA, BRANCO, 3, 2), peca(Slot.BASE, CALCA, AZUL, 3, 2)));

        Resultado r = gerar(p, QUALQUER, Gosto.vazio(), Restricoes.nenhuma());

        assertTrue(r.looks().isEmpty());
        assertTrue(r.avisos().get(0).contains("calçado"));
    }

    @Test
    void devolveNoMaximoCincoLooksSemRepetirAMesmaPecaMaisDeDuasVezes() {
        List<Candidata> p = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            p.add(peca(Slot.TOPO, BLUSA, BRANCO, 3, 2));
            p.add(peca(Slot.BASE, CALCA, AZUL, 3, 2));
        }
        p.add(peca(Slot.CALCADO, TENIS, PRETO, 3, 2));
        p.add(peca(Slot.CALCADO, TENIS, BRANCO, 3, 2));

        Resultado r = gerar(p, QUALQUER, Gosto.vazio(), Restricoes.nenhuma());

        assertEquals(5, r.looks().size());
        Map<Long, Integer> usos = new HashMap<>();
        r.looks().forEach(l -> l.itens().stream().filter(i -> i.slot() == Slot.TOPO || i.slot() == Slot.BASE)
                .forEach(i -> usos.merge(i.id(), 1, Integer::sum)));
        assertTrue(usos.values().stream().allMatch(n -> n <= 2), usos.toString());
    }

    @Test
    void guardaRoupaGrandeGeraRapido() {
        List<Candidata> p = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            p.add(peca(Slot.TOPO, BLUSA, (long) (i % 6) + 1, 3, 2));
            p.add(peca(Slot.BASE, CALCA, (long) (i % 6) + 1, 3, 2));
            p.add(peca(Slot.CALCADO, TENIS, (long) (i % 6) + 1, 3, 2));
            p.add(peca(Slot.TERCEIRA_PECA, CARDIGA, (long) (i % 6) + 1, 3, 3));
            p.add(peca(Slot.BOLSA, 20, (long) (i % 6) + 1, 3, null));
        }
        long inicio = System.nanoTime();
        Resultado r = gerar(p, dia(3, false, Set.of(), true, true), Gosto.vazio(), Restricoes.nenhuma());
        long ms = (System.nanoTime() - inicio) / 1_000_000;

        assertEquals(5, r.looks().size());
        assertTrue(ms < 2000, "levou " + ms + " ms");
    }
}
