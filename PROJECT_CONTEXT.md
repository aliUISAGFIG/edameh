# Project Context – Edameh

## Aktueller Stand

Stand: 2026-12-09, vor der Abnahme der Lesestatus-Aktualisierung.

- Authentifizierung, Benutzer, Kategorie, Technologie, Anzeige und Profil sind implementiert; eigene Profile sind abrufbar und bearbeitbar, öffentliche Profile sind ohne Anmeldung sichtbar.
- Das Unterhaltungsmodul ist implementiert: atomarer Start mit erster Nachricht, Übersicht und Zugriffskontrolle auf einzelne Unterhaltungen.
- Nachrichtenabruf mit Pagination und Nachrichtenversand mit atomarer Aktualisierung der letzten Aktivität sind implementiert und getestet.
- Flyway-Migrationen V1 bis V7 sind vorhanden. Für die Lesestatus-Aktualisierung ist keine neue Migration erforderlich.
- Backend: 207 Tests, 0 Failures, 0 Errors, 0 Skipped laut den 27 Surefire-XML-Berichten aus `Edameh Projekt(7).zip`. Davon 18 Tests für Nachrichtenabruf, 22 für Nachrichtenversand, 10 für Unterhaltungszugriff, 23 für Unterhaltungsstart und 9 für die Übersicht.
- Frontend: 46 erfolgreiche Tests, ESLint, TypeScript und Production Build für den Start mit erster Nachricht laut Entwicklerbericht; die Pagination-Anpassung wurde ebenfalls als erfolgreich gemeldet (Sollstand 47 Frontend-Tests). Im aktuellen ZIP befindet sich nach dem Mock-GET-Handler für Nachrichten ein zusätzliches Komma (`}),,`), das vor dem Commit zu entfernen und anschließend mit Test, Lint und Build zu prüfen ist. Ein aktueller vollständiger Frontend-Testbericht liegt nicht vor.
- Frontend und Mock API unterstützen bereits den PATCH zum Markieren gelesener Nachrichten. Die echte Frontend-Backend-Integration ist noch nicht bestätigt.
- Aktuelle Aufgabe: `PATCH /api/unterhaltungen/{id}/gelesen` implementieren und testen. Die Änderungen dieses Arbeitsschritts sind noch nicht als umgesetzt oder getestet bestätigt.

Dokumentationsbasis: `Edameh Projekt(7).zip` einschließlich Sourcecode und Surefire-Berichten. Die API-Vertragsdatei heißt im ZIP `docs/design/api-contract .md` (zusätzliches Leerzeichen); beim Ersetzen ist der kanonische Dateiname `api-contract.md` ohne Leerzeichen zu verwenden.

---

## Wichtige Architekturentscheidungen
- Änderungen an bestehenden Anzeigen verwenden PESSIMISTIC_WRITE zur Vermeidung konkurrierender
  Zustandsänderungen.
- Architektur: Modularer Monolith
- Backend: Java + Spring Boot
- Build-System: Maven
- Datenbank: PostgreSQL
- Datenbankmigrationen: Flyway
- Persistenz: Spring Data JPA
- Security: Spring Security
- Authentifizierung: Session-basiert
- API-Stil: REST
- Package-Struktur: Package by Feature
- Lokale Datenbank: Docker Compose
- Integrationstests: MockMvc mit Testcontainers/PostgreSQL 17, `@ActiveProfiles("test")` über `de.edameh.auth.AbstractPostgresIntegrationTest` und `@DynamicPropertySource`; keine Verwendung der Entwicklungsdatenbank für die migrierten Tests

- Neue Unterhaltungen und ihre erste Nachricht werden atomar gespeichert; V7 bereinigt alte leere Unterhaltungen. Die Mindestanzahl von Nachrichten wird auf Service-Ebene durchgesetzt.
- Die Unterhaltungsübersicht verwendet eine SQL-Projektion mit `JOIN LATERAL` und stabiler Sortierung; V6 stellt passende Indizes bereit.
- `UnterhaltungZugriffService` zentralisiert die Autorisierung. `Propagation.MANDATORY` erzwingt eine bestehende Transaktion; `Unterhaltung.istTeilnehmer()` kapselt die Teilnehmerprüfung. Jeder private Nachrichten-Endpoint prüft den Zugriff eigenständig.
- Nachrichtenabruf: `PageRequest`, `EntityGraph(attributePaths = "absender")`, Offset-Pagination, absteigende Seitenauswahl und chronologische Ausgabe innerhalb der Seite.
- Nachrichtenversand: `NachrichtEingabeRequest` wird wiederverwendet; ein atomarer nativer UPDATE mit PostgreSQL `GREATEST` aktualisiert die letzte Aktivität in derselben Transaktion. Der Versand ist nicht idempotent. Der Bulk-UPDATE aktualisiert bereits geladene Entities im Persistence Context nicht automatisch.
- Lesestatus (aktueller Umsetzungsschritt): JPQL-Bulk-UPDATE im `NachrichtRepository` für ungelesene Nachrichten des anderen Teilnehmers, `@Transactional` im `NachrichtService`, Autorisierung über `UnterhaltungZugriffService.ladeUnterhaltungFuerTeilnehmer()`. Keine Nachricht-Entities werden für die Änderung geladen; der partielle Index aus V6 unterstützt den Filter. Der Aktivitätszeitpunkt bleibt unverändert. Keine automatische Cache-Bereinigung notwendig, solange die Operation keine Nachricht-Entities lädt oder danach weiterverwendet.

