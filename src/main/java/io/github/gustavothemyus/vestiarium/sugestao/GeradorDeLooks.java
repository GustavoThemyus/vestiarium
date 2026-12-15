package io.github.gustavothemyus.vestiarium.sugestao;

import io.github.gustavothemyus.vestiarium.look.LookValidador;
import io.github.gustavothemyus.vestiarium.peca.Slot;
import io.github.gustavothemyus.vestiarium.shared.Veredito;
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
 * Motor de sugestão por regras (RN-09 a RN-24). Domínio puro: recebe as peças disponíveis, o que o dia exige e o
 * gosto dela, e devolve até 5 looks com a explicação de cada ponto. Não usa modelo treinado nem banco.
 *
 * <p>Fluxo: filtra peça a peça (dress code), monta topo+base ou peça única, acrescenta calçado e terceira peça
 * podando cedo qualquer par que ela marcou como "não combina" (RN-16, RN-20), confere clima e terceira peça
 * (RN-13 a 15), pontua (RN-19) e escolhe 5 variados.
 */
public final class GeradorDeLooks {

    /** Look sem a terceira peça só serve a ambiente quente se a faixa dele for até aqui (RN-14). */
    static final int LIMITE_QUENTE = 3;
    /** Para ambiente frio, a faixa efetiva (com a terceira peça, se houver) precisa chegar aqui (RN-14). */
    static final int LIMITE_FRIO = 4;
    static final int MAX_POR_SLOT = 20;
    static final int MAIS_PARADAS_FIXAS = 8;
    static final int FINALISTAS = 40;
    static final int MAX_LOOKS = 5;
    static final int MAX_REPETICAO_DA_MESMA_PECA = 2;

    static final int PONTOS_PAR_POSITIVO = 3;
    static final int PONTOS_PARADA = 1;
    static final int PONTOS_FORMALIDADE_FOLGADA = 1;
    /** Acessório é enfeite: o app sugere até 2 por look (o limite de RN-03 é 3, para ela poder fixar mais um). */
    static final int MAX_ACESSORIOS_SUGERIDOS = 2;
    /** Par de cores recusado até este peso (RN-22) perde 1 ponto: afeta a ordem, nunca elimina. */
    static final int PESO_QUE_DESCONTA = -2;
    static final int PONTOS_PAR_RECUSADO = -1;

