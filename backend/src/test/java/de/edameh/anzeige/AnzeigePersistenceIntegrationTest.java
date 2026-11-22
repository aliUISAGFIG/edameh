package de.edameh.anzeige;

import de.edameh.anzeige.domain.*;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.domain.Kategorie;
import de.edameh.kategorie.repository.KategorieRepository;
import de.edameh.technologie.domain.Technologie;
import de.edameh.technologie.repository.TechnologieRepository;
import static org.junit.jupiter.api.Assertions.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;


@SpringBootTest
public class AnzeigePersistenceIntegrationTest extends AbstractPostgresIntegrationTest {

 @Autowired
private KategorieRepository kategorieRepository;

@Autowired
private BenutzerRepository benutzerRepository;

 @Autowired
 private TechnologieRepository technologieRepository;

 @Autowired
 private AnzeigeRepository anzeigeRepository;

 @Autowired
 private EntityManager entityManager;

 @Autowired
 private JdbcTemplate jdbcTemplate;

  @Test
  @Transactional
  void anzeigeMitBeziehungenWirdGespeichert(){

      String email = "anzeige-" + UUID.randomUUID() + "@example.com";

      Benutzer eigentuemer = benutzerRepository.saveAndFlush(
              new Benutzer(email, "HashPasswort", "KarimAbdullahi")
      );

      Kategorie kategorie =
              kategorieRepository.
              findAllByOrderByNameAsc()
              .stream()
              .filter(k -> "BACKEND".equals(k.getName()))
              .findFirst()
              .orElseThrow();

      List<Technologie> katalog =
              technologieRepository.findAllByOrderByNameAsc();

      Technologie java = katalog.stream()
              .filter(t -> "Java".equals(t.getName()))
              .findFirst()
              .orElseThrow();

      Technologie springBoot = katalog.stream()
              .filter(t -> "Spring Boot".equals(t.getName()))
              .findFirst()
              .orElseThrow();


      // eine Anzeige wird erstellt
      Anzeige anzeige = new Anzeige(
              eigentuemer,
              kategorie,
              "Java-Backend für Lernprojekt gesucht",
              "Ich suche Unterstützung bei der Entwicklung einer Java-REST-API.",
              Anzeigentyp.UNTERSTUETZUNG_GESUCHT,
              Projektstand.IN_ENTWICKLUNG,
              Set.of(Arbeitsweise.REMOTE, Arbeitsweise.HYBRID),
              Set.of(java, springBoot)
      );

      Anzeige gespeichert = anzeigeRepository.saveAndFlush(anzeige);
      assertNotNull(gespeichert);

      Long anzeigeId = gespeichert.getId();
      assertNotNull(anzeigeId);

      entityManager.clear();

      Anzeige geladene = anzeigeRepository.findById(anzeigeId).orElseThrow();
      assertEquals(eigentuemer.getId(), geladene.getEigentuemer().getId());

      assertEquals("BACKEND" , geladene.getKategorie().getName());

      assertEquals(Set.of(Arbeitsweise.REMOTE, Arbeitsweise.HYBRID), geladene.getArbeitsweisen());

        //Alle Technologien die diese Anzeige hat in einem Set speichern
      Set<String> technologieNamen = geladene.getTechnologien().stream().map(Technologie::getName).collect(Collectors.toSet());
      assertEquals(Set.of("Java", "Spring Boot"), technologieNamen);
      assertEquals(Anzeigenstatus.ACTIVE, geladene.getStatus());
      assertNotNull(geladene.getErstelltAm());
      assertNotNull(geladene.getAktualisiertAm());

      Long arbeitsweiseAnzahl = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM anzeige_technologien WHERE anzeige_id = ?",
              Long.class,
              anzeigeId);

      Long technologienAnzahl = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM anzeige_technologien WHERE anzeige_id = ?",
              Long.class,
              anzeigeId
      );

      assertEquals(2L , technologienAnzahl);
      assertEquals(2L , arbeitsweiseAnzahl);

  }
}