---
## Umgesetzte Backend-Module und Authentifizierungsfluss (Stand 2026-11-20)

- `de.edameh.auth.controller`: `RegistrierungController` (`POST /api/registrierung`), `AnmeldungController` (`POST /api/anmeldung`), `AbmeldungController` (`POST /api/abmeldung`) und `CsrfController` (`GET /api/csrf`).
- `de.edameh.auth.dto`: `RegistrierungRequest`, `AnmeldungRequest`, `CsrfResponse`; `de.edameh.benutzer.dto.BenutzerResponse` ist das sichere API-Ausgabeformat ohne Passwort/Hash.
- `RegistrierungService.registrierung(...)`: prüft Passwortbestätigung und bestehende E-Mail, kodiert das Passwort mit BCrypt und speichert `Benutzer` sowie ein leeres `Profil` in einer Transaktion.
- `AnmeldungService.anmelden(...)`: sucht den vorhandenen Benutzer über `BenutzerRepository.findByeMailIgnoreCase(...)`, validiert das Passwort per `PasswordEncoder.matches(...)` und liefert einen sicheren Benutzer-DTO; der eigentliche Session-Aufbau erfolgt danach im Controller.
- `SessionAnmeldungService.anmelden(...)`: erstellt/rotiert die Session-ID, setzt `AngemeldeterBenutzer(id)` als Authentifizierungsidentität, speichert den `SecurityContext` über `HttpSessionSecurityContextRepository` und erneuert den CSRF-Token. Wird nach Registrierung und normaler Anmeldung wiederverwendet.
- `SessionAbmeldungService.abmelden(...)`: verwendet `CsrfLogoutHandler` und `SecurityContextLogoutHandler`, um CSRF-Zustand und Login-Session zu beenden. Kein Löschen von `Benutzer` oder `Profil`.
- `BenutzerController` / `BenutzerService`: `GET /api/benutzer/ich` liest die ID aus dem authentifizierten Principal, lädt den Benutzer über `findById(...)` neu aus der Datenbank und gibt `BenutzerResponse` zurück.
- `SecurityConfig`: `SecurityFilterChain`, öffentliche CSRF-/Registrierungs-/Anmeldungsrouten, sonst Authentifizierung erforderlich; CORS für Vite, `csrf.spa()`, Cookie-CSRF-Repository und Session-SecurityContext-Repository. Form-Login und HTTP Basic deaktiviert.
- `PasswordConfig`: stellt `BCryptPasswordEncoder` als `PasswordEncoder`-Bean bereit.
- `GlobalExceptionHandler` / `ApiFehlerResponse`: einheitliche Fehlerdarstellung für ungültige Eingaben (`400`), doppelte E-Mail (`409`), ungültige Zugangsdaten (`401`), Security-/HTTP-Fehler und Datenbankfehler. Bei `DataIntegrityViolationException` werden SQLSTATE und Constraint-Name geprüft; unbekannte Datenbankfehler werden nicht fälschlich als doppelte E-Mail eingestuft.
- `BenutzerRepository` und `ProfilRepository`: Spring Data JPA; die physische Profiltabelle heißt `profile` und das Package ebenfalls `profile`.
- Flyway V3: Unique-Index `uq_benutzer_email_lower` auf `lower(e_mail)`; frühere Flyway-Dateien bleiben unverändert.
- Tests: `RegistrierungIntegrationTest`, `AnmeldungAbmeldungIntegrationTest`, `RegistrierungFehlerIntegrationTest`, `RegistrierungRollbackIntegrationTest`, `BenutzerEmailUniqueIntegrationTest`, `RegistrierungHttpFehlerIntegrationTest`, `TestDatenbankIntegrationTest` sowie `EdamehApplicationTests` (Context-Start). Dazu gehören Session-/CSRF-Lebenszyklus, Login/Logout, fehlerhafte Eingaben, simuliertes Profil-Speicherproblem mit Transaktions-Rollback, echte PostgreSQL-Unique-Verletzung und HTTP-Fehlerzuordnung.
- Testinfrastruktur: `de.edameh.auth.AbstractPostgresIntegrationTest` startet ein PostgreSQL-17-Testcontainer und gibt JDBC-Verbindungsdaten über `@DynamicPropertySource` weiter; `backend/src/test/resources/application-test.properties` aktiviert Flyway und Schema-Validierung. Alle Integrationstests und der Context-Test sollen ausschließlich das Testprofil verwenden. Der Entwickler bestätigt **16/16 erfolgreiche Tests** nach Anpassung des Context-Tests; die letzte hochgeladene ZIP-Kopie zeigt diese letzte lokale Anpassung noch nicht.

