package de.edameh.technologie.service;

import de.edameh.technologie.dto.TechnologieResponse;
import de.edameh.technologie.domain.Technologie;
import de.edameh.technologie.repository.TechnologieRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TechnologieService {

    private final TechnologieRepository technologieRepository;

    @Transactional(readOnly = true)
    public List<TechnologieResponse> alleTechnologien(String suchbegriff) {


        if (suchbegriff != null && suchbegriff.length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Suchbegriff darf maximal 100 Zeichen lang sein."
            );
        }

        String suchtext = suchbegriff == null
                ? ""
                : suchbegriff.strip();

        // انتخاب Query مناسب بر اساس وجود عبارت جست‌وجو
        List<Technologie> technologien;

        if (suchtext.isEmpty()) {
            technologien = technologieRepository.findAllByOrderByNameAsc();
        } else {
            technologien =
                    technologieRepository
                            .findByNameContainingIgnoreCaseOrderByNameAsc(suchtext);
        }

        //  : تبدیل Entityهای دیتابیس به DTOهای پاسخ API
        return technologien.stream()
                .map(technologie -> new TechnologieResponse(
                        technologie.getId(),
                        technologie.getName()
                ))
                .toList();
    }


}
