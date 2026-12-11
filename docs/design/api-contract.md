# API Contract – Edameh

Dieses Dokument ist die **verbindliche Source of Truth** für die REST-API des MVP.

Ältere API-Entwürfe, insbesondere abweichende `/api/v1/...`-Varianten oder englische Endpoint-Namen, gelten als überholt.

**Basis-Pfad:** `/api`

Stand 2026-12-10: Lesestatus laut Entwickler erfolgreich implementiert und getestet. Die neuen Passwortgrenzen und die Laufzeit-Härtung beschreiben den Zielvertrag des Reviews 12.1; ihre Umsetzung und Abnahme stehen noch aus.

---

## 1. Gemeinsame Regeln

### 1.1 Authentifizierung

Das MVP verwendet serverseitige Sessions.

* Session-Cookie: `JSESSIONID`
* `HttpOnly`: Ja
* `Secure`: Ja in Produktion
* `SameSite`: `Lax`
* Frontend-Requests verwenden `credentials: "include"`.

JWT ist im MVP nicht vorgesehen.

### 1.2 CSRF

Für zustandsändernde Requests wird CSRF-Schutz verwendet.

**Endpoint zum Initialisieren/Abrufen des Tokens**

`GET /api/csrf`

**Authentifizierung erforderlich:** Nein

Beispielantwort:

```json
{
  "token": "..."
}
```

Der Server verwendet zusätzlich das Cookie `XSRF-TOKEN`. Das Frontend sendet den Token bei `POST`, `PUT`, `PATCH` und `DELETE` im Header:

`X-XSRF-TOKEN`

### 1.3 CORS in der Entwicklung

Für die lokale Entwicklung darf das React-Frontend unter:

`http://localhost:5173`

auf das Spring-Backend zugreifen.

CORS erlaubt nur den konfigurierten Frontend-Origin und verwendet `allowCredentials = true`.

### 1.4 Einheitliches Fehlerformat

Alle API-Fehler folgen grundsätzlich diesem Format:

```json
{
  "timestamp": "2026-09-27T18:30:00Z",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "message": "Die Eingabedaten sind ungültig.",
  "path": "/api/anzeigen",
  "fieldErrors": {
    "titel": "Titel muss zwischen 5 und 120 Zeichen lang sein."
  }
}
```

`fieldErrors` kann leer sein.

Typische Codes:

* `VALIDATION_ERROR`
* `UNAUTHORIZED`
* `FORBIDDEN`
* `NOT_FOUND`
* `CONFLICT`
* `EMAIL_ALREADY_EXISTS`
* `INVALID_CREDENTIALS`
* `ADVERTISEMENT_CLOSED`

---

## 2. Validierungsgrenzen

|Feld|Regel|
|-|-|
|eMail|gültige E-Mail, max. 254 Zeichen|
|anzeigename|3–50 Zeichen|
|passwort / passwortBestaetigung (Registrierung)|Mindestens 8 UTF-16-Codeeinheiten, nicht nur Leerraum; maximal 72 UTF-8-Bytes|
|passwort (Anmeldung)|Mindestens 8 UTF-16-Codeeinheiten, nicht nur Leerraum; maximal 72 UTF-8-Bytes|
|ueberMich|max. 1000 Zeichen|
|standort|max. 120 Zeichen|
|githubLink / linkedinLink|gültige URL, max. 500 Zeichen|
|titel|5–120 Zeichen|
|beschreibung|20–5000 Zeichen|
|projektlink|gültige URL, max. 500 Zeichen|
|technologieIds pro Anzeige|1–10|
|technologieIds pro Profil|0–20|
|nachrichteninhalt|1–2000 Zeichen nach dem Trimmen, nicht leer|
|suchbegriff|max. 100 Zeichen|

---

## 3. Feste Enum-Werte

### Anzeigentyp

* `UNTERSTUETZUNG_GESUCHT`
* `PROJEKT_GESUCHT`

### Projektstand

* `IDEE_PLANUNG`
* `IN_ENTWICKLUNG`
* `PROTOTYP_VORHANDEN`