---

## Verbindliche Quellen

Für die REST-API ist ausschließlich folgende Datei die Source of Truth:

`docs/design/api-contract.md`

Für fachliche Regeln und Datenmodell gelten zusätzlich:

- `docs/design/domaenenmodell.md`
- `docs/design/datenbankentwurf.md`
- `docs/product/mvp.md`
- `docs/product/user-flows.md`

Für das Frontend gelten:

- `docs/design/frontend-vorgaben.md`
- die vorhandenen Wireframes und Mockups

---

## Wichtige fachliche Entscheidungen

### Anzeigen
Anzeigen unterstützen mehrere Arbeitsweisen gleichzeitig.
Eine Anzeige kann `REMOTE`, `VOR_ORT` und/oder `HYBRID` enthalten.
Die Zuordnung wird über `anzeige_arbeitsweisen` gespeichert.
Das API-Feld für Anzeigen heißt `arbeitsweisen`.
- Anzeigen besitzen genau einen Eigentümer.
- neue Anzeigen erhalten den Status `ACTIVE`.
- Mögliche Statuswerte:
  - `ACTIVE`
  - `CLOSED`
- Eigene Anzeigen werden nicht in der öffentlichen Anzeigenliste angezeigt.
- Eigene Anzeigen werden unter „Meine Anzeigen“ verwaltet.
- Details aktiver, nicht gelöschter Anzeigen sind öffentlich sichtbar.
- Details geschlossener, nicht gelöschter Anzeigen sind nur für den Eigentümer und Benutzer sichtbar, die bereits Teilnehmer einer Unterhaltung zu dieser Anzeige sind.
- Soft-gelöschte Anzeigen liefern bei `GET /api/anzeigen/{id}` für alle Benutzer `404 Not Found`.
- Anzeigen werden im MVP per Soft Delete gelöscht.
- Gelöschte Anzeigen verwenden `geloescht_am`.

### Anzeigentyp

- `UNTERSTUETZUNG_GESUCHT`
- `PROJEKT_GESUCHT`

### Projektstand

- `IDEE_PLANUNG`
- `IN_ENTWICKLUNG`
- `PROTOTYP_VORHANDEN`

### Arbeitsweise

- `REMOTE`
- `VOR_ORT`
- `HYBRID`

### Unterhaltungen

- Eine Unterhaltung gehört zu genau einer Anzeige und besteht aus ihrem Eigentümer und einem Interessenten.
- Pro Anzeige und Interessent darf höchstens eine Unterhaltung existieren (Unique Constraint).
- Der Start-Endpoint `POST /api/anzeigen/{anzeigeId}/unterhaltungen` akzeptiert einen verpflichtenden Nachrichteninhalt. Unterhaltung und erste Nachricht werden in einer Transaktion gespeichert; leere Unterhaltungen sind fachlich unzulässig.
- Der Eigentümer wird aus der Anzeige übernommen; der Interessent stammt aus der Session. Eigene Anzeigen dürfen nicht kontaktiert werden.
- Der Start ist nur für aktive, nicht gelöschte Anzeigen erlaubt; `CLOSED` oder Soft Delete liefert immer `409 ADVERTISEMENT_CLOSED`, auch bei bestehender Unterhaltung.
- Neu: `201 Created`; Wiederverwendung: `200 OK`, ohne zusätzlichen Nachrichtenversand. `PESSIMISTIC_WRITE` auf der Anzeige und die Unique Constraint verhindern doppelte Starts.
- `GET /api/unterhaltungen` liefert nur eigene Unterhaltungen, mit der letzten Nachricht (nie `null`) und Anzahl ungelesener Nachrichten des anderen Teilnehmers. Sortierung nach letzter Nachricht und Unterhaltungs-ID jeweils absteigend.
- `GET /api/unterhaltungen/{id}` prüft die Berechtigung und antwortet bei Erfolg mit `200 OK` ohne Body. Fremde Unterhaltungen liefern `403`, nicht vorhandene `404`.
- Bestehende Unterhaltungen bleiben auch nach Schließen oder Soft Delete der Anzeige zugänglich und werden direkt über die Unterhaltungs-Endpunkte geöffnet.
- Der Abruf verändert weder Nachrichten noch Lesestatus oder Aktivitätszeitpunkt.
- Die Profilstatistik zählt Unterhaltungen über `UnterhaltungRepository`.

