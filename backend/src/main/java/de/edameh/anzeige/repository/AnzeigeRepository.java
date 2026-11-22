package de.edameh.anzeige.repository;

import de.edameh.anzeige.domain.Anzeige;
import org.springframework.data.jpa.repository.JpaRepository;


public interface AnzeigeRepository
        extends JpaRepository<Anzeige , Long> {
}