### Arbeitsweise

* `REMOTE`
* `VOR_ORT`
* `HYBRID`

### Anzeigenstatus

* `ACTIVE`
* `CLOSED`

---

## 4. Authentifizierung

### Registrierung

`POST /api/registrierung`

**Authentifizierung erforderlich:** Nein

```json
{
  "eMail": "ali@example.com",
  "anzeigename": "Ali",
  "passwort": "MeinSicheresPasswort123",
  "passwortBestaetigung": "MeinSicheresPasswort123"
}
```

**Erfolg:** `201 Created`

```json
{
  "id": 1,
  "eMail": "ali@example.com",
  "anzeigename": "Ali"
}
```

Nach erfolgreicher Registrierung wird der Benutzer automatisch angemeldet und ein leeres Profil erstellt.

**Passwortregeln (Security-Review 12.1, Zielvertrag):** Beide Passwortfelder müssen die Validierungsgrenzen einhalten und exakt übereinstimmen. Passwörter werden weder getrimmt noch gekürzt oder normalisiert. Die 72-Byte-Grenze bezieht sich auf UTF-8, nicht auf die Anzahl sichtbarer Zeichen. Ungültige Eingaben liefern `400 VALIDATION_ERROR` mit dem jeweiligen Feldfehler. Eine bereits registrierte E-Mail liefert weiterhin `409 EMAIL_ALREADY_EXISTS`.

**Fehler:** `400 VALIDATION_ERROR`, `403 FORBIDDEN` bei fehlendem/ungültigem CSRF-Token, `409 EMAIL_ALREADY_EXISTS`.

---

### Anmeldung

`POST /api/anmeldung`

**Authentifizierung erforderlich:** Nein

```json
{
  "eMail": "ali@example.com",
  "passwort": "MeinSicheresPasswort123"
}
```

**Erfolg:** `200 OK`

```json
{
  "id": 1,
  "eMail": "ali@example.com",
  "anzeigename": "Ali"
}
```

**Geschäftsregeln (Security-Review 12.1, Zielvertrag):**

- Für das Passwort gelten dieselben Eingabegrenzen wie bei der Registrierung. Es wird unverändert geprüft.
- Ein unbekanntes Konto und ein falsches Passwort liefern für gültige Eingaben denselben Fehler `401 INVALID_CREDENTIALS`; es wird keine neue authentifizierte Session aufgebaut.
- Zur Verringerung des Laufzeitunterschieds erfolgt auch für ein unbekanntes Konto eine BCrypt-Prüfung gegen einen beim Service-Start erzeugten Dummy-Hash. Dies ist keine Garantie für exakt gleiche Antwortzeiten.
- Die E-Mail-Eindeutigkeit bei der Registrierung bleibt bewusst sichtbar; eine vollständige Verhinderung der Kontoenumeration ist daher nicht gewährleistet. Rate Limiting bleibt vor der Veröffentlichung umzusetzen.

**Fehler:** `400 VALIDATION_ERROR`, `401 INVALID_CREDENTIALS`, `403 FORBIDDEN` bei fehlendem/ungültigem CSRF-Token.

---

### Abmeldung

`POST /api/abmeldung`

**Authentifizierung erforderlich:** Ja

**Erfolg:** `204 No Content`

---

### Aktuell angemeldeter Benutzer

`GET /api/benutzer/ich`

**Authentifizierung erforderlich:** Ja

**Erfolg:** `200 OK`

```json
{
  "id": 1,
  "eMail": "ali@example.com",
  "anzeigename": "Ali"
}
```

---

## 5. Profile

### Eigenes Profil

`GET /api/profile/ich`

**Authentifizierung erforderlich:** Ja

**Erfolg:** `200 OK`

