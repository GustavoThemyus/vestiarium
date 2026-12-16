package io.github.gustavothemyus.vestiarium.tag;

import jakarta.persistence.*;

@Entity
@Table(name = "etiqueta")
public class Tag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long userId;

    @Column(name = "nome", nullable = false)
    private String name;

    protected Tag() {
    }

    public Tag(Long userId, String name) {
        this.userId = userId;
        this.name = name;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getName() { return name; }
}
