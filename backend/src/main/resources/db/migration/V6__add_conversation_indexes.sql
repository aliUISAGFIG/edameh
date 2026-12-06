-- Beschleunigt die Suche nach Unterhaltungen des Eigentümers.
CREATE INDEX idx_unterhaltungen_eigentuemer_id
    ON unterhaltungen (eigentuemer_id);

-- Beschleunigt die Suche nach Unterhaltungen des Interessenten.
CREATE INDEX idx_unterhaltungen_interessent_id
    ON unterhaltungen (interessent_id);

-- Unterstützt das Laden der neuesten Nachrichten einer Unterhaltung.
CREATE INDEX idx_nachrichten_unterhaltung_gesendet
    ON nachrichten (unterhaltung_id, gesendet_am DESC, id DESC);

-- Unterstützt das Zählen ungelesener Nachrichten.
CREATE INDEX idx_nachrichten_ungelesen
    ON nachrichten (unterhaltung_id, absender_id)
    WHERE gelesen = false;