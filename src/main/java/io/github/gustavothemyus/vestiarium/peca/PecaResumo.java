package io.github.gustavothemyus.vestiarium.peca;

/** Dados minimos da peca para desenhar um look (colagem, agenda). */
public record PecaResumo(Long id, String nome, Slot slot, Long categoriaId, Long corPrimariaId, String fotoUrl,
                         boolean disponivel) {

    public static PecaResumo de(Peca p) {
        return new PecaResumo(p.getId(), p.getNome(), p.getSlot(), p.getCategoriaId(), p.getCorPrimariaId(),
                p.getFotoUrl(), p.isDisponivel());
    }
}
