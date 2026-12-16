package io.github.gustavothemyus.vestiarium.catalog;

import java.util.Arrays;
import java.util.Optional;

/**
 * Tipos de catalogo editaveis pela usuaria. Os VALORES (ex.: "Blazer") sao linhas de tabela;
 * este enum so roteia para a tabela certa. O nome da tabela vem daqui, nunca do cliente.
 */
public enum CatalogType {
    CATEGORY("categoria", "categories"),
    COLOR("cor", "colors"),
    PATTERN("estampa", "patterns"),
    FABRIC("tecido", "fabrics"),
    SLEEVE_LENGTH("comprimento_manga", "sleeve-lengths");

    private final String table;
    private final String route;

    CatalogType(String table, String route) {
        this.table = table;
        this.route = route;
    }

    public String table() { return table; }
    public String route() { return route; }

    public static Optional<CatalogType> byRoute(String route) {
        return Arrays.stream(values()).filter(t -> t.route.equals(route)).findFirst();
    }
}
