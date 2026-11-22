package de.edameh.kategorie.service;

import de.edameh.kategorie.dto.KategorieResponse;
import de.edameh.kategorie.repository.KategorieRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class KategorieService {

    private final KategorieRepository kategorieRepository;

    @Transactional(readOnly = true)
    public List<KategorieResponse> alleKategorien(){

    return kategorieRepository.findAllByOrderByNameAsc().stream().map(x -> new KategorieResponse(
             x.getId()
            ,x.getName()

    )).toList();

    }

}
