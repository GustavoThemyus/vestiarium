package io.github.gustavothemyus.vestiarium.catalogo;

import java.util.Arrays;
import java.util.Optional;

/**
 * Tipos de catalogo editaveis pela usuaria. Os VALORES (ex.: "Blazer") sao linhas de tabela;
 * este enum so roteia para a tabela certa. O nome da tabela vem daqui, nunca do cliente.
 */
public enum TipoCatalogo {
    CATEGORIA("categoria", "categorias"),
    COR("cor", "cores"),
    ESTAMPA("estampa", "estampas"),
    TECIDO("tecido", "tecidos"),
    COMPRIMENTO_MANGA("comprimento_manga", "comprimentos-manga");

    private final String tabela;
    private final String rota;

    TipoCatalogo(String tabela, String rota) {
        this.tabela = tabela;
        this.rota = rota;
    }

    public String tabela() { return tabela; }
    public String rota() { return rota; }

    public static Optional<TipoCatalogo> porRota(String rota) {
        return Arrays.stream(values()).filter(t -> t.rota.equals(rota)).findFirst();
    }
}
