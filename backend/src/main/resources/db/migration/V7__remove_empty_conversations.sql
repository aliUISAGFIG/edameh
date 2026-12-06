-- Entfernt Unterhaltungen aus der bisherigen Implementierung,
-- die noch keine Nachrichten enthalten.

DELETE FROM unterhaltungen u
WHERE NOT EXISTS (
    SELECT 1
    FROM nachrichten n
    WHERE n.unterhaltung_id = u.id
);