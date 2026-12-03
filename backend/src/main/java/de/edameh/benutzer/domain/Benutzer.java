package de.edameh.benutzer.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "benutzer")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Benutzer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "e_mail", nullable = false, unique = true, length = 254)
    private String eMail;

    @Column(name = "passwort_hash", nullable = false, length = 255)
    private String passwortHash;

    @Column(name = "anzeigename", nullable = false, length = 50)
    private String anzeigename;

    @Column(name = "erstellt_am", nullable = false)
    private LocalDateTime erstelltAm;

    @Column(name = "aktualisiert_am", nullable = false)
    private LocalDateTime aktualisiertAm;

    public Benutzer(String eMail, String passwortHash, String anzeigename) {
        this.eMail = eMail;
        this.passwortHash = passwortHash;
        this.anzeigename = anzeigename;
    }

    public void anzeigenameAendern(String anzeigename) {

            if (anzeigename == null ||
                anzeigename.isBlank() ||
                anzeigename.length() < 3 ||
                anzeigename.length() > 50
                ) {
                     throw new IllegalArgumentException(
                    "Der Anzeigename muss zwischen 3 und 50 Zeichen lang sein."
            );
        }

        this.anzeigename = anzeigename;

    }


    @PrePersist
    void vorDemSpeichern() {
        LocalDateTime jetzt = LocalDateTime.now();
        this.aktualisiertAm = jetzt;
        this.erstelltAm = jetzt;
    }

    @PreUpdate
    void vorDemAktualisieren() {
        this.aktualisiertAm = LocalDateTime.now();
    }

}