package de.edameh.profile.repository;

import de.edameh.profile.domain.Profil;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProfilRepository extends JpaRepository<Profil,Long> {


    @EntityGraph(attributePaths = {"benutzer", "technologien"})
    Optional<Profil> findByBenutzer_Id(Long benutzer_id);


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT p
        FROM Profil p
        WHERE p.benutzer.id = :benutzerId
        """)
    Optional<Profil> findByBenutzerIdForUpdate(@Param("benutzerId") Long benutzerId);

}
