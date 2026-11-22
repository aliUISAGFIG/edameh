package de.edameh.kategorie.repository;

import de.edameh.kategorie.domain.Kategorie;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface KategorieRepository extends JpaRepository<Kategorie , Long> {



List<Kategorie> findAllByOrderByNameAsc();



}
