package de.edameh.technologie.repository;

import de.edameh.technologie.domain.Technologie;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TechnologieRepository extends JpaRepository<Technologie, Long> {


    List<Technologie> findAllByOrderByNameAsc();

    /**
     * فناوری‌هایی را پیدا می‌کند که نامشان شامل متن جست‌وجو باشد.
     * حروف بزرگ و کوچک در جست‌وجو تفاوتی ندارند.
     * containing = لازم نیست اسم دقیقا درست باشه حتی اگه بخشی از اون هم درست باشه کافیه
     */
    List<Technologie> findByNameContainingIgnoreCaseOrderByNameAsc(String suchbegriff);


}