### Nachrichten

- Nur Teilnehmer der konkreten Unterhaltung dürfen Nachrichten laden, senden oder den Lesestatus aktualisieren; die Benutzer-ID stammt aus der Session.
- Nachrichten enthalten ausschließlich Text (1–2000 Zeichen nach dem Trimmen), einen Absender, einen serverseitigen Versandzeitpunkt und einen Lesestatus.
- `GET /api/unterhaltungen/{id}/nachrichten`: Standardgröße 50, maximal 100. Seite 0 enthält die neuesten Nachrichten; weitere Seiten ältere Nachrichten. Innerhalb einer Seite ist die Ausgabe chronologisch, bei gleichem Zeitstempel entscheidet die Nachrichten-ID. Ungültige Pagination liefert `400`; außerhalb des Bereichs ist `content` leer.
- Der GET-Endpoint ändert keinen Lesestatus. `PATCH /api/unterhaltungen/{id}/gelesen` (aktueller Umsetzungsschritt) markiert alle noch ungelesenen Nachrichten des anderen Teilnehmers in der Unterhaltung, nicht nur die angezeigte Seite. Erfolg: `204 No Content`, auch wenn keine Zeile zu aktualisieren ist. Eigene Nachrichten, andere Unterhaltungen und Aktivitätszeitpunkt bleiben unverändert. Wiederholte Anfragen sind bei unverändertem Nachrichtenbestand idempotent. Der PATCH erfordert Authentifizierung und CSRF; bestehende Unterhaltungen inaktiver Anzeigen bleiben zugänglich.
- `POST /api/unterhaltungen/{id}/nachrichten`: `201 Created` ohne Body, `inhalt` verpflichtend, Absender aus der Session, `gelesen = false`, Zugriff auch bei geschlossener oder gelöschter Anzeige. Kein Anlegen neuer Unterhaltungen.
- Versand und Aktualisierung von `unterhaltungen.aktualisiert_am` erfolgen atomar. `GREATEST` verhindert rückläufige Aktivitätszeitpunkte. Auch beim Start mit erster Nachricht wird die Aktivitätszeit entsprechend aktualisiert.
- Jede erfolgreiche reguläre Send-Anfrage speichert eine Nachricht. Idempotency Keys sind nicht Teil dieses Schrittes.

### Anzeigename und Profilbearbeitung
- Der Anzeigename darf über `PUT /api/profile/ich` als `anzeigename` bearbeitet werden.
- Die Validierung bleibt bei 3–50 Zeichen.
- Der Anzeigename wird weiterhin in `benutzer.anzeigename` gespeichert, nicht in `profile`.
- Ein Profil unterstützt maximal eine bevorzugte Arbeitsweise.
- Anzeigen unterstützen weiterhin mehrere Arbeitsweisen.
- Das API-Feld des Profils heißt arbeitsweise.
- Die Profilstatistik wird dynamisch berechnet.
- Das Mitgliedsdatum stammt aus benutzer. erstellt_am.
- Aktive Anzeigen werden ohne Soft Deletes gezählt.
- Die Anzahl der Unterhaltungen wird über
  das UnterhaltungRepository berechnet.
- PUT (/api/profile/ich) ist implementiert.
- Benutzer und Profil werden atomar innerhalb einer
  gemeinsamen Transaktion aktualisiert.
- Profiländerungen verwenden PESSIMISTIC_WRITE.
- Profile unterstützen maximal 20 Technologien.
- Eine leere Technologieliste ist zulässig.
- Unbekannte und doppelte Technologie-IDs werden abgelehnt.
- Leere optionale Texte werden zu null normalisiert.
- Profillinks sind auf HTTP und HTTPS beschränkt.
- GET /api/profile/{benutzerId} ist implementiert.
- Öffentliche Profile sind ohne Anmeldung abrufbar.
- Persönliche Statistiken und sensible Benutzerdaten
  werden nicht öffentlich ausgegeben.
- Nur der numerische GET-Profilpfad ist öffentlich.
- GET und PUT (/api/profile/ich) bleiben geschützt.
- Fehlende Profile führen zu 404 Not Found.

### Technologien

- Technologien werden zentral gespeichert.
- Anzeigen und Profile können mehrere Technologien besitzen.
- Technologien werden nicht als Freitext gespeichert.

---

## Nicht Teil des MVP

- Microservices
- WebSocket
- Echtzeit-Chat
- Datei-Upload im Chat
- Gruppenchat
- Notification-System
- Profilbild-Upload
- Redis
- Kafka
- Elasticsearch
- Kubernetes
- KI-Matching
- Bezahlsystem

---

## Aktueller Arbeitsschritt

