package de.edameh.technologie.controller;


import de.edameh.technologie.dto.TechnologieResponse;
import de.edameh.technologie.service.TechnologieService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/technologien")
@RequiredArgsConstructor
public class TechnologieController {

    private final TechnologieService technologieService;

    @GetMapping
    public List<TechnologieResponse> alleTechnologien(
            @RequestParam(required = false) String suchbegriff) {

        return technologieService.alleTechnologien(suchbegriff);

    }
}
