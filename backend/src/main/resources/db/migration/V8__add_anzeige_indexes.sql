-- Unterstützt die öffentliche Anzeigenliste mit Statusfilter und stabiler chronologischer Sortierung

CREATE INDEX idx_anzeigen_status_erstellt_nicht_geloescht
    ON anzeigen (
                 status,
                 erstellt_am DESC,
                 id DESC
        )
    WHERE geloescht_am IS NULL;


-- Unterstützt die Verwaltung eigener Anzeigen und die Berechnung der Profilstatistik

CREATE INDEX idx_anzeigen_eigentuemer_erstellt_nicht_geloescht
    ON anzeigen (
                 eigentuemer_id,
                 erstellt_am DESC,
                 id DESC
        )
    WHERE geloescht_am IS NULL;