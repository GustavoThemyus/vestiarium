package io.github.gustavothemyus.vestiarium.peca;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Cadastro rapido (RF-09): categoria basta; o slot cai no slot padrao da categoria e o resto entra depois.
 * No PUT os campos substituem os atuais.
 */
public record PecaRequest(
        @Size(max = 120, message = "Nome com no máximo 120 caracteres") String nome,
        @NotNull(message = "Informe a categoria") Long categoriaId,
        Slot slot,
        @Min(value = 1, message = "Formalidade de 1 a 5") @Max(value = 5, message = "Formalidade de 1 a 5")
        Integer formalidade,
        @Min(value = 1, message = "Faixa térmica de 1 a 5") @Max(value = 5, message = "Faixa térmica de 1 a 5")
        Integer faixaTermica,
        Long corPrimariaId,
        Long corSecundariaId,
        Long estampaId,
        Long tecidoId,
        Long comprimentoMangaId,
        @Size(max = 30, message = "Comprimento com no máximo 30 caracteres") String comprimentoPeca,
        @Size(max = 80, message = "Marca com no máximo 80 caracteres") String marca,
        Boolean vesteSozinha,
        Boolean sozinhaNaoSeAplica,
        @Size(max = 500, message = "URL da foto longa demais") String fotoUrl,
        List<Long> etiquetaIds) {
}
