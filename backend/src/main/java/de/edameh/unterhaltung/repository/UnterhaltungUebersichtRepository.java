package de.edameh.unterhaltung.repository;

import de.edameh.unterhaltung.dto.UnterhaltungVorschauResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class UnterhaltungUebersichtRepository {

    private final NamedParameterJdbcTemplate jdbcTemplate;

    /**
     * Lädt alle Unterhaltungen eines Benutzers, auch
     * des anderen Teilnehmers, der letzten Nachricht
     * und der Anzahl ungelesener Nachrichten.
     */
    public List<UnterhaltungVorschauResponse> findeEigeneUnterhaltungen(
            Long benutzerId
    ) {

        String sql = """
                SELECT
                    u.id AS unterhaltung_id,
                    a.id AS anzeige_id,
                    a.titel AS anzeige_titel,
                    p.id AS andere_person_id,
                    p.anzeigename AS andere_person_name,
                    ln.inhalt AS letzte_nachricht_inhalt,
                    ln.gesendet_am AS letzte_nachricht_gesendet_am,

                    (
                        SELECT COUNT(*)
                        FROM nachrichten n
                        WHERE n.unterhaltung_id = u.id
                          AND n.absender_id = p.id
                          AND n.gelesen = false
                    ) AS ungelesene_nachrichten

                FROM unterhaltungen u

                JOIN anzeigen a
                    ON a.id = u.anzeige_id

                JOIN benutzer p
                    ON p.id = CASE
                        WHEN u.eigentuemer_id = :benutzerId
                            THEN u.interessent_id
                        ELSE u.eigentuemer_id
                    END

                 JOIN LATERAL (
                    SELECT n.inhalt, n.gesendet_am
                    FROM nachrichten n
                    WHERE n.unterhaltung_id = u.id
                    ORDER BY n.gesendet_am DESC, n.id DESC
                    LIMIT 1
                ) ln ON TRUE

                WHERE u.eigentuemer_id = :benutzerId
                   OR u.interessent_id = :benutzerId

                ORDER BY
                    ln.gesendet_am DESC,
                    u.id DESC
                """;

        return jdbcTemplate.query(
                sql,
                Map.of("benutzerId", benutzerId),
                (rs, rowNum) -> {

                    LocalDateTime gesendetAm = rs.getObject(
                            "letzte_nachricht_gesendet_am",
                            LocalDateTime.class
                    );

                    // Leere Unterhaltungen besitzen keine letzte Nachricht.
                    var letzteNachricht =
                            new UnterhaltungVorschauResponse.LetzteNachrichtResponse(
                                          rs.getString("letzte_nachricht_inhalt"),
                                          gesendetAm
                    );


                    return new UnterhaltungVorschauResponse(
                            rs.getLong("unterhaltung_id"),

                            new UnterhaltungVorschauResponse.AnzeigeResponse(
                                    rs.getLong("anzeige_id"),
                                    rs.getString("anzeige_titel")
                            ),

                            new UnterhaltungVorschauResponse.PersonResponse(
                                    rs.getLong("andere_person_id"),
                                    rs.getString("andere_person_name")
                            ),

                            letzteNachricht,

                            rs.getLong("ungelesene_nachrichten")
                    );
                }
        );
    }
}