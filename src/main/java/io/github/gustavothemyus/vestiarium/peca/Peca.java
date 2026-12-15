package io.github.gustavothemyus.vestiarium.peca;

import io.github.gustavothemyus.vestiarium.shared.Datas;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "peca")
public class Peca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Slot slot;

    // Catalogos entram como id, nunca como texto solto (modelo de dados).
    @Column(name = "categoria_id")
    private Long categoriaId;

    private Integer formalidade;

    @Column(name = "faixa_termica")
    private Integer faixaTermica;

    @Column(name = "cor_primaria_id")
    private Long corPrimariaId;

    @Column(name = "cor_secundaria_id")
    private Long corSecundariaId;

    @Column(name = "estampa_id")
    private Long estampaId;

    @Column(name = "tecido_id")
    private Long tecidoId;

    @Column(name = "comprimento_manga_id")
    private Long comprimentoMangaId;

    @Column(name = "comprimento_peca")
    private String comprimentoPeca;

    private String marca;

    @Column(name = "veste_sozinha", nullable = false)
    private boolean vesteSozinha = true;

    /** Calca, saia, calcado, bolsa e acessorio nao "vestem sozinhos": a pergunta nao faz sentido para eles. */
    @Column(name = "sozinha_nao_se_aplica", nullable = false)
    private boolean sozinhaNaoSeAplica;

    @Column(name = "foto_url")
    private String fotoUrl;

    @Column(nullable = false)
    private boolean disponivel = true;

    @Column(name = "vezes_usada", nullable = false)
    private int vezesUsada;

    @Column(name = "ultimo_uso")
    private LocalDate ultimoUso;

    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm = LocalDateTime.now();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "peca_etiqueta", joinColumns = @JoinColumn(name = "peca_id"))
    @Column(name = "etiqueta_id")
    @BatchSize(size = 100)
    private Set<Long> etiquetaIds = new HashSet<>();

    protected Peca() {
    }

    public Peca(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    /** Copia os campos editaveis do request. O slot ja vem resolvido pelo servico. */
    void aplicar(PecaRequest r, Slot slotResolvido) {
        this.nome = vazioParaNulo(r.nome());
        this.slot = slotResolvido;
        this.categoriaId = r.categoriaId();
        this.formalidade = r.formalidade();
        this.faixaTermica = r.faixaTermica();
        this.corPrimariaId = r.corPrimariaId();
        this.corSecundariaId = r.corSecundariaId();
        this.estampaId = r.estampaId();
        this.tecidoId = r.tecidoId();
        this.comprimentoMangaId = r.comprimentoMangaId();
        this.comprimentoPeca = vazioParaNulo(r.comprimentoPeca());
        this.marca = vazioParaNulo(r.marca());
        this.sozinhaNaoSeAplica = Boolean.TRUE.equals(r.sozinhaNaoSeAplica());
        // "nao se aplica" nunca vira "pede terceira peca": o motor so olha vesteSozinha == false
        this.vesteSozinha = this.sozinhaNaoSeAplica || r.vesteSozinha() == null || r.vesteSozinha();
        this.fotoUrl = vazioParaNulo(r.fotoUrl());
    }

    void definirFoto(String url) {
        this.fotoUrl = url;
    }

    void substituirEtiquetas(Set<Long> ids) {
        this.etiquetaIds.clear();
        this.etiquetaIds.addAll(ids);
    }

    /**
     * RN-05/RN-06: marcar como usada deixa indisponivel, livre e manual. A transicao disponivel para
     * indisponivel conta um uso (RF-28); desmarcar nao desfaz a contagem.
     */
    public void definirDisponivel(boolean novo) {
        if (this.disponivel && !novo) {
            this.vezesUsada++;
            this.ultimoUso = Datas.hoje();
        }
        this.disponivel = novo;
    }

    private static String vazioParaNulo(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public String getNome() { return nome; }
    public Slot getSlot() { return slot; }
    public Long getCategoriaId() { return categoriaId; }
    public Integer getFormalidade() { return formalidade; }
    public Integer getFaixaTermica() { return faixaTermica; }
    public Long getCorPrimariaId() { return corPrimariaId; }
    public Long getCorSecundariaId() { return corSecundariaId; }
    public Long getEstampaId() { return estampaId; }
    public Long getTecidoId() { return tecidoId; }
    public Long getComprimentoMangaId() { return comprimentoMangaId; }
    public String getComprimentoPeca() { return comprimentoPeca; }
    public String getMarca() { return marca; }
    public boolean isVesteSozinha() { return vesteSozinha; }
    public boolean isSozinhaNaoSeAplica() { return sozinhaNaoSeAplica; }
    public String getFotoUrl() { return fotoUrl; }
    public boolean isDisponivel() { return disponivel; }
    public int getVezesUsada() { return vezesUsada; }
    public LocalDate getUltimoUso() { return ultimoUso; }
    public LocalDateTime getCriadaEm() { return criadaEm; }
    public Set<Long> getEtiquetaIds() { return etiquetaIds; }
}
