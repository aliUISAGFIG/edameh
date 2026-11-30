package de.edameh.anzeige.domain;


import de.edameh.benutzer.domain.Benutzer;
import de.edameh.kategorie.domain.Kategorie;
import de.edameh.technologie.domain.Technologie;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.BatchSize;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Entity
@Table(name = "anzeigen")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Anzeige {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "eigentuemer_id", nullable = false)
    private Benutzer eigentuemer;


    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "kategorie_id", nullable = false)
    private Kategorie kategorie;

    @Column(name = "titel", nullable = false, length = 120)
    private String titel;


    @Column(name = "beschreibung", nullable = false, columnDefinition = "text")
    private String beschreibung;


    @Enumerated(EnumType.STRING)
    @Column(name = "anzeigentyp", nullable = false, length = 40)
    private Anzeigentyp anzeigentyp;


    @Enumerated(EnumType.STRING)
    @Column(name = "projektstand", nullable = false, length = 40)
    private Projektstand projektstand;

    @BatchSize(size = 50)
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "anzeige_arbeitsweisen", //می‌گه این مقادیر در کدوم جدول ذخیره بشن و با anzeige_id <-> id به هم وصل ان.
            joinColumns = @JoinColumn(name = "anzeige_id", nullable = false))
    @Enumerated(EnumType.STRING) //می‌گه مقدار Enum به‌صورت متن مثل HYBRID ذخیره بشه.
    @Column(name = "arbeitsweise", nullable = false, length = 20)
    private Set<Arbeitsweise> arbeitsweisen = new HashSet<>();


    @Column(name = "standort", length = 120)
    private String standort;


    @Column(name = "projektlink", length = 500)
    private String projektlink;


    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Anzeigenstatus status = Anzeigenstatus.ACTIVE;


    @BatchSize(size = 50)
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "anzeige_technologien",
            joinColumns = @JoinColumn(name = "anzeige_id", nullable = false),
            inverseJoinColumns = @JoinColumn(name = "technologie_id", nullable = false))
    private Set<Technologie> technologien = new HashSet<>();


    @Column(name = "erstellt_am", nullable = false, updatable = false)
    private LocalDateTime erstelltAm;


    @Column(name = "aktualisiert_am", nullable = false)
    private LocalDateTime aktualisiertAm;


    @Column(name = "geschlossen_am")
    private LocalDateTime geschlossenAm;


    @Column(name = "geloescht_am")
    private LocalDateTime geloeschtAm;

    public Anzeige(Benutzer eigentuemer,
                   Kategorie kategorie,
                   String titel,
                   String beschreibung,
                   Anzeigentyp anzeigentyp,
                   Projektstand projektstand,
                   Set<Arbeitsweise> arbeitsweisen,
                   Set<Technologie> technologien) {

        this.eigentuemer = Objects.requireNonNull(eigentuemer);
        this.kategorie = Objects.requireNonNull(kategorie);
        this.titel = Objects.requireNonNull(titel);
        this.beschreibung = Objects.requireNonNull(beschreibung);
        this.anzeigentyp = Objects.requireNonNull(anzeigentyp);
        this.projektstand = Objects.requireNonNull(projektstand);

        if (arbeitsweisen == null || arbeitsweisen.isEmpty()) {
            throw new IllegalArgumentException("Mindestens eine Arbeitsweise ist erforderlich.");

        }

        if (technologien == null || technologien.isEmpty()) {
            throw new IllegalArgumentException(
                    "Mindestens eine Technologie ist erforderlich."
            );
        }

        this.arbeitsweisen.addAll(arbeitsweisen);
        this.technologien.addAll(technologien);

    }

    //zweite constructur mit freiwilige fielder wie (standort, projektlink)
    public Anzeige(
            Benutzer eigentuemer,
            Kategorie kategorie,
            String titel,
            String beschreibung,
            Anzeigentyp anzeigentyp,
            Projektstand projektstand,
            Set<Arbeitsweise> arbeitsweisen,
            Set<Technologie> technologien,
            String standort,
            String projektlink
    ) {
        this(
                eigentuemer,
                kategorie,
                titel,
                beschreibung,
                anzeigentyp,
                projektstand,
                arbeitsweisen,
                technologien
        );

        this.standort = standort;
        this.projektlink = projektlink;
    }

    public void bearbeiten(
            Kategorie kategorie,
            String titel,
            String beschreibung,
            Anzeigentyp anzeigentyp,
            Projektstand projektstand,
            Set<Arbeitsweise> arbeitsweisen,
            Set<Technologie> technologien,
            String standort,
            String projektlink
    ) {


        Set<Arbeitsweise> neueArbeitsweisen =
                Set.copyOf(arbeitsweisen);

        Set<Technologie> neueTechnologien =
                Set.copyOf(technologien);

        if (neueArbeitsweisen.isEmpty()) {
            throw new IllegalArgumentException(
                    "Mindestens eine Arbeitsweise ist erforderlich."
            );
        }

        if (neueTechnologien.isEmpty()) {
            throw new IllegalArgumentException(
                    "Mindestens eine Technologie ist erforderlich."
            );
        }


        this.kategorie = Objects.requireNonNull(kategorie);
        this.titel = Objects.requireNonNull(titel);
        this.beschreibung = Objects.requireNonNull(beschreibung);
        this.anzeigentyp = Objects.requireNonNull(anzeigentyp);
        this.projektstand = Objects.requireNonNull(projektstand);
        this.standort = standort;
        this.projektlink = projektlink;


        if (!this.arbeitsweisen.equals(neueArbeitsweisen)) {
            this.arbeitsweisen.clear();
            this.arbeitsweisen.addAll(neueArbeitsweisen);
        }

        if (!this.technologien.equals(neueTechnologien)) {
            this.technologien.clear();
            this.technologien.addAll(neueTechnologien);
        }


        this.aktualisiertAm = LocalDateTime.now();
    }

    public void schliessen(){

    if (this.status == Anzeigenstatus.CLOSED){
        return;
    }

    LocalDateTime jetzt = LocalDateTime.now();
    this.status = Anzeigenstatus.CLOSED;
    this.aktualisiertAm = jetzt;
    this.geschlossenAm = jetzt;


    }

    public void loeschen() {

        if (this.geloeschtAm != null) {
            return;
        }

        LocalDateTime jetzt = LocalDateTime.now();

        this.geloeschtAm = jetzt;
        this.aktualisiertAm = jetzt;
    }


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

}