```json
{
  "benutzerId": 1,
  "anzeigename": "Ali",
  "ueberMich": "Ich interessiere mich für Backend- und Lernprojekte.",
  "standort": "Dortmund",
  "arbeitsweise": "REMOTE",
  "githubLink": "https://github.com/beispiel",
  "linkedinLink": null,
  "technologien": [
    { "id": 1, "name": "Java" },
    { "id": 2, "name": "Spring Boot" }
  ],
  "statistik": {
    "aktiveAnzeigen": 3,
    "unterhaltungen": 12,
    "mitgliedSeit": "2026-03-01"
  }
}
```

Die Statistikwerte werden berechnet und nicht als eigene Profilfelder gespeichert.

---

### Eigenes Profil bearbeiten

`PUT /api/profile/ich`

**Authentifizierung erforderlich:** Ja

```json
{
  "anzeigename": "Ali",
  "ueberMich": "Ich interessiere mich für Backend- und Lernprojekte.",
  "standort": "Dortmund",
  "arbeitsweise": "REMOTE",
  "githubLink": "https://github.com/beispiel",
  "linkedinLink": null,
  "technologieIds": [1, 2, 3]
}
```

`anzeigename` darf hier bearbeitet werden und muss 3–50 Zeichen lang sein. Der Wert wird weiterhin in `benutzer.anzeigename` gespeichert, nicht in `profile`.

**Erfolg:** `200 OK`

**Fehler:** `400`, `401`, `404`

---

### Öffentliches Profil

`GET /api/profile/{benutzerId}`

**Authentifizierung erforderlich:** Nein

**Erfolg:** `200 OK`

```json
{
  "benutzerId": 5,
  "anzeigename": "Leon",
  "ueberMich": "Ich arbeite gerne an Webprojekten.",
  "standort": "Dortmund",
  "arbeitsweise": "HYBRID",
  "githubLink": null,
  "linkedinLink": null,
  "technologien": [
    { "id": 1, "name": "Java" }
  ]
}
```

**Geschäftsregeln:**

- Das öffentliche Profil ist ohne Anmeldung abrufbar.
- Die Benutzer-ID wird aus dem URL-Pfad bestimmt.
- Persönliche Statistiken, E-Mail-Adresse und Passwort-Hash werden nicht ausgegeben.
- Optionale Profilfelder dürfen `null` sein.
- Technologien werden alphabetisch sortiert.
- Ein fehlender Benutzer oder ein fehlendes Profil führt zu `404 Not Found`.

**Fehler:** `404`

---

## 6. Auswahldaten

### Kategorien laden

`GET /api/kategorien`

**Authentifizierung erforderlich:** Nein

```json
[
  { "id": 1, "name": "BACKEND" },
  { "id": 2, "name": "FRONTEND" },
  { "id": 3, "name": "FULL_STACK" }
]
```

---

### Technologien laden

`GET /api/technologien`

**Authentifizierung erforderlich:** Nein

Optional:

`GET /api/technologien?suchbegriff=spring`

`suchbegriff` filtert Technologien case-insensitiv nach Name.

```json
[
  { "id": 1, "name": "Java" },
  { "id": 2, "name": "Spring Boot" }
]
```

Frontend-Formulare verwenden diese Endpoints statt hardcodierter Kategorien oder Technologien.

---

## 7. Anzeigen

### Öffentliche Anzeigenliste

`GET /api/anzeigen`

**Authentifizierung erforderlich:** Nein

### Query-Parameter

|Parameter|Bedeutung|Standard|
|-|-|-|
|suchbegriff|Suche in `titel` und `beschreibung`, case-insensitiv|–|
|kategorieId|exakte Kategorie|–|
|technologieIds|kommaseparierte IDs; **AND-Semantik**|–|
|standort|case-insensitive Textsuche|–|
|arbeitsweise|exakter Enum-Wert|–|
|page|Seitennummer, ab 0|`0`|
|size|Seitengröße|`20`|
|sort|erlaubte Sortierung|`erstelltAm,desc`|

**Maximale Seitengröße:** `50`

Erlaubte Sortierungen:

* `erstelltAm,desc`
* `erstelltAm,asc`

Beispiel:

