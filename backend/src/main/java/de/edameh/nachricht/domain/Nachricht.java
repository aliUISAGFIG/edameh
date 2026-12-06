package de.edameh.nachricht.domain;


import de.edameh.benutzer.domain.Benutzer;
import de.edameh.unterhaltung.domain.Unterhaltung;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "nachrichten")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Nachricht {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "unterhaltung_id", nullable = false)
    private Unterhaltung unterhaltung;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "absender_id", nullable = false)
    private Benutzer absender;


    @Column(name = "inhalt", nullable = false, columnDefinition = "text")
    private String inhalt;

    @Column(name = "gesendet_am", nullable = false, updatable = false)
    private LocalDateTime gesendetAm;

    @Column(name = "gelesen", nullable = false)
    private boolean gelesen = false;


    public Nachricht(
            Unterhaltung unterhaltung,
            Benutzer absender,
            String inhalt
    ) {

        this.unterhaltung = Objects.requireNonNull(unterhaltung);
        this.absender = Objects.requireNonNull(absender);

        Long absenderId = absender.getId();

        boolean istTeilnehmer =
                Objects.equals(
                        unterhaltung.getEigentuemer().getId(),
                        absenderId
                )
                        || Objects.equals(
                        unterhaltung.getInteressent().getId(),
                        absenderId
                );

        if (absenderId == null || !istTeilnehmer) {

            throw new IllegalArgumentException(
                    "Der Absender muss Teilnehmer der Unterhaltung sein."
            );
        }

        if (inhalt == null
                || inhalt.isBlank()
                || inhalt.strip().length() > 2000) {

            throw new IllegalArgumentException(
                    "Eine Nachricht muss zwischen 1 und 2000 Zeichen enthalten."
            );
        }

        this.inhalt = inhalt.strip();
    }

    @PrePersist
   void vorDemSpeichern(){

    gesendetAm = LocalDateTime.now();

    }
}
