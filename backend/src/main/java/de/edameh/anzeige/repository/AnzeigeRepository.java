
package de.edameh.anzeige.repository;

import de.edameh.anzeige.domain.Anzeige;
import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AnzeigeRepository
        extends JpaRepository<Anzeige, Long>,
        JpaSpecificationExecutor<Anzeige> {

    @Override
    @EntityGraph(attributePaths = {"eigentuemer", "kategorie"})
    Page<Anzeige> findAll(
            @NonNull Specification<Anzeige> spec,
            @NonNull Pageable pageable
    );

    //verwenden das, weil der inhaber darf seine gelöschte Anzeige nicht sehen
    @EntityGraph(attributePaths = {"eigentuemer", "kategorie"})
    Optional<Anzeige> findByIdAndGeloeschtAmIsNull(Long id);


    @Query(value = """
        SELECT EXISTS (
            SELECT 1
            FROM unterhaltungen u
            WHERE u.anzeige_id = :anzeigeId
              AND (
                  u.eigentuemer_id = :benutzerId
                  OR u.interessent_id = :benutzerId
              )
        )
        """, nativeQuery = true)
    boolean istUnterhaltungsteilnehmer(
            @Param("anzeigeId") Long anzeigeId,
            @Param("benutzerId") Long benutzerId
    );




}