`GET /api/anzeigen?suchbegriff=java&kategorieId=1&technologieIds=1,2&arbeitsweise=REMOTE&page=0&size=20&sort=erstelltAm,desc`

Bei mehreren `technologieIds` muss eine Anzeige **alle** ausgewählten Technologien enthalten.

**Erfolg:** `200 OK`

```json
{
  "content": [
    {
      "id": 15,
      "titel": "Backend-Unterstützung für Lernprojekt gesucht",
      "beschreibungKurz": "Ich suche Unterstützung für mein Spring-Boot-Projekt.",
      "anzeigename": "Leon",
      "kategorie": { "id": 1, "name": "BACKEND" },
      "technologien": [
        { "id": 1, "name": "Java" },
        { "id": 2, "name": "Spring Boot" }
      ],
      "projektstand": "IN_ENTWICKLUNG",
      "arbeitsweisen": ["REMOTE", "HYBRID"],
      "standort": null,
      "status": "ACTIVE",
      "erstelltAm": "2026-09-26T15:30:00"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

### Sichtbarkeitsregeln

* Gäste sehen alle `ACTIVE`, nicht gelöschten Anzeigen.
* Angemeldete Benutzer sehen öffentlich nur `ACTIVE`, nicht gelöschte Anzeigen **anderer** Benutzer.
* In Anzeigenlisten erscheinen eigene Anzeigen ausschließlich unter `/api/anzeigen/meine`. Der Detailabruf folgt den untenstehenden Zugriffsregeln.

---

### Anzeigendetails

`GET /api/anzeigen/{id}`

**Authentifizierung erforderlich:** Für `ACTIVE` und nicht gelöschte Anzeigen nein; für `CLOSED` und nicht gelöschte Anzeigen ja.

### Zugriffsregeln

* `ACTIVE` und nicht gelöscht: öffentlich sichtbar.
* `CLOSED` und nicht gelöscht: ausschließlich für den Eigentümer und Benutzer sichtbar, die bereits Teilnehmer einer Unterhaltung zu dieser Anzeige sind.
* Soft-gelöscht: `404 Not Found`, auch für Eigentümer und bisherige Unterhaltungsteilnehmer. Diese Regel hat Vorrang vor dem Anzeigenstatus.

**Erfolg:** `200 OK`

```json
{
  "id": 15,
  "eigentuemer": {
    "id": 5,
    "anzeigename": "Leon"
  },
  "kategorie": {
    "id": 1,
    "name": "BACKEND"
  },
  "titel": "Backend-Unterstützung für Lernprojekt gesucht",
  "beschreibung": "Ich suche Unterstützung für mein Spring-Boot-Projekt.",
  "anzeigentyp": "UNTERSTUETZUNG_GESUCHT",
  "projektstand": "IN_ENTWICKLUNG",
  "arbeitsweisen": ["REMOTE"],
  "standort": null,
  "projektlink": null,
  "status": "ACTIVE",
  "technologien": [
    { "id": 1, "name": "Java" },
    { "id": 2, "name": "Spring Boot" }
  ],
  "erstelltAm": "2026-09-26T15:30:00",
  "aktualisiertAm": "2026-09-26T15:30:00"
}
```

Gelöschte Anzeigen liefern `404 Not Found`.

---

### Anzeige erstellen

`POST /api/anzeigen`

**Authentifizierung erforderlich:** Ja

```json
{
  "titel": "Backend-Unterstützung für Lernprojekt gesucht",
  "beschreibung": "Ich suche Unterstützung für mein Spring-Boot-Projekt.",
  "anzeigentyp": "UNTERSTUETZUNG_GESUCHT",
  "kategorieId": 1,
  "projektstand": "IN_ENTWICKLUNG",
  "arbeitsweisen": ["REMOTE"],
  "standort": null,
  "projektlink": null,
  "technologieIds": [1, 2, 3]
}
```

**Erfolg:** `201 Created`

```json
{
  "id": 15
}
```

### Geschäftsregeln

* Eigentümer wird aus der Session bestimmt.
* `eigentuemerId` wird vom Client nicht akzeptiert.
* Neue Anzeige erhält `ACTIVE`.
* `VOR_ORT` und `HYBRID` benötigen `standort`.
* Kategorie und alle Technologie-IDs müssen existieren.

---

### Meine Anzeigen

`GET /api/anzeigen/meine`

**Authentifizierung erforderlich:** Ja

Optionale Parameter:

* `status=ACTIVE`
* `status=CLOSED`
* `page=0`
* `size=20`
* `sort=erstelltAm,desc`

**Erfolg:** `200 OK`

```json
{
  "content": [
    {
      "id": 15,
      "titel": "React-Frontend für Lernplattform gesucht",
      "beschreibungKurz": "Das Backend mit Spring Boot steht bereits.",
      "kategorie": { "id": 2, "name": "FRONTEND" },
      "technologien": [
        { "id": 8, "name": "React" },
        { "id": 9, "name": "TypeScript" },
        { "id": 2, "name": "Spring Boot" }
      ],
      "projektstand": "PROTOTYP_VORHANDEN",
      "arbeitsweisen": ["REMOTE"],
      "standort": null,
      "status": "ACTIVE",
      "erstelltAm": "2026-03-12T10:00:00"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```
### Sichtbarkeitsregeln

- Nur eigene Anzeigen werden angezeigt.
- ACTIVE und CLOSED werden berücksichtigt.
- Soft-gelöschte Anzeigen werden ausgeschlossen.
- Der Statusfilter ist optional.
- Die maximale Seitengröße beträgt 50.
- Erlaubte Sortierungen:
  - erstelltAm,asc
  - erstelltAm,desc
- Die ID dient als zweites Sortierkriterium.
Damit enthält die Response alle Daten, die die aktuelle „Meine Anzeigen“-UI pro Zeile benötigt.

---

### Anzeige bearbeiten

`PUT /api/anzeigen/{id}`

**Authentifizierung erforderlich:** Ja

Request entspricht fachlich dem Erstellen-Request.

**Erfolg:** `200 OK`

**Fehler:** `400`, `401`, `403`, `404`

Nur der Eigentümer darf bearbeiten. Eigentümer und Status können hier nicht geändert werden.

---

### Anzeige schließen

`POST /api/anzeigen/{id}/schliessen`

**Authentifizierung erforderlich:** Ja

Kein Request-Body.

**Erfolg:** `204 No Content`

- Nur der Eigentümer darf die Anzeige schließen.
- Der Status wird auf CLOSED gesetzt.
- geschlossenAm und aktualisiertAm werden aktualisiert.
- Erneutes Schließen liefert ebenfalls 204,
  ohne die Zeitstempel zu verändern.
- Geschlossene Anzeigen erscheinen nicht
  in der öffentlichen Anzeigenliste.
- Eigene geschlossene Anzeigen bleiben
  unter Meine Anzeigen sichtbar.
- Keine neuen Unterhaltungen.
- Bestehende Unterhaltungen bleiben nutzbar.
- Gelöschte oder nicht vorhandene Anzeigen liefern 404.

**Fehler:** `401`, `403`, `404`

---

### Anzeige löschen

`DELETE /api/anzeigen/{id}`

**Authentifizierung erforderlich:** Ja

Kein Request-Body.

**Erfolg:** `204 No Content`

**Geschäftsregeln:**

- Nur der Eigentümer darf die Anzeige löschen.
- ACTIVE und CLOSED dürfen gelöscht werden.
- Das Löschen erfolgt als Soft Delete.
- geloeschtAm und aktualisiertAm werden aktualisiert.
- Status und geschlossenAm bleiben unverändert.
- Gelöschte Anzeigen erscheinen weder öffentlich
  noch unter Meine Anzeigen.
- Der Detailabruf liefert für alle Benutzer 404.
- Gelöschte Anzeigen können nicht bearbeitet
  oder geschlossen werden.
- Bestehende Unterhaltungen und Nachrichten
  bleiben erhalten.
- Erneutes Löschen liefert 404.

**Fehler:** `401`, `403`, `404`
---

## 8. Unterhaltungen

### Unterhaltung starten

`POST /api/anzeigen/{anzeigeId}/unterhaltungen`

**Authentifizierung erforderlich:** Ja

**Request-Body:**

```json
{
  "inhalt": "Hallo, ich interessiere mich für dein Projekt."
}
```

**Neue Unterhaltung bei aktiver Anzeige:** `201 Created`

**Bereits vorhanden bei aktiver Anzeige:** `200 OK`

In beiden Erfolgsfällen:

```json
{
  "id": 7,
  "anzeigeId": 15
}
```

**Geschäftsregeln:**

- Der Nachrichteninhalt ist verpflichtend; nach dem Trimmen sind 1–2000 Zeichen erlaubt.
- Die Interessenten-ID wird ausschließlich aus der Session bestimmt; der Eigentümer wird aus der Anzeige übernommen.
- Eine neue Unterhaltung wird zusammen mit ihrer ersten Nachricht in einer gemeinsamen Transaktion erstellt. Die erste Nachricht besitzt `gelesen = false`. Der Aktivitätszeitpunkt wird in derselben Transaktion mit `GREATEST(aktualisiert_am, gesendet_am)` aktualisiert.
- Leere Unterhaltungen sind fachlich nicht zulässig. Die Regel wird durch die Anwendung durchgesetzt; die Datenbank besitzt dafür keinen eigenständigen Constraint.
- Pro Anzeige und Interessent existiert höchstens eine Unterhaltung. Die Unique Constraint und die pessimistische Sperre der Anzeige sichern den Start gegen konkurrierende Anfragen ab.
- Wiederholte Startanfragen für dieselbe aktive Anzeige geben die bestehende Unterhaltung zurück, ohne eine weitere Nachricht zu speichern. Bei `200` wurde der übergebene Text nicht erneut gesendet.
- Eine eigene Anzeige liefert `409 CONFLICT`.
- Geschlossene und gelöschte Anzeigen liefern immer `409 ADVERTISEMENT_CLOSED`, auch wenn bereits eine Unterhaltung existiert. Die Prüfung erfolgt vor der Wiederverwendung.
- Eine nicht vorhandene Anzeige liefert `404 NOT_FOUND`.
- Bestehende Unterhaltungen werden direkt über die Unterhaltungs-Endpunkte geöffnet. Bei geschlossenen oder gelöschten Anzeigen darf der Start-Endpoint nicht verwendet werden.

**Fehler:** `400`, `401`, `403`, `404`, `409`

---

### Eigene Unterhaltungen

`GET /api/unterhaltungen`

**Authentifizierung erforderlich:** Ja

**Erfolg:** `200 OK`

```json
[
  {
    "id": 7,
    "anzeige": {
      "id": 15,
      "titel": "Java-Projekt zum Mitmachen"
    },
    "anderePerson": {
      "id": 5,
      "anzeigename": "Leon"
    },
    "letzteNachricht": {
      "inhalt": "Klingt interessant!",
      "gesendetAm": "2026-09-26T16:10:00"
    },
    "ungeleseneNachrichten": 2
  }
]
```

**Geschäftsregeln:**

- Es werden ausschließlich Unterhaltungen des angemeldeten Benutzers zurückgegeben, unabhängig von seiner Rolle.
- Bestehende Unterhaltungen geschlossener und gelöschter Anzeigen bleiben sichtbar.
- `letzteNachricht` ist niemals `null`. Die letzte Nachricht wird nach `gesendetAm DESC`, danach `id DESC` bestimmt.
- Die Übersicht wird nach dem Zeitpunkt der letzten Nachricht absteigend und anschließend nach der Unterhaltungs-ID absteigend sortiert.
- `ungeleseneNachrichten` zählt ausschließlich ungelesene Nachrichten des anderen Teilnehmers.
- Der Abruf verändert den Lesestatus nicht. Ohne eigene Unterhaltungen wird `[]` zurückgegeben.

**Fehler:** `401`

---

### Unterhaltung anzeigen

`GET /api/unterhaltungen/{id}`

**Authentifizierung erforderlich:** Ja

**Erfolg:** `200 OK` ohne Response-Body.

**Geschäftsregeln:**

- Nur Eigentümer und Interessent der jeweiligen Unterhaltung dürfen diese öffnen.
- Die Benutzer-ID wird ausschließlich aus der Session bestimmt.
- Die Teilnahme an einer anderen Unterhaltung derselben Anzeige berechtigt nicht zum Zugriff.
- Bestehende Unterhaltungen bleiben nach dem Schließen oder Soft Delete einer Anzeige verfügbar.
- Der Abruf verändert weder Nachrichten noch Lesestatus oder Aktivitätszeitpunkt.
- Die Übersicht wird über `GET /api/unterhaltungen` und der Nachrichtenverlauf über einen separaten Endpoint geladen.

**Fehler:** `401 UNAUTHORIZED`, `403 FORBIDDEN`, `404 NOT_FOUND`

---

## 9. Nachrichten

### Nachrichten laden

`GET /api/unterhaltungen/{id}/nachrichten?page=0&size=50`

**Authentifizierung erforderlich:** Ja

Standard:

- `page = 0`
- `size = 50`
- minimale `size = 1`, maximale `size = 100`

**Erfolg:** `200 OK`

```json
{
  "content": [
    {
      "id": 101,
      "absender": {
        "id": 12,
        "anzeigename": "Ali"
      },
      "inhalt": "Hallo, dein Projekt klingt interessant.",
      "gesendetAm": "2026-09-26T16:00:00",
      "gelesen": true
    }
  ],
  "page": 0,
  "size": 50,
  "totalElements": 1,
  "totalPages": 1
}
```

`page`, `size`, `totalElements` und `totalPages` sind Pagination-Metadaten und werden nicht als Nachrichtenspalten gespeichert.

**Geschäftsregeln:**

- Nur Teilnehmer der Unterhaltung dürfen Nachrichten abrufen. Die Benutzer-ID stammt ausschließlich aus der Session.
- `page` beginnt bei 0; `size` liegt zwischen 1 und 100. Ein Offset (`page * size`) oberhalb von 2147483647 wird abgelehnt.
- Seite 0 enthält die neuesten Nachrichten. Weitere Seiten enthalten ältere Nachrichten.
- Die Seitenauswahl erfolgt nach `gesendetAm DESC, id DESC`; innerhalb jeder Seite wird die Reihenfolge umgekehrt (`gesendetAm ASC, id ASC`).
- Nicht vorhandene Seiten liefern eine leere `content`-Liste mit den Pagination-Metadaten.
- Nachrichten geschlossener und gelöschter Anzeigen bleiben für Teilnehmer verfügbar.
- Der Abruf verändert weder den Lesestatus noch den Aktivitätszeitpunkt.

**Fehler:** `400`, `401`, `403`, `404`

---

### Nachricht senden

`POST /api/unterhaltungen/{id}/nachrichten`

**Authentifizierung erforderlich:** Ja

**Request-Body:**

```json
{
  "inhalt": "Hallo, dein Projekt klingt interessant."
}
```

**Erfolg:** `201 Created` ohne Response-Body.

**Geschäftsregeln:**

- Nur Eigentümer und Interessent der konkreten Unterhaltung dürfen Nachrichten senden.
- Der Absender wird ausschließlich aus der Session bestimmt. Ein zusätzliches Client-Feld wie `absenderId` darf die Absenderidentität nicht beeinflussen.
- `inhalt` ist verpflichtend und muss nach dem Trimmen 1–2000 Zeichen enthalten; reine Leerzeichen sind ungültig. Es wird nur Text unterstützt.
- Die Nachricht gehört zu einer bereits vorhandenen Unterhaltung. Dieser Endpoint erstellt keine Unterhaltung.
- Der Versandzeitpunkt wird serverseitig bestimmt; neue Nachrichten besitzen `gelesen = false`.
- Bestehende Unterhaltungen dürfen auch nach Schließen oder Soft Delete der Anzeige fortgesetzt werden.
- Nachricht und Aktivitätszeitpunkt der Unterhaltung werden innerhalb derselben Transaktion gespeichert. Bei einem Fehler wird die gesamte Operation zurückgerollt.
- `unterhaltungen.aktualisiert_am` wird beim Start und beim Versand mit `GREATEST(aktualisiert_am, gesendet_am)` aktualisiert, damit ein älterer Zeitstempel keinen neueren überschreibt.
- Ein erneuter erfolgreicher POST sendet eine weitere Nachricht. Der Versand ist nicht idempotent; automatische Wiederholungen können Duplikate verursachen. Die Wiederverwendung beim Start einer Unterhaltung ist davon getrennt.
- CSRF-Schutz ist für diesen POST erforderlich.

**Fehler:** `400 VALIDATION_ERROR`, `401 UNAUTHORIZED`, `403 FORBIDDEN` (einschließlich fehlendem/ungültigem CSRF-Token), `404 NOT_FOUND`

---

### Als gelesen markieren

`PATCH /api/unterhaltungen/{id}/gelesen`

**Authentifizierung erforderlich:** Ja

**Request-Body:** keiner.

**Erfolg:** `204 No Content` ohne Response-Body.

**Geschäftsregeln:**

- Nur Eigentümer und Interessent der konkreten Unterhaltung dürfen den Lesestatus aktualisieren. Die Identität stammt ausschließlich aus der Session; die ID des anderen Teilnehmers wird serverseitig bestimmt.
- Alle zum Zeitpunkt der UPDATE-Anweisung sichtbaren, noch ungelesenen Nachrichten des anderen Teilnehmers in dieser Unterhaltung werden auf `gelesen = true` gesetzt. Die eigenen Nachrichten und Nachrichten anderer Unterhaltungen bleiben unverändert.
- Die Aktualisierung erfolgt in einer Transaktion und in einer einzigen mengenorientierten UPDATE-Anweisung. Nachrichten werden dafür nicht einzeln geladen.
- Wiederholte Anfragen ohne neue empfangene Nachrichten und Anfragen ohne ungelesene empfangene Nachrichten liefern ebenfalls `204`; die Operation ist idempotent bei unverändertem Nachrichtenbestand.
- Nachrichten, die nach der UPDATE-Anweisung neu gespeichert werden, bleiben zunächst ungelesen. Für den MVP gilt die Markierung der gesamten Unterhaltung, nicht nur der geladenen Seite. Eine exakt an den gesehenen Nachrichten orientierte Lesebestätigung (z. B. mit Nachrichten-ID als Wasserzeichen) ist nicht Bestandteil dieses Vertrags.
- Die Unterhaltungsübersicht zählt die verbleibenden ungelesenen Nachrichten des anderen Teilnehmers; der Absender kann den aktualisierten Lesestatus beim erneuten Abruf der Nachrichten sehen.
- Bestehende Unterhaltungen geschlossener und gelöschter Anzeigen bleiben für Teilnehmer zugänglich.
- Der Versandzeitpunkt, Nachrichteninhalt und `unterhaltungen.aktualisiert_am` bleiben unverändert. GET-Anfragen ändern weiterhin keinen Lesestatus.
- Für den PATCH ist ein gültiger CSRF-Token erforderlich.

**Fehler:** `401 UNAUTHORIZED`, `403 FORBIDDEN` (einschließlich fehlendem/ungültigem CSRF-Token), `404 NOT_FOUND`.

---

## 10. UI-Funktionen ohne Backend im MVP

Die folgenden Elemente der Mockups besitzen im MVP bewusst keinen funktionalen Backend-Endpoint:

* Notification-Bell
* Profilbild-/Kamera-Upload
* Datei-Anhang im Nachrichtenbereich

Das Frontend soll diese Elemente für die erste Version ausblenden oder deaktiviert darstellen. Es darf dafür keine nicht dokumentierten Endpoints erfinden.
