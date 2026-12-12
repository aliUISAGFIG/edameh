package de.edameh.anzeige;

import de.edameh.anzeige.domain.*;
import de.edameh.anzeige.repository.AnzeigeRepository;
import de.edameh.auth.AbstractPostgresIntegrationTest;
import de.edameh.auth.security.AngemeldeterBenutzer;
import de.edameh.benutzer.domain.Benutzer;
import de.edameh.benutzer.repository.BenutzerRepository;
import de.edameh.kategorie.repository.KategorieRepository;
import de.edameh.technologie.repository.TechnologieRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request
        .SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.*;


@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
public class AnzeigePerformanceIntegrationTest
        extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BenutzerRepository benutzerRepository;

    @Autowired
    private AnzeigeRepository anzeigeRepository;

    @Autowired
    private KategorieRepository kategorieRepository;

    @Autowired
    private TechnologieRepository technologieRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private final List<Long> benutzerIds = new ArrayList<>();
    private final List<Long> anzeigenIds = new ArrayList<>();

    private final String suchbegriff =
            "performance-" + UUID.randomUUID();

    private Long benutzerId;


    /**
     * بررسی می‌کند که با افزایش تعداد آگهی‌های یک صفحه،
     * تعداد دستورهای SQL به همان نسبت زیاد نشود.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void anzeigenlisteVermeidetNPlusEins(
            boolean eigeneAnzeigen
    ) throws Exception {

        erstelleTestdaten(eigeneAnzeigen);

        Statistics statistik = entityManagerFactory
                .unwrap(SessionFactory.class)
                .getStatistics();

        assertTrue(statistik.isStatisticsEnabled());

        long kleineSeite = messeAnfragen(
                statistik,
                eigeneAnzeigen,
                1
        );

        long grosseSeite = messeAnfragen(
                statistik,
                eigeneAnzeigen,
                12
        );

        assertTrue(
                grosseSeite <= 6,
                "Zu viele SQL-Anweisungen: " + grosseSeite
        );

        assertTrue(
                grosseSeite <= kleineSeite + 2,
                "Die SQL-Anzahl wächst zu stark: "
                        + kleineSeite
                        + " -> "
                        + grosseSeite
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void zuGrosserOffsetErhaelt400(
            boolean eigeneAnzeigen
    ) throws Exception {

        if (eigeneAnzeigen) {

            transaktion().executeWithoutResult(status -> {

                benutzerId = neuerBenutzer().getId();

            });
        }

        mvc.perform(
                        listenAnfrage(
                                eigeneAnzeigen,
                                Integer.MAX_VALUE,
                                50
                        )
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.page")
                        .value("Die Seitennummer ist zu groß."));
    }

    //kontroliert ob flyway  diese indexes in pg-indexses erstellt hat
    @Test
    void anzeigenIndizesSindVorhanden() {

        Long anzahl = jdbcTemplate.queryForObject("""
                        SELECT COUNT(*)
                        FROM pg_indexes
                        WHERE schemaname = current_schema()
                          AND tablename = 'anzeigen'
                          AND indexname IN (
                              'idx_anzeigen_status_erstellt_nicht_geloescht',
                              'idx_anzeigen_eigentuemer_erstellt_nicht_geloescht'
                          )
                        """,
                Long.class
        );

        assertEquals(2L, anzahl);
    }

//------------------------------------------------Hilfsmethoden---------------------------------------------------------
    private void erstelleTestdaten(
            boolean eigeneAnzeigen
    ) {

        transaktion().executeWithoutResult(status -> {

            var kategorien = kategorieRepository
                    .findAllByOrderByNameAsc();

            var technologien = technologieRepository
                    .findAllByOrderByNameAsc();

            Benutzer gemeinsamerEigentuemer =
                    eigeneAnzeigen ? neuerBenutzer() : null;

            if (gemeinsamerEigentuemer != null) {

                benutzerId = gemeinsamerEigentuemer.getId();
            }

            for (int i = 0; i < 13; i++) {

                // آگهی‌های عمومی آزمایشی هرکدام صاحب متفاوتی دارند.
                Benutzer eigentuemer =
                        eigeneAnzeigen
                                ? gemeinsamerEigentuemer
                                : neuerBenutzer();

                Anzeige anzeige = new Anzeige(
                        eigentuemer,
                        kategorien.get(i % kategorien.size()),
                        "Testanzeige " + suchbegriff,
                        "Beschreibung für den Performance-Integrationstest.",
                        Anzeigentyp.UNTERSTUETZUNG_GESUCHT,
                        Projektstand.IN_ENTWICKLUNG,
                        Set.of(
                                Arbeitsweise.REMOTE,
                                Arbeitsweise.HYBRID
                        ),
                        Set.of(
                                technologien.get(0),
                                technologien.get(1)
                        ),
                        "Dortmund",
                        null
                );

                anzeigenIds.add(
                        anzeigeRepository
                                .saveAndFlush(anzeige)
                                .getId()
                );
            }
        });
    }


    private Benutzer neuerBenutzer() {

        Benutzer benutzer = benutzerRepository.saveAndFlush(
                new Benutzer(
                        "performance-" + UUID.randomUUID() + "@example.com",
                        "TestHash",
                        "PerformanceTester"
                )
        );

        benutzerIds.add(benutzer.getId());

        return benutzer;
    }

    private TransactionTemplate transaktion() {

        return new TransactionTemplate(transactionManager);
    }

    private MockHttpServletRequestBuilder listenAnfrage(
            boolean eigeneAnzeigen,
            int page,
            int size
    ) {

        String pfad = eigeneAnzeigen
                ? "/api/anzeigen/meine"
                : "/api/anzeigen";

        var anfrage = get(pfad)
                .param("page", String.valueOf(page))
                .param("size", String.valueOf(size))
                .param("sort", "erstelltAm,desc");

        if (eigeneAnzeigen) {

            anfrage.with(authentication(
                    UsernamePasswordAuthenticationToken.authenticated(
                            new AngemeldeterBenutzer(benutzerId),
                            null,
                            List.of()
                    )
            ));

        } else {

            anfrage.param("suchbegriff", suchbegriff);
        }

        return anfrage;
    }

    private long messeAnfragen(
            Statistics statistik,
            boolean eigeneAnzeigen,
            int size
    ) throws Exception {

        statistik.clear();

        mvc.perform(
                        listenAnfrage(
                                eigeneAnzeigen,
                                0,
                                size
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()")
                        .value(size))
                .andExpect(jsonPath("$.totalElements")
                        .value(13))
                .andExpect(jsonPath("$.content[0].technologien.length()")
                        .value(2))
                .andExpect(jsonPath("$.content[0].arbeitsweisen.length()")
                        .value(2));

        long anzahl = statistik.getPrepareStatementCount();

        assertTrue(
                anzahl >= 2,
                "Die SQL-Statistik enthält keine plausible Messung."
        );

        return anzahl;
    }

    @AfterEach
    void aufraeumen() {

        transaktion().executeWithoutResult(status -> {

            for (Long id : anzeigenIds) {

                jdbcTemplate.update(
                        "DELETE FROM anzeige_technologien WHERE anzeige_id = ?",
                        id
                );

                jdbcTemplate.update(
                        "DELETE FROM anzeige_arbeitsweisen WHERE anzeige_id = ?",
                        id
                );

                jdbcTemplate.update(
                        "DELETE FROM anzeigen WHERE id = ?",
                        id
                );
            }

            for (Long id : benutzerIds) {

                jdbcTemplate.update(
                        "DELETE FROM benutzer WHERE id = ?",
                        id
                );
            }
        });
    }


}
