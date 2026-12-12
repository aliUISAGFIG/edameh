
CREATE INDEX idx_unterhaltungen_eigentuemer_id
    ON unterhaltungen (eigentuemer_id);


CREATE INDEX idx_unterhaltungen_interessent_id
    ON unterhaltungen (interessent_id);


CREATE INDEX idx_nachrichten_unterhaltung_gesendet
    ON nachrichten (unterhaltung_id, gesendet_am DESC, id DESC);


CREATE INDEX idx_nachrichten_ungelesen
    ON nachrichten (unterhaltung_id, absender_id)
    WHERE gelesen = false;