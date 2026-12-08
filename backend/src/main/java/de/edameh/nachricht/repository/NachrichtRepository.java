package de.edameh.nachricht.repository;

import de.edameh.nachricht.domain.Nachricht;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.domain.Pageable;

public interface NachrichtRepository extends JpaRepository<Nachricht, Long> {

    long countByUnterhaltung_Id(Long unterhaltungId);



    @EntityGraph(attributePaths = "absender")
    Page<Nachricht> findByUnterhaltung_Id(
            Long unterhaltungId,
            Pageable pageable
    );

}
