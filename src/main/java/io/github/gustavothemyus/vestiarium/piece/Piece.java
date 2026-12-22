package io.github.gustavothemyus.vestiarium.piece;

import io.github.gustavothemyus.vestiarium.shared.Dates;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "peca")
public class Piece {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long userId;

    @Column(name = "nome")
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "slot", nullable = false)
    private Slot slot;

    // Catalogs come in as ids, never as loose text (data model).
    @Column(name = "categoria_id")
    private Long categoryId;

    @Column(name = "formalidade")
    private Integer formality;

    @Column(name = "faixa_termica")
    private Integer thermalBand;

    @Column(name = "cor_primaria_id")
    private Long primaryColorId;

    @Column(name = "cor_secundaria_id")
    private Long secondaryColorId;

    @Column(name = "estampa_id")
    private Long patternId;

    @Column(name = "tecido_id")
    private Long fabricId;

    /** Second fabric by concentration; only set together with {@code fabricId}. */
    @Column(name = "tecido_secundario_id")
    private Long secondaryFabricId;

    @Column(name = "comprimento_manga_id")
    private Long sleeveLengthId;

    @Column(name = "comprimento_peca")
    private String pieceLength;

    @Column(name = "marca")
    private String brand;

    @Column(name = "veste_sozinha", nullable = false)
    private boolean wornAlone = true;

    /**
     * Trousers, skirt, footwear, bag and accessory are never "worn alone": the question makes no sense for them.
     */
    @Column(name = "sozinha_nao_se_aplica", nullable = false)
    private boolean aloneNotApplicable;

    @Column(name = "foto_url")
    private String photoUrl;

    @Column(name = "disponivel", nullable = false)
    private boolean available = true;

    @Column(name = "vezes_usada", nullable = false)
    private int timesUsed;

    @Column(name = "ultimo_uso")
    private LocalDate lastUse;

    @Column(name = "criada_em", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "peca_etiqueta", joinColumns = @JoinColumn(name = "peca_id"))
    @Column(name = "etiqueta_id")
    @BatchSize(size = 100)
    private Set<Long> tagIds = new HashSet<>();

    protected Piece() {
    }

    public Piece(Long userId) {
        this.userId = userId;
    }

    /** Copies the editable fields of the request. The service has already resolved the slot. */
    void apply(PieceRequest r, Slot resolvedSlot) {
        this.name = blankToNull(r.name());
        this.slot = resolvedSlot;
        this.categoryId = r.categoryId();
        this.formality = r.formality();
        this.thermalBand = r.thermalBand();
        this.primaryColorId = r.primaryColorId();
        this.secondaryColorId = r.secondaryColorId();
        this.patternId = r.patternId();
        this.fabricId = r.fabricId();
        this.secondaryFabricId = r.secondaryFabricId();
        this.sleeveLengthId = r.sleeveLengthId();
        this.pieceLength = blankToNull(r.pieceLength());
        this.brand = blankToNull(r.brand());
        this.aloneNotApplicable = Boolean.TRUE.equals(r.aloneNotApplicable());
        // "not applicable" never turns into "needs a third piece": the engine only looks at wornAlone == false
        this.wornAlone = this.aloneNotApplicable || r.wornAlone() == null || r.wornAlone();
        this.photoUrl = blankToNull(r.photoUrl());
    }

    void setPhoto(String url) {
        this.photoUrl = url;
    }

    void replaceTags(Set<Long> ids) {
        this.tagIds.clear();
        this.tagIds.addAll(ids);
    }

    /**
     * RN-05/RN-06: marking as used makes the piece unavailable, free and manual. Going from available to
     * unavailable counts one use (RF-28); unmarking does not undo the count.
     */
    public void setAvailable(boolean fresh) {
        if (this.available && !fresh) {
            this.timesUsed++;
            this.lastUse = Dates.today();
        }
        this.available = fresh;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getName() { return name; }
    public Slot getSlot() { return slot; }
    public Long getCategoryId() { return categoryId; }
    public Integer getFormality() { return formality; }
    public Integer getThermalBand() { return thermalBand; }
    public Long getPrimaryColorId() { return primaryColorId; }
    public Long getSecondaryColorId() { return secondaryColorId; }
    public Long getPatternId() { return patternId; }
    public Long getFabricId() { return fabricId; }
    public Long getSecondaryFabricId() { return secondaryFabricId; }
    public Long getSleeveLengthId() { return sleeveLengthId; }
    public String getPieceLength() { return pieceLength; }
    public String getBrand() { return brand; }
    public boolean isWornAlone() { return wornAlone; }
    public boolean isAloneNotApplicable() { return aloneNotApplicable; }
    public String getPhotoUrl() { return photoUrl; }
    public boolean isAvailable() { return available; }
    public int getTimesUsed() { return timesUsed; }
    public LocalDate getLastUse() { return lastUse; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Set<Long> getTagIds() { return tagIds; }
}
