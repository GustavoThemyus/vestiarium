package io.github.gustavothemyus.vestiarium.peca;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Catalogos saem como id; o front resolve o nome pelos catalogos que ja tem em cache. */
public record PecaResposta(Long id, String nome, Slot slot, Long categoriaId, Integer formalidade,
                           Integer faixaTermica, Long corPrimariaId, Long corSecundariaId, Long estampaId,
                           Long tecidoId, Long comprimentoMangaId, String comprimentoPeca, String marca,
                           boolean vesteSozinha, boolean sozinhaNaoSeAplica, String fotoUrl, boolean disponivel, int vezesUsada,
                           LocalDate ultimoUso, List<Long> etiquetaIds, LocalDateTime criadaEm) {

    static PecaResposta de(Peca p) {
        return new PecaResposta(p.getId(), p.getNome(), p.getSlot(), p.getCategoriaId(), p.getFormalidade(),
                p.getFaixaTermica(), p.getCorPrimariaId(), p.getCorSecundariaId(), p.getEstampaId(),
                p.getTecidoId(), p.getComprimentoMangaId(), p.getComprimentoPeca(), p.getMarca(),
                p.isVesteSozinha(), p.isSozinhaNaoSeAplica(), p.getFotoUrl(), p.isDisponivel(), p.getVezesUsada(), p.getUltimoUso(),
                p.getEtiquetaIds().stream().sorted().toList(), p.getCriadaEm());
    }
}