    private static final Comparator<Candidata> PARADA = Comparator
            .comparing(Candidata::ultimoUso, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparingInt(Candidata::vezesUsada)
            .thenComparing(Candidata::id);

    private record Avaliacao(boolean eliminado, int pontos, String motivo, String alerta) {
        static final Avaliacao NEUTRA = new Avaliacao(false, 0, null, null);
    }

    private final Exigencias ex;
    private final Gosto gosto;
    private final Restricoes rest;
    private final Random rnd;
    private final Map<Gosto.Par, Avaliacao> pares = new HashMap<>();
    private Set<Long> maisParadas = Set.of();
    private boolean cortouGosto;
    private boolean cortouClima;
    private boolean cortouTerceira;

    public GeradorDeLooks(Exigencias ex, Gosto gosto, Restricoes rest, Random rnd) {
        this.ex = ex;
        this.gosto = gosto;
        this.rest = rest;
        this.rnd = rnd;
    }

    public Resultado gerar(List<Candidata> disponiveis) {
        List<Candidata> ok = disponiveis.stream().filter(this::atendeSozinha).toList();

        for (Long fixa : rest.pecasFixas()) {
            if (ok.stream().noneMatch(c -> c.id().equals(fixa))) {
                return vazio("Uma peça que você fixou não está disponível ou não atende a esta ocasião "
                        + "(categoria proibida, formalidade baixa ou calçado aberto).");
            }
        }

        Map<Slot, List<Candidata>> porSlot = new EnumMap<>(Slot.class);
        ok.forEach(c -> porSlot.computeIfAbsent(c.slot(), s -> new ArrayList<>()).add(c));
        maisParadas = porSlot.values().stream().map(l -> Collections.min(l, PARADA).id()).collect(Collectors.toSet());

        Map<Slot, List<Candidata>> fixas = new EnumMap<>(Slot.class);
        ok.stream().filter(c -> rest.pecasFixas().contains(c.id()))
                .forEach(c -> fixas.computeIfAbsent(c.slot(), s -> new ArrayList<>()).add(c));
        String conflito = conflitoDeFixas(fixas);
        if (conflito != null) {
            return vazio(conflito);
        }

        boolean fixouUnica = fixas.containsKey(Slot.PECA_UNICA);
        boolean fixouTopoOuBase = fixas.containsKey(Slot.TOPO) || fixas.containsKey(Slot.BASE);
        List<Candidata> topos = fixouUnica ? List.of() : lista(Slot.TOPO, porSlot, fixas);
        List<Candidata> bases = fixouUnica ? List.of() : lista(Slot.BASE, porSlot, fixas);
        List<Candidata> unicas = fixouTopoOuBase ? List.of() : lista(Slot.PECA_UNICA, porSlot, fixas);
        List<Candidata> calcados = lista(Slot.CALCADO, porSlot, fixas);
        boolean terceiraFixa = fixas.containsKey(Slot.TERCEIRA_PECA);
        List<Candidata> terceiras = lista(Slot.TERCEIRA_PECA, porSlot, fixas);
        boolean bolsaFixa = fixas.containsKey(Slot.BOLSA);
        List<Candidata> bolsas = lista(Slot.BOLSA, porSlot, fixas);

        List<Candidata> extras = new ArrayList<>(fixas.getOrDefault(Slot.BOLSA, List.of()));
        extras.addAll(fixas.getOrDefault(Slot.ACESSORIO, List.of()));
        if (extras.stream().filter(e -> e.slot() == Slot.ACESSORIO).count() > LookValidador.MAX_ACESSORIOS) {
            return vazio("No máximo 3 acessórios por look.");
        }

        List<String> faltas = new ArrayList<>();
        if (calcados.isEmpty()) {
            faltas.add("Nenhum calçado disponível que atenda a esta ocasião.");
        }
        if (unicas.isEmpty() && (topos.isEmpty() || bases.isEmpty())) {
            faltas.add("Faltam peças disponíveis de cima e de baixo (ou uma peça única) para esta ocasião.");
        }
        if (!faltas.isEmpty()) {
            return new Resultado(List.of(), faltas);
        }

        List<Candidata> opcoesDeTerceira = new ArrayList<>();
        if (!terceiraFixa && !rest.exigirTerceiraPeca()) {
            opcoesDeTerceira.add(null);
        }
        opcoesDeTerceira.addAll(terceiras);

        List<LookSugerido> candidatos = new ArrayList<>();
        for (List<Candidata> parcial : corpos(topos, bases, unicas)) {
            for (Candidata calcado : calcados) {
                if (!compativel(parcial, calcado)) {
                    continue;
                }
                List<Candidata> comCalcado = somar(parcial, calcado);
                for (Candidata terceira : opcoesDeTerceira) {
                    if (terceira != null && !compativel(comCalcado, terceira)) {
                        continue;
                    }
                    List<Candidata> itens = terceira == null ? comCalcado : somar(comCalcado, terceira);
                    List<Candidata> todos = juntarExtras(itens, extras);
                    if (todos == null) {
                        continue;
                    }
                    LookSugerido look = montar(todos);
                    if (look != null) {
                        candidatos.add(look);
                    }
                }
            }
        }

        if (candidatos.isEmpty()) {
            return new Resultado(List.of(), motivosDeNaoTerSobrado());
        }

        Collections.shuffle(candidatos, rnd);
        candidatos.sort(Comparator.comparingInt(LookSugerido::pontuacao).reversed());
        List<LookSugerido> finalistas = new ArrayList<>(candidatos.subList(0, Math.min(FINALISTAS, candidatos.size())));
        boolean temBolsaNoLook = bolsaFixa;
        if (!temBolsaNoLook && !bolsas.isEmpty()) {
            finalistas = finalistas.stream().map(l -> comMelhorBolsa(l, bolsas)).collect(Collectors.toList());
            finalistas.sort(Comparator.comparingInt(LookSugerido::pontuacao).reversed());
        }
        if (rest.incluirAcessorios()) {
            List<Candidata> fixados = fixas.getOrDefault(Slot.ACESSORIO, List.of());
            List<Candidata> acessorios = limitar(porSlot.getOrDefault(Slot.ACESSORIO, List.of())).stream()
                    .filter(a -> !fixados.contains(a)).toList();
            if (!acessorios.isEmpty()) {
                finalistas = finalistas.stream().map(l -> comAcessorios(l, acessorios)).collect(Collectors.toList());
                finalistas.sort(Comparator.comparingInt(LookSugerido::pontuacao).reversed());
            }
        }
        return new Resultado(variar(finalistas), List.of());
    }

    // ---------- filtros por peça (RN-09, RN-10) ----------

    private boolean atendeSozinha(Candidata c) {
        if (ex.categoriasProibidas().contains(c.categoriaId()) || rest.categoriasExcluidas().contains(c.categoriaId())) {
            return false;
        }
        if (c.formalidade() != null && c.formalidade() < ex.formalidadeMinima()) {
            return false;
        }
        return !(c.slot() == Slot.CALCADO && ex.calcadoFechado() && c.calcadoAberto());
    }

    private String conflitoDeFixas(Map<Slot, List<Candidata>> fixas) {
        for (Map.Entry<Slot, List<Candidata>> e : fixas.entrySet()) {
            if (e.getKey() != Slot.ACESSORIO && e.getValue().size() > 1) {
                return "Você fixou mais de uma peça na mesma posição.";
            }
        }
        if (fixas.containsKey(Slot.PECA_UNICA) && (fixas.containsKey(Slot.TOPO) || fixas.containsKey(Slot.BASE))) {
            return "Peça única ocupa a parte de cima e a de baixo: não dá para fixar as três.";
        }
        return null;
    }

    private List<Candidata> lista(Slot slot, Map<Slot, List<Candidata>> porSlot, Map<Slot, List<Candidata>> fixas) {
        if (fixas.containsKey(slot)) {
            return fixas.get(slot);
        }
        return limitar(porSlot.getOrDefault(slot, List.of()));
    }

    /** Guarda as mais paradas e completa com sorteadas, para guarda-roupa grande não explodir em combinações. */
    private List<Candidata> limitar(List<Candidata> l) {
        if (l.size() <= MAX_POR_SLOT) {
            return l;
        }
        List<Candidata> ordenada = new ArrayList<>(l);
        Collections.shuffle(ordenada, rnd);
        ordenada.sort(PARADA);
        List<Candidata> escolhidas = new ArrayList<>(ordenada.subList(0, MAIS_PARADAS_FIXAS));
        List<Candidata> resto = new ArrayList<>(ordenada.subList(MAIS_PARADAS_FIXAS, ordenada.size()));
        Collections.shuffle(resto, rnd);
        escolhidas.addAll(resto.subList(0, MAX_POR_SLOT - MAIS_PARADAS_FIXAS));
        return escolhidas;
    }

    // ---------- montagem ----------

    private List<List<Candidata>> corpos(List<Candidata> topos, List<Candidata> bases, List<Candidata> unicas) {
        List<List<Candidata>> corpos = new ArrayList<>();
        for (Candidata t : topos) {
            for (Candidata b : bases) {
                if (avaliar(t, b).eliminado()) {
                    cortouGosto = true;
                    continue;
                }
                corpos.add(List.of(t, b));
            }
        }
        unicas.forEach(u -> corpos.add(List.of(u)));
        return corpos;
    }

    private List<Candidata> somar(List<Candidata> itens, Candidata nova) {
        List<Candidata> r = new ArrayList<>(itens);
        r.add(nova);
        return r;
    }

    /** Acrescenta bolsa e acessórios fixados, conferindo os pares; null se algum quebra uma regra. */
    private List<Candidata> juntarExtras(List<Candidata> itens, List<Candidata> extras) {
        List<Candidata> r = new ArrayList<>(itens);
        for (Candidata e : extras) {
            if (!compativel(r, e)) {
                return null;
            }
            r.add(e);
        }
        return r;
    }

    private boolean compativel(List<Candidata> atuais, Candidata nova) {
        for (Candidata a : atuais) {
            if (avaliar(a, nova).eliminado()) {
                cortouGosto = true;
                return false;
            }
        }
        return true;
    }

    /** Completa o look com a bolsa que mais pontua; bolsa que não quebra regra nenhuma entra mesmo sem ponto extra. */
    private LookSugerido comMelhorBolsa(LookSugerido base, List<Candidata> bolsas) {
        LookSugerido melhor = null;
        for (Candidata bolsa : bolsas) {
            if (!compativel(base.itens(), bolsa)) {
                continue;
            }
            LookSugerido com = montar(somar(base.itens(), bolsa));
            if (com != null && (melhor == null || com.pontuacao() > melhor.pontuacao())) {
                melhor = com;
            }
        }
        return melhor != null ? melhor : base;
    }

    /** Completa com até {@link #MAX_ACESSORIOS_SUGERIDOS} acessórios que não quebram nenhuma regra, os que mais pontuam. */
    private LookSugerido comAcessorios(LookSugerido base, List<Candidata> acessorios) {
        LookSugerido atual = base;
        long jaTem = base.itens().stream().filter(i -> i.slot() == Slot.ACESSORIO).count();
        for (long n = jaTem; n < MAX_ACESSORIOS_SUGERIDOS; n++) {
            LookSugerido melhor = null;
            for (Candidata a : acessorios) {
                if (atual.itens().contains(a) || !compativel(atual.itens(), a)) {
                    continue;
                }
                LookSugerido com = montar(somar(atual.itens(), a));
                if (com != null && (melhor == null || com.pontuacao() > melhor.pontuacao())) {
                    melhor = com;
                }
            }
            if (melhor == null) {
                break;
            }
            atual = melhor;
        }
        return atual;
    }

    /** Confere o look inteiro e pontua; null se quebrar dress code, clima ou terceira peça. */
    private LookSugerido montar(List<Candidata> itens) {
        Candidata terceira = itens.stream().filter(i -> i.slot() == Slot.TERCEIRA_PECA).findFirst().orElse(null);

        Integer formalidade = itens.stream().map(Candidata::formalidade).filter(f -> f != null)
                .min(Comparator.naturalOrder()).orElse(null); // RN-11: a menor puxa o conjunto
        if (formalidade != null && formalidade < ex.formalidadeMinima()) {
            return null;
        }
        if (terceira == null && rest.exigirTerceiraPeca()) {
            cortouTerceira = true;
            return null;
        }
        boolean pedeTerceira = itens.stream().anyMatch(
                i -> (i.slot() == Slot.TOPO || i.slot() == Slot.PECA_UNICA) && !i.vesteSozinha());
        if (terceira == null && pedeTerceira && ex.formalidadeMinima() >= 3) { // RN-15
            cortouTerceira = true;
            return null;
        }

        Integer sem = itens.stream().filter(i -> i.slot() == Slot.TOPO || i.slot() == Slot.BASE
                        || i.slot() == Slot.PECA_UNICA)
                .map(Candidata::faixaTermica).filter(f -> f != null).max(Comparator.naturalOrder()).orElse(null);
        Integer com = null;
        if (terceira != null) {
            com = sem == null ? null : terceira.faixaTermica() == null ? sem
                    : Math.min(5, sem + terceira.faixaTermica() - 1);
        }
        List<String> alertas = new ArrayList<>();
        if (sem != null) {
            Integer efetiva = com != null ? com : sem;
            if (ex.quente() && sem > LIMITE_QUENTE || ex.frio() && efetiva < LIMITE_FRIO) { // RN-14
                cortouClima = true;
                return null;
            }
        } else if (ex.quente() || ex.frio()) {
            alertas.add("Sem faixa térmica cadastrada nas peças: não deu para conferir o clima.");
        }

        List<String> motivos = new ArrayList<>();
        int pontos = 0;
        Set<String> alertasDosPares = new LinkedHashSet<>();
        for (int i = 0; i < itens.size(); i++) {
            for (int j = i + 1; j < itens.size(); j++) {
                Avaliacao a = avaliar(itens.get(i), itens.get(j));
                pontos += a.pontos();
                if (a.motivo() != null) {
                    motivos.add(a.motivo());
                }
                if (a.alerta() != null) {
                    alertasDosPares.add(a.alerta());
                }
            }
        }
        alertas.addAll(alertasDosPares);

        Candidata parada = itens.stream().filter(i -> maisParadas.contains(i.id())).findFirst().orElse(null);
        if (parada != null) {
            pontos += PONTOS_PARADA;
            motivos.add(parada.rotulo() + " está parada há mais tempo (+" + PONTOS_PARADA + ")");
        }
        if (formalidade != null && formalidade > ex.formalidadeMinima()) {
            pontos += PONTOS_FORMALIDADE_FOLGADA;
            motivos.add("Formalidade " + formalidade + ", acima do mínimo " + ex.formalidadeMinima() + " (+"
                    + PONTOS_FORMALIDADE_FOLGADA + ")");
        }
        if (itens.stream().anyMatch(i -> i.formalidade() == null)) {
            alertas.add("Há peça sem formalidade cadastrada: ela não entra na conta do dress code.");
        }

        List<Candidata> ordenados = new ArrayList<>(itens);
        ordenados.sort(Comparator.comparingInt(i -> LookValidador.ordemDaColagem(i.slot())));
        return new LookSugerido(ordenados, pontos, motivos, alertas, formalidade, sem, com, terceira != null);
    }

    // ---------- pares (RN-16 a RN-21) ----------

    private Avaliacao avaliar(Candidata a, Candidata b) {
        return pares.computeIfAbsent(Gosto.Par.de(a.id(), b.id()), k -> calcular(a, b));
    }

    private Avaliacao calcular(Candidata a, Candidata b) {
        Veredito especifico = gosto.pecas().get(Gosto.Par.de(a.id(), b.id())); // RN-21: o específico vence o geral
        if (especifico == Veredito.NAO_COMBINA) {
            return new Avaliacao(true, 0, null, null);
        }
        if (especifico == Veredito.COMBINA) {
            return new Avaliacao(false, PONTOS_PAR_POSITIVO,
                    a.rotulo() + " com " + b.rotulo() + ": você marcou que combinam (+" + PONTOS_PAR_POSITIVO + ")", null);
        }
        String positiva = null;
        String recusada = null;
        int recusadoPeso = 0;
        for (Long x : a.cores()) {
            for (Long y : b.cores()) {
                if (x.equals(y)) {
                    continue;
                }
                Veredito v = gosto.cores().get(Gosto.Par.de(x, y));
                if (v == Veredito.NAO_COMBINA) { // RN-20: elimina o look, não desconta ponto
                    return new Avaliacao(true, 0, null, null);
                }
                if (v == Veredito.COMBINA && positiva == null) {
                    boolean aprendida = gosto.aprendidas().contains(Gosto.Par.de(x, y));
                    positiva = gosto.nomeDaCor(x) + " com " + gosto.nomeDaCor(y) + (aprendida
                            ? ": você costuma usar junto (+" : ": você gosta dessa combinação (+") + PONTOS_PAR_POSITIVO + ")";
                } else if (v == null) {
                    Integer peso = gosto.pesos().get(Gosto.Par.de(x, y));
                    if (peso != null && peso <= PESO_QUE_DESCONTA && (recusada == null || peso < recusadoPeso)) {
                        recusada = gosto.nomeDaCor(x) + " com " + gosto.nomeDaCor(y) + ": você recusou essa combinação "
                                + (-peso) + " vez" + (peso == -1 ? "" : "es") + " (" + PONTOS_PAR_RECUSADO + ")";
                        recusadoPeso = peso;
                    }
                }
            }
        }
        String alerta = a.estampada() && b.estampada() // RN-17
                ? a.rotulo() + " e " + b.rotulo() + " são estampadas: confira se não brigam." : null;
        if (positiva != null) {
            return new Avaliacao(false, PONTOS_PAR_POSITIVO, positiva, alerta);
        }
        if (recusada != null) { // preferência positiva sempre vence a recusa; aqui não há nenhuma
            return new Avaliacao(false, PONTOS_PAR_RECUSADO, recusada, alerta);
        }
        return alerta == null ? Avaliacao.NEUTRA : new Avaliacao(false, 0, null, alerta);
    }

    // ---------- escolha dos 5 ----------

    /** Pega os melhores, mas sem repetir a mesma peça de cima ou de baixo mais de duas vezes. */
    private List<LookSugerido> variar(List<LookSugerido> ordenados) {
        List<LookSugerido> escolhidos = new ArrayList<>();
        Map<Long, Integer> usos = new HashMap<>();
        for (LookSugerido l : ordenados) {
            if (escolhidos.size() == MAX_LOOKS) {
                break;
            }
            Set<Long> ids = principais(l);
            if (ids.stream().allMatch(id -> usos.getOrDefault(id, 0) < MAX_REPETICAO_DA_MESMA_PECA)) {
                escolhidos.add(l);
                ids.forEach(id -> usos.merge(id, 1, Integer::sum));
            }
        }
        Set<LookSugerido> ja = new HashSet<>(escolhidos);
        for (LookSugerido l : ordenados) {
            if (escolhidos.size() == MAX_LOOKS) {
                break;
            }
            if (ja.add(l)) {
                escolhidos.add(l);
            }
        }
        escolhidos.sort(Comparator.comparingInt(LookSugerido::pontuacao).reversed());
        return escolhidos;
    }

    private Set<Long> principais(LookSugerido l) {
        return l.itens().stream()
                .filter(i -> i.slot() == Slot.TOPO || i.slot() == Slot.BASE || i.slot() == Slot.PECA_UNICA)
                .map(Candidata::id).collect(Collectors.toSet());
    }

    private Resultado vazio(String aviso) {
        return new Resultado(List.of(), List.of(aviso));
    }

    private List<String> motivosDeNaoTerSobrado() {
        List<String> m = new ArrayList<>();
        if (cortouGosto) {
            m.add("Combinações foram descartadas por pares de peças ou de cores que você marcou como não combinam.");
        }
        if (cortouClima) {
            m.add("Combinações foram descartadas pelo clima: ambiente frio pede peças mais quentes e ambiente quente "
                    + "pede peças leves. Confira a faixa térmica das peças.");
        }
        if (cortouTerceira) {
            m.add("Combinações foram descartadas por faltar terceira peça (pedida por você ou exigida pela "
                    + "formalidade) ou por não haver terceira peça disponível.");
        }
        if (m.isEmpty()) {
            m.add("Nenhuma combinação passou nas regras desta ocasião com as peças disponíveis.");
        }
        return m;
    }
}
