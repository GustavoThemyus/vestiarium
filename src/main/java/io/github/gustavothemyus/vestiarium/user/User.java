package io.github.gustavothemyus.vestiarium.user;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "usuario")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "email", nullable = false, unique = true)
    private String email;

    @Column(name = "senha_hash", nullable = false)
    private String passwordHash;

    @Column(name = "nome", nullable = false)
    private String name;

    @Column(name = "google_sub", unique = true)
    private String googleSub;

    @Column(name = "senha_definida", nullable = false)
    private boolean passwordSet = true;

    @Column(name = "foto_url")
    private String photoUrl;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime createdOn = LocalDateTime.now();

    protected User() {
    }

    public User(String email, String passwordHash, String name) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.name = name;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public String getName() { return name; }
    public String getPhotoUrl() { return photoUrl; }
    public String getGoogleSub() { return googleSub; }
    public boolean isPasswordSet() { return passwordSet; }

    /** Account created through Google: the password is random and nobody knows it until the person sets one. */
    public static User fromGoogle(String email, String randomPasswordHash, String name, String googleSub) {
        User u = new User(email, randomPasswordHash, name);
        u.googleSub = googleSub;
        u.passwordSet = false;
        return u;
    }

    public void linkGoogle(String googleSub) { this.googleSub = googleSub; }

    public void rename(String name) { this.name = name; }
    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.passwordSet = true;
    }
    public void setPhoto(String url) { this.photoUrl = url; }
}
