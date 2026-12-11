package de.edameh.nachricht.repository;

import de.edameh.nachricht.domain.Nachricht;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NachrichtRepository extends JpaRepository<Nachricht, Long> {

    long countByUnterhaltung_Id(Long unterhaltungId);



    @EntityGraph(attributePaths = "absender")
    Page<Nachricht> findByUnterhaltung_Id(
            Long unterhaltungId,
            Pageable pageable
    );

    @Modifying
    @Query("""
            UPDATE Nachricht n
            SET n.gelesen = true
            WHERE n.unterhaltung.id = :unterhaltungId
              AND n.absender.id = :andererTeilnehmerId
              AND n.gelesen = false
            """)
    void markiereAlsGelesen(
            @Param("unterhaltungId") Long unterhaltungId,
            @Param("andererTeilnehmerId") Long andererTeilnehmerId
    );

}
