package de.edameh.nachricht.repository;

import de.edameh.nachricht.domain.Nachricht;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NachrichtRepository extends JpaRepository<Nachricht, Long> {

    long countByUnterhaltung_Id(Long unterhaltungId);

}
