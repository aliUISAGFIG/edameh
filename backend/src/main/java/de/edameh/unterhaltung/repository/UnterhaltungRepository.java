package de.edameh.unterhaltung.repository;

import de.edameh.unterhaltung.domain.Unterhaltung;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface UnterhaltungRepository extends JpaRepository<Unterhaltung, Long > {


    Optional<Unterhaltung> findByAnzeige_IdAndInteressent_Id(
            Long anzeigeId,
            Long interessentId
    );


    boolean existsByAnzeige_IdAndInteressent_Id(
            Long anzeigeId,
            Long interessentId
    );

    @Query("""
            SELECT COUNT(u)
            FROM Unterhaltung u
            WHERE u.eigentuemer.id = :benutzerId
               OR u.interessent.id = :benutzerId
            """)
    long zaehleUnterhaltungen(
            @Param("benutzerId") Long benutzerId
    );


    @Modifying //benutzen wenn wir databasee ändern wollen und nicht lesen wollen
    @Query(value = """
        UPDATE unterhaltungen
        SET aktualisiert_am = GREATEST(
            aktualisiert_am,
            :gesendetAm
        )
        WHERE id = :unterhaltungId
        """, nativeQuery = true)
    int aktualisiereLetzteAktivitaet(
            @Param("unterhaltungId") Long unterhaltungId,
            @Param("gesendetAm") LocalDateTime gesendetAm
    );



}
