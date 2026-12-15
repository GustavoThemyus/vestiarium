package io.github.gustavothemyus.vestiarium.etiqueta;

import jakarta.persistence.*;

@Entity
@Table(name = "etiqueta")
public class Etiqueta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(nullable = false)
    private String nome;

    protected Etiqueta() {
    }

    public Etiqueta(Long usuarioId, String nome) {
        this.usuarioId = usuarioId;
        this.nome = nome;
    }

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public String getNome() { return nome; }
}
