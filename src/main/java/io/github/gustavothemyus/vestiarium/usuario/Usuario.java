package io.github.gustavothemyus.vestiarium.usuario;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "senha_hash", nullable = false)
    private String senhaHash;

    @Column(nullable = false)
    private String nome;

    @Column(name = "foto_url")
    private String fotoUrl;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm = LocalDateTime.now();

    protected Usuario() {
    }

    public Usuario(String email, String senhaHash, String nome) {
        this.email = email;
        this.senhaHash = senhaHash;
        this.nome = nome;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getSenhaHash() { return senhaHash; }
    public String getNome() { return nome; }
    public String getFotoUrl() { return fotoUrl; }

    public void renomear(String nome) { this.nome = nome; }
    public void trocarSenha(String senhaHash) { this.senhaHash = senhaHash; }
    public void definirFoto(String url) { this.fotoUrl = url; }
}
