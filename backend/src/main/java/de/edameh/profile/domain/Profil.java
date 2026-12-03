package de.edameh.profile.domain;


import de.edameh.anzeige.domain.Arbeitsweise;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.technologie.domain.Technologie;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.NonNull;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "profile")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Profil {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "benutzer_id", nullable = false, unique = true
    )
    private Benutzer benutzer;


    @Column(name = "erstellt_am", nullable = false)
    private LocalDateTime erstelltAm;

    @Column(name = "ueber_mich", columnDefinition = "text")
    private String ueberMich;

    @Column(name = "standort", length = 120)
    private String standort;

    @Enumerated(EnumType.STRING)
    @Column(name = "arbeitsweise", length = 20)
    private Arbeitsweise arbeitsweise;

    @Column(name = "github_link", length = 500)
    private String githubLink;

    @Column(name = "aktualisiert_am", nullable = false)
    private LocalDateTime aktualisiertAm;

    @Column(name = "linkedin_link", length = 500)
    private String linkedinLink;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "profil_technologien",
            joinColumns = @JoinColumn(name = "profil_id", nullable = false),
            inverseJoinColumns = @JoinColumn(name = "technologie_id", nullable = false
            )
    )
    private Set<Technologie> technologien = new HashSet<>();


    public Profil(Benutzer benutzer) {
        this.benutzer = benutzer;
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



    public void setTechnologien(@NonNull Set<Technologie> technologiens) {
        this.technologien = technologiens;
    }


    public void bearbeiten(
            String ueberMich,
            String standort,
            Arbeitsweise arbeitsweise,
            String githubLink,
            String linkedinLink,
            Set<Technologie> technologien
    ) {

        Set<Technologie> neueTechnologien =
                Set.copyOf(technologien);

        if (neueTechnologien.size() > 20) {
            throw new IllegalArgumentException(
                    "Ein Profil darf höchstens 20 Technologien enthalten."
            );
        }

        this.ueberMich = ueberMich;
        this.standort = standort;
        this.arbeitsweise = arbeitsweise;
        this.githubLink = githubLink;
        this.linkedinLink = linkedinLink;

        // Die bestehende Hibernate-Collection beibehalten.
        if (!this.technologien.equals(neueTechnologien)) {

            this.technologien.clear();
            this.technologien.addAll(neueTechnologien);
        }

        this.aktualisiertAm = LocalDateTime.now();
    }

}




