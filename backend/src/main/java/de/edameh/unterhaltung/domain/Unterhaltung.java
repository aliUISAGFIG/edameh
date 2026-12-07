package de.edameh.unterhaltung.domain;

import de.edameh.anzeige.domain.Anzeige;
import de.edameh.benutzer.domain.Benutzer;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "unterhaltungen",

        uniqueConstraints = @UniqueConstraint(
                name = "uq_unterhaltungen_anzeige_interessent",
                columnNames = {"anzeige_id" , "interessent_id"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Unterhaltung {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "anzeige_id", nullable = false)
    private Anzeige anzeige;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eigentuemer_id", nullable = false)
    private Benutzer eigentuemer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interessent_id", nullable = false)
    private Benutzer interessent;

    @Column(
            name = "erstellt_am",
            nullable = false,
            updatable = false
    )
    private LocalDateTime erstelltAm;

    @Column(name = "aktualisiert_am", nullable = false)
    private LocalDateTime aktualisiertAm;

    @PrePersist
    void vorDemSpeichern() {
        LocalDateTime jetzt = LocalDateTime.now();
        this.erstelltAm = jetzt;
        this.aktualisiertAm = jetzt;
    }

    @PreUpdate
    void vorDemAktualisieren() {
        this.aktualisiertAm = LocalDateTime.now();
    }


    public Unterhaltung(
            Anzeige anzeige,
            Benutzer interessent
    ) {

        this.anzeige = Objects.requireNonNull(anzeige);
        this.eigentuemer = anzeige.getEigentuemer();
        this.interessent = Objects.requireNonNull(interessent);

        if (Objects.equals(
                eigentuemer.getId(),
                interessent.getId()
        )) {

            throw new IllegalArgumentException(
                    "Eigentümer und Interessent dürfen nicht identisch sein."
            );
        }
    }

    public boolean istTeilnehmer(Long benutzerId){

        return benutzerId != null
                &&(
                   Objects.equals(benutzerId, interessent.getId())
                || Objects.equals(benutzerId, eigentuemer.getId()));

    }
}
