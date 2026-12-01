
package de.edameh.anzeige.repository;

import de.edameh.anzeige.domain.Anzeige;
import de.edameh.anzeige.domain.Anzeigenstatus;
import jakarta.persistence.LockModeType;
import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AnzeigeRepository
        extends JpaRepository<Anzeige, Long>,
        JpaSpecificationExecutor<Anzeige> {
//------------------------------------------------------------------

    @Override
    @EntityGraph(attributePaths = {"eigentuemer", "kategorie"})
    Page<Anzeige> findAll(
            @NonNull Specification<Anzeige> spec,
            @NonNull Pageable pageable
    );

//-------------------------------------------------------------------
    @EntityGraph(attributePaths = {"eigentuemer", "kategorie"})
    Optional<Anzeige> findByIdAndGeloeschtAmIsNull(Long id);

//-------------------------------------------------------------------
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

//---------------------------------------------------------------------
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Anzeige a WHERE a.id = :id")
    Optional<Anzeige> findByIdForUpdate( @Param("id") Long id);
//----------------------------------------------------------------------------
    /**
     * Zählt die nicht gelöschten anzeigen eines benutzers
     * mit dem angegebenen Status
     */
    long countByEigentuemer_IdAndStatusAndGeloeschtAmIsNull(
            Long benutzerId,
            Anzeigenstatus status
    );



}