Das Nachrichtenmodul wird mit der Lesestatus-Aktualisierung vervollständigt.

Bereits implementiert und durch die Testberichte bestätigt:

- `POST /api/anzeigen/{anzeigeId}/unterhaltungen`
- `GET /api/unterhaltungen`
- `GET /api/unterhaltungen/{id}`
- `GET /api/unterhaltungen/{id}/nachrichten`
- `POST /api/unterhaltungen/{id}/nachrichten`

Aktuell umzusetzen: `PATCH /api/unterhaltungen/{id}/gelesen`.

- `NachrichtRepository.markiereAlsGelesen(...)`: gezielter JPQL-Bulk-UPDATE nach Unterhaltungs-ID, ID des anderen Teilnehmers und ungelesenem Zustand.
- `NachrichtService.nachrichtenAlsGelesenMarkieren(...)`: Transaktion, zentrale Teilnehmerprüfung, Ermittlung des anderen Teilnehmers anhand der Session und UPDATE.
- `NachrichtController`: gemeinsamer Basispfad `/api/unterhaltungen/{unterhaltungId:[0-9]+}`, GET und POST unter `/nachrichten`, PATCH unter `/gelesen`; bestehende öffentliche URLs bleiben unverändert.
- Integrationstests für beide Rollen, Isolation, idempotente Wiederholung, Gäste, veraltete Session, CSRF, fehlende Unterhaltung, manipulierte Benutzer-ID, inaktive Anzeigen und später neu gesendete Nachrichten.
- Mock API und Client enthalten die Lesestatus-Operation bereits. Zusätzliches Komma im Mock-Handler korrigieren; Frontend-Test, Lint und Build erneut ausführen.
- Teststatus für diesen Schritt: ausstehend; nach Erfolg die tatsächliche Testanzahl und den Umsetzungsschritt bestätigen.

## Nächster Schritt

1. Lesestatus-Aktualisierung fertigstellen und alle Tests ausführen.
2. Backend Review und Security Review: sämtliche MVP-Endpunkte, Berechtigungen, Validierung, Fehlerbehandlung, Transaktionen, Datenintegrität, Testabdeckung und Produktionskonfiguration prüfen.
3. Frontend mit dem echten Backend verbinden und die Ende-zu-Ende-Flows testen.
4. Laden älterer Nachrichten in der UI ergänzen und Lesestatus-Synchronisation prüfen.
5. MVP vorbereiten.

## Offene Entscheidungen

- Leere Unterhaltungen sind nicht mehr zulässig. Die Regel ist auf Anwendungsebene umgesetzt; ältere direkt per SQL erzeugte Testfixtures sollen beim abschließenden Review angepasst werden.
- Reihenfolge der Nachrichtenseiten ist festgelegt. Die UI für ältere Seiten fehlt noch; Cursor-Pagination bleibt eine spätere Option (Offset-Pagination kann bei neuen Nachrichten Seiten verschieben).
- Die reguläre Send-Anfrage ist nicht idempotent; keine automatische Wiederholung ohne gesondertes Konzept zur Deduplizierung.
- Echte Frontend-Backend-Integration und Lesestatus-Synchronisation sind offen. Der PATCH markiert im MVP die ganze Unterhaltung, einschließlich nicht geladener Seiten und eventuell zwischen GET und PATCH eingegangener Nachrichten. Ein Lesewasserzeichen für tatsächlich gesehene Nachrichten bleibt eine spätere Erweiterung. Die UI soll beim Integrationsreview auch neu eingehende ungelesene Nachrichten und die Invalidierung des Nachrichtencaches zuverlässig behandeln.
- Vor Veröffentlichung: BCrypt-Eingabegrenze (72 Bytes), Rate Limiting, Produktions-/Cookie-/CORS-Konfiguration und Geheimnisverwaltung überprüfen.
- Andere fachliche Dokumente (`domaenenmodell.md`, `datenbankentwurf.md`, `frontend-vorgaben.md`, `user-flows.md`) auf Übereinstimmung mit der Regel „Unterhaltung mit erster Nachricht“ prüfen; in diesem Aktualisierungsschritt wurden nur API Contract und Project Context bearbeitet.

---

## Änderungsprotokoll

### 2026-12-09 – Nachrichtenversand abgenommen; Lesestatus als nächster Schritt

- Nachrichtenversand einschließlich atomarer Aktivitätsaktualisierung beim Start und beim regulären Versand implementiert; 22 Sendetests erfolgreich.
- Alle 207 Backend-Tests laut Surefire-Berichten im ZIP (7) erfolgreich; kein eigener erneuter Testlauf durch die Dokumentationsaktualisierung.
- Vertrag für PATCH `/api/unterhaltungen/{id}/gelesen` präzisiert: transaktionaler Bulk-UPDATE nur für ungelesene Fremdnachrichten, 204 auch ohne Änderungen, keine Änderung der letzten Aktivität, CSRF und Teilnehmerprüfung.
- Umsetzungs- und Teststatus des PATCH noch offen; danach Backend- und Security-Review.
- Zusätzliches Komma im Mock-Handler entdeckt; lokale Frontend-Korrektur und erneuter Test/Build erforderlich. API-Vertragsdatei ohne versehentliches Leerzeichen im Dateinamen bereitgestellt.

