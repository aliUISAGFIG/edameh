
package de.edameh.anzeige.repository;

import de.edameh.anzeige.domain.Anzeige;
import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AnzeigeRepository
        extends JpaRepository<Anzeige, Long>,
        JpaSpecificationExecutor<Anzeige> {

    @Override
    @EntityGraph(attributePaths = {"eigentuemer", "kategorie"})
    Page<Anzeige> findAll(
            @NonNull Specification<Anzeige> spec,
            @NonNull Pageable pageable
    );
}