### 2026-12-08 – Nachrichten laden und nächster Schritt Nachrichtenversand (historischer Stand)

- Paginierten Nachrichtenabruf einschließlich Zugriffskontrolle, DTOs und `EntityGraph` umgesetzt; Mock API angepasst. Erfolgreicher Testlauf vom Entwickler bestätigt.
- Neuer Vertrag für `POST /api/unterhaltungen/{id}/nachrichten`: 201 ohne Body, Absender aus Session, ungelesene Nachricht, atomare Aktualisierung der Aktivitätszeit.
- Versandimplementierung und Tests sind noch abzunehmen. Nächster fachlicher Endpoint danach: PATCH `/api/unterhaltungen/{id}/gelesen`.
- API Contract und Project Context auf Basis des letzten ZIP und der bestätigten Folgeschritte abgeglichen; veraltete Beispiele und fehlerhafte Markdown-Escapes im API Contract bereinigt.

### 2026-12-07 – Zugriffskontrolle für Unterhaltungen

- `GET /api/unterhaltungen/{id}`, `UnterhaltungZugriffService`, `Propagation.MANDATORY` und Domain-Methode `istTeilnehmer()` umgesetzt.
- Zugriff nur für die zwei Teilnehmer; bestehende Unterhaltungen inaktiver Anzeigen bleiben verfügbar. Erfolgreiche Tests vom Entwickler bestätigt.

### 2026-12-06 – Unterhaltungen mit erster Nachricht und Übersicht

- Atomarer Start mit erster Nachricht statt leerer Unterhaltung; Nachricht-Entity und Repository, V6-Indizes, V7-Bereinigung und nicht-nullbare letzte Nachricht.
- Übersicht mit letzter Nachricht, stabiler Sortierung und Anzahl ungelesener Fremdnachrichten.
- 157 Backend-Tests im ZIP erfolgreich; Frontend/Mock angepasst, 46 Frontend-Tests, Lint, TypeScript und Build laut Entwickler erfolgreich.

### 2026-11-20 – Spring Boot 4.1.2, Auth-Fehlerfälle und isolierte Testdatenbank
### 2026-11-30 – eigenes Profil

- Anzeigenmodul einschließlich Soft Delete abgeschlossen.
- Profil-Entity um die vorgesehenen Profilfelder erweitert.
- ManyToMany-Beziehung zu Technologien implementiert.
- GET /api/profile/ich implementiert.
- Profilstatistik dynamisch berechnet.
- Session-basierte Zugriffskontrolle sichergestellt.
- API-Vertrag für arbeitsweise vereinheitlicht.
- Integrationstests erfolgreich ausgeführt.
- Nächster Schritt: PUT /api/profile/ich.
- Spring Boot auf `4.1.2` aktualisiert; Java 25 und Maven bleiben unverändert.
- Registrierung, Anmeldung, Abmeldung, Session-/CSRF-Lebenszyklus und einheitliche Fehlerantworten weiter abgesichert.
- Migration V3 (`uq_benutzer_email_lower` auf `lower(benutzer.e_mail)`) vorhanden; reale Unique-Constraint-Verletzung und gezielte Zuordnung zu HTTP `409 EMAIL_ALREADY_EXISTS` in Tests berücksichtigt.
- Rollback nach simuliertem Fehler bei der Profilanlage geprüft. Der echte HTTP-Fehlerpfad wird zusätzlich mit MockMvc und simulierter Service-Exception abgedeckt; dies ist **kein** echter konkurrierender Registrierungstest.
- Testcontainers PostgreSQL 17 als isolierte Datenbank unter Profil `test` eingerichtet; `AbstractPostgresIntegrationTest`, `@DynamicPropertySource` und `application-test.properties` werden verwendet. Der Context-Test wurde nach Entwicklerangabe ebenfalls auf die Testdatenbank umgestellt.
- Laut Entwickler letzter gesamter Maven-Testlauf: **16 Tests erfolgreich, 0 Fehler**. Keine erneute Ausführung durch die Dokumentationsaktualisierung.
- Bekannter ausstehender Schritt: parallele Registrierungsanfragen unter echter Datenbankkonkurrenz testen. Frontend nutzt noch MSW; keine bestätigte React-Backend-Integration.

### 2026-11-17 – Benutzerregistrierung, Session/CSRF und erster Integrationstest-Stand dokumentiert
`auth`/`benutzer`/`profile`-Klassen und ihre tatsächlichen Verantwortlichkeiten aus dem bereitgestellten ZIP dokumentiert; bestehende Architektur, Migrationen und API-Contract nicht geändert.
`POST /api/registrierung`, `GET /api/csrf`, `GET /api/benutzer/ich`, automatische Anmeldung nach Registrierung, Session-Speicherung, CSRF/CORS, BCrypt und globale Fehlerbehandlung als implementierter Stand eingetragen.
Vorhandene MockMvc-Tests: erfolgreicher Registrierungs-/Sessionfluss, `401` ohne Session, `403` ohne CSRF; der Entwickler meldet nach Korrekturen erfolgreiche Testläufe. Die älteren ZIP-Dateien enthalten die zwei jüngsten Code-Korrekturen noch nicht.
Nächste Arbeiten: `POST /api/anmeldung`, `POST /api/abmeldung`, Fehler-/Sicherheits-/Rollback-Tests und isolierte Testdatenbank (Testcontainers). Keine neue Migration und keine automatische Git-Änderung durch diese Dokumentationsaktualisierung.

### 2026-09-30 – kontrollierte Frontend-Designüberarbeitung
Vorhandene Komponenten und Architektur erhalten; Start und Anzeigenliste gezielter gewichtet, Navigation und mobile Aktionen lesbarer gestaltet, wiederholte dekorative Flächen reduziert.
Gemeinsame Design-Tokens, Feldkontraste, Fehler-/Hinweiszuordnung und Dialogfokus verbessert. Kurze CSS-Übergänge ergänzen das vorhandene Motion-Setup mit Reduced-Motion-Unterstützung.
Kontakt-/Verwaltungsaktionen erscheinen mobil vor langen Anzeigentexten. Postfach und Verlauf scrollen getrennt; explizites Aktualisieren lädt auch die Nachrichten des geöffneten Gesprächs.
API-Vertrag, API-Client, DTOs, MSW, Validierung, Backend und Migrationen unverändert. Keine neue Projekt-Dependency. Bereits vorhandene Backend-Arbeitsdateien nicht bearbeitet.
Prüfung: ESLint erfolgreich, TypeScript strict erfolgreich, 40/40 Tests erfolgreich, Produktionsbuild erfolgreich, Diff ohne Whitespace-Fehler.
Visuelle Desktop-/Mobile-Abnahme ist offen: Browserzugriff auf die lokale Vorschau wurde abgelehnt. Nächster Designschritt ist die Browserprüfung beider Themes und der dokumentierten Größen. Details: `docs/design/frontend-review.md`.
Bei der Prüfung fiel die vorhandene Abweichung `arbeitsweise` im eigenen Profil gegenüber `arbeitsweisen` im API-Vertrag auf. Keine Shape-Änderung im Designauftrag; vor Backend-Anbindung separat abstimmen. Der nächste fachliche Backend-Schritt bleibt Benutzer/Registrierung.
### 2026-09-29 – Frontend mit Mock-API
Feature-orientierte React-SPA unter `frontend/` erstellt, einschließlich Anzeigen, Authentifizierung, Profilen und bestehenden Unterhaltungen.
MSW-Daten und Demo-Sitzungen bleiben im Arbeitsspeicher; keine Authentifizierungstoken in localStorage. Backend, Docker und Migrationen unverändert.
Zentraler API-Client, Formularvalidierung, Query-Caching und Verhaltenstests eingerichtet. Abweichende ältere Wireframe-Funktionen außerhalb des MVP nicht übernommen.
API-Vertrag unverändert; offene Gesprächsdetails auf Benutzerwunsch zurückgestellt. Nächster fachlicher Schritt bleibt Java-Backend: Benutzer und Registrierung.
### 2026-09-28 – Lokale PostgreSQL-Verbindung
- Authentifizierungsfehler auf einen Portkonflikt mit dem laufenden Windows-PostgreSQL 18 zurückgeführt; Compose-Port auf `5433:5432` und lokale Spring-URL entsprechend angepasst.
- TCP-Anmeldung von Windows und einem temporären PostgreSQL-Client-Container über den Host-Port erfolgreich gegen PostgreSQL 17.11 geprüft.
- Start mit Profil `local` inklusive Hikari, Flyway und JPA erfolgreich; `Started EdamehApplication` bestätigt und Anwendung anschließend gestoppt. Flyway hat seine History-Tabelle angelegt; fachliche Migrationen sind noch nicht vorhanden.
- `mvnw test`: ein Test, ein Fehler wegen fehlender DataSource-Konfiguration im Default-Profil. Keine Test-Workarounds, Dependency-Änderungen oder Passwortänderungen vorgenommen.
### 2026-09-27 – Fachliche Präzisierungen
- Zugriff auf Anzeigendetails nach Status, Soft Delete und Unterhaltungsteilnahme festgelegt.
- Start-Endpoint auf aktive, nicht gelöschte Anzeigen begrenzt; bei geschlossenen oder gelöschten Anzeigen immer `409 Conflict`, auch bei bestehender Unterhaltung.
- Direkter Zugriff auf bestehende Unterhaltungen über die Unterhaltungs-Endpunkte dokumentiert.
- Bearbeitung des Anzeigenamens über den Profil-Endpoint bei unveränderter Speicherung in `benutzer` und Validierung von 3 bis 50 Zeichen festgelegt.
- API-Vertrag, Domänenmodell, User Flows, Datenbankentwurf und Frontend-Vorgaben abgeglichen. Die Backend-Implementierung hat weiterhin nicht begonnen.
### 2026-11-19 – Authentifizierung und E-Mail-Eindeutigkeit

- Registrierung mit automatischer Anmeldung, Anmeldung bestehender Benutzer und Abmeldung über HTTP-Session implementiert.
- Session-, Cookie- und CSRF-Verhalten durch Integrationstests geprüft.
- Fehlerfälle für doppelte E-Mail-Adressen, ungültige Eingaben und falsche Passwörter getestet.
- Transaktionales Rollback bei simuliertem Fehler während der Profilspeicherung erfolgreich getestet.
- Alle 12 Backend-Tests erfolgreich ausgeführt.
- Flyway-Migration V3 ergänzt: eindeutiger Index auf `lower(benutzer.e_mail)` zur Durchsetzung der E-Mail-Eindeutigkeit unabhängig von Groß-/Kleinschreibung.
- Nächster Schritt: Datenbankseitige Unique-Constraint-Verletzungen gezielt behandeln und als `409 Conflict` zurückgeben; anschließend Integrationstests mit echter PostgreSQL-Constraint-Verletzung.
- 
### 2026-12-04 – Unterhaltung starten

- Unterhaltung-Entity und Repository implementiert.
- Start-Endpoint für Unterhaltungen erstellt.
- Wiederverwendung bestehender Unterhaltungen umgesetzt.
- Dynamische HTTP-Statuscodes 200 und 201 implementiert.
- Pessimistische Sperre für den Startvorgang verwendet.
- Geschlossene und gelöschte Anzeigen ausgeschlossen.
- Doppelte Unterhaltungen durch Unique Constraint verhindert.
- Native Queries aus ProfilRepository und AnzeigeRepository
  durch Methoden im UnterhaltungRepository ersetzt.
- Parallele Startanfragen und Datenbank-Constraints getestet.
- Integrationstests erfolgreich ausgeführt.
- Nächster Schritt: GET /api/unterhaltungen.

### Initialer Stand

- MVP definiert
- User Flows definiert
- Domänenmodell definiert
- Datenbankentwurf definiert
- API Contract definiert
- Frontend-Vorgaben definiert
- Backend-Architektur vorbereitet

### Backend-Fortschritt – 22.11.2026

- Die Module `Kategorie` und `Technologie` sind implementiert.
- `GET /api/kategorien` liefert die Kategorien öffentlich.
- `GET /api/technologien` unterstützt eine optionale Suche.
- Flyway V4 und V5 stellen die initialen Katalogdaten bereit.
- Das Modul `Anzeige` enthält Entity, Enums, Repository, Service und Controller.
- `POST /api/anzeigen` erstellt Anzeigen für den angemeldeten Benutzer.
- Der Eigentümer wird ausschließlich anhand der Session bestimmt.
- Anzeigen unterstützen mehrere Arbeitsweisen und Technologien.
- Die Erstellung validiert Pflichtfelder, Kategorie, Technologien und Standort.
- JPA- und HTTP-Integrationstests laufen mit PostgreSQL/Testcontainers.
- erfolgreichen vollständigen Testlauf bestätigt.
- Offen: zusätzliche Validierungs- und Sicherheitstests, Anzeigenliste,
  Detailansicht, Bearbeitung und Schließen von Anzeigen.

### Backend-Fortschritt – 25.11.2026

- Öffentliche Anzeigenliste implementiert.
- Paginierung und stabile Sortierung implementiert.
- Dynamische Filterung mit JPA Specifications implementiert.
- Kombinierte Filter und AND-Technologiefilter getestet.
- Geschlossene und weich gelöschte Anzeigen werden ausgeschlossen.
- Eigene Anzeigen werden in der öffentlichen Liste ausgeblendet.
- Einheitliche Fehlerbehandlung für ungültige Request-Parameter.
- Alle Integrationstests erfolgreich ausgeführt.

### Damaliger nächster Schritt (historisch)

- GET /api/anzeigen/{id}
- Detailansicht einer Anzeige
- Zugriffsregeln und Integrationstests
