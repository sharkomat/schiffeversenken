# Schiffeversenken mit PHP

Der Spielserver läuft mit PHP 8.4 (64 Bit) und PDO. Für MariaDB 11.8 wird `pdo_mysql` benötigt, für die lokale SQLite-Datei `pdo_sqlite`. Java 21 und Maven werden für die JUnit-Tests benötigt. Die Java-Implementierung dient als Verhaltensreferenz.

## Lokal starten

Die folgenden Befehle in PowerShell im Projektverzeichnis ausführen. `php -v` und `php -m` zeigen die verwendete PHP-Version und die geladenen Erweiterungen.

```powershell
New-Item -ItemType Directory -Force private | Out-Null
Copy-Item php/konfiguration.example.php private/schiffeversenken.php
$env:SCHIFFE_KONFIG = (Resolve-Path private/schiffeversenken.php).Path
php php/datenbank.php migrieren
php php/paket.php
php -S 127.0.0.1:8080 -t target/php-site php/router.php
```

Das Spiel ist unter [127.0.0.1:8080](http://127.0.0.1:8080/) erreichbar. Die Vorlage wählt ausdrücklich SQLite. In einer bestehenden Konfiguration für einen Unterpfad `basispfad` beispielsweise auf `/Apps/schiffeversenken` setzen und [127.0.0.1:8080/Apps/schiffeversenken/](http://127.0.0.1:8080/Apps/schiffeversenken/) öffnen. Nach Änderungen an Browserdateien oder PHP-Code das Paket erneut erzeugen.

Die verwendeten Spielgeräusche liegen in `php/sounds/`, die SOS-Töne dort im Unterordner `sos/`. Der Paketbau übernimmt sie nach `target/php-site/sounds/`. Der lokale Ausschnitt aus `php/sounds/abspann/win-music.mp3` wird im Paket zu `sounds/result-win.mp3`. Git ignoriert die Quell-MP3. Ohne sie bleibt der PHP-Siegesabspann stumm.

Die verwendeten Schiffsbilder liegen in `php/schiffsbilder/`. Der Paketbau übernimmt sie nach `target/php-site/ships/`.

Für MariaDB eine eigene leere Datenbank für das Spiel anlegen, in der privaten Konfiguration den `mysql:`-DSN mit `charset=utf8mb4`, den Datenbankbenutzer und das Kennwort hinterlegen und `php php/datenbank.php migrieren` ausführen. Alternativ [mariadb.sql](php/migration/mariadb.sql) über die Datenbankverwaltung importieren. Die App verwendet ausschließlich die konfigurierte Datenbank. Einzelspielerpartien, Einladungen und beide Mehrspielersitzungen bleiben über PHP-Prozessneustarts erhalten.

Lobbyabfragen laufen alle 2 Sekunden, Mehrspielerabfragen während der Partie alle 600 ms. Die Bestenliste aktualisiert sich beim Öffnen des Startbildschirms und danach alle 15 Sekunden. Die Spielregeln verwenden weiterhin 60 Sekunden für die Aufstellung, 12 Sekunden pro Zug, 1100 ms Computerpause und drei Minuten Gültigkeit für Einladungen. Abgelaufene Einladungen sind sofort unsichtbar. Partien sind nach sieben Tagen ohne Aktivität beziehungsweise sieben Tage nach Spielende abgelaufen. `php php/datenbank.php bereinigen` löscht diese Partien und Einladungen, zum Beispiel täglich per Cron. Die Bestenliste bleibt erhalten.

## HTTP-Vertrag

Die Pfade beginnen relativ zur Anwendung mit `api/`. Spielanfragen verwenden das Sitzungstoken im Header `X-Game-Id`. Antworten sind JSON in UTF-8 mit `Cache-Control: no-store`. Aufstellungs- und Gefechtsfelder sind in [Spielansicht.php](php/app/Spielansicht.php) definiert.

| Methode und Pfad | Inhalt oder Ergebnis |
| --- | --- |
| `POST /api/setup` | Schwierigkeitskennung, optional Zeilenumbruch und Name. Erstellt eine Einzelpartie. |
| `GET /api/game`, `POST /api/game` | Ruft die Sicht der Sitzung ab oder schließt deren Aufstellung ab. |
| `POST /api/nation` | Kennung aus der Nationenauswahl. |
| `POST /api/placement`, `DELETE /api/placement` | Platzierung als Schiffsindex, Startfeld und Richtung, beim Entfernen nur der Index. |
| `POST /api/placement/random` | `ALL` oder `REMAINING`. |
| `POST /api/shot`, `POST /api/computer` | Zielfeld, im Mehrspielermodus gefolgt von der Zugnummer. Der Computerschuss benötigt keinen Inhalt. |
| `GET /api/requests`, `POST /api/requests` | Offene Einladungen abrufen oder mit Schwierigkeit, Zeilenumbruch und Name erstellen. |
| `GET /api/requests/status` | `WAITING`, `EXPIRED` oder Spielzustand. |
| `POST /api/requests/{uuid}/join` | Gastname. Der Beitritt liefert das Gast-Token im Feld `id`. |
| `GET /api/leaderboard` | `entries` mit Name, Schwierigkeit, Punktestand und Datum. |

Erstellung und Beitritt liefern `201`, andere erfolgreiche Anfragen `200`. Ungültige Eingaben liefern `400`, fehlende Partien oder unbekannte Aktionen `404`, und abgelehnte Spielaktionen oder Beitritte `409`. Für andere Methoden auf `/api/requests` liefert die API `405` mit `Allow: GET, POST`.

## Tests

```powershell
java -version
mvn test
$env:PHP_SPIEL_TEST = (Get-Command php).Source
mvn test
php src/test/php/spielregeln.php
node --test src/test/php/mehrprozess.test.cjs
node --test src/test/js/*.test.cjs
```

Mit `PHP_SPIEL_TEST` starten die 14 JUnit-HTTP-Tests PHP mit jeweils eigener SQLite-Datei und Testuhr unter dem vollständigen Unterpfad. Die übrigen JUnit-Tests prüfen die Java-Referenz. Der Mehrprozess-Test prüft parallele Anfragen und Wiederanläufe mit einer gemeinsamen Datenbank. Für einen Durchlauf mit MariaDB kann `SCHIFFE_TEST_DB_KONFIG` auf eine private Konfigurationsdatei mit `dsn`, `user` und `password` für eine **eigene leere Testdatenbank** gesetzt werden. Der Test legt darin Tabellen an und führt die Bereinigung aus.

Als Ausgangsstand wurde am 14.12.2026 ein sauberer Arbeitsbaum auf `main` (`85ed4bb`) geprüft. Unter Temurin 21.0.13.1 waren alle 34 JUnit-Tests erfolgreich. Die zwei Browsermodultests scheiterten zunächst an einem fehlenden Punktestand-Element im Test-DOM und am alten erwarteten Startaufruf. Beide Fixtures decken jetzt den aktuellen Browserstand ab.

## Paket für P08.3

`php php/paket.php` stellt in `target/php-site/` HTML, CSS, JS, die verwendeten SVG- und Audiodateien, den PHP-Einstieg `index.php` und dessen `server/`-Ordner zusammen. Beim späteren Deployment den Inhalt einschließlich beider `.htaccess`-Dateien nach `/Apps/schiffeversenken/` übertragen. Apache benötigt die PHP-Ausführung und Rewrite-Regeln für `api/`. `server/.htaccess` sperrt direkte HTTP-Zugriffe auf Anwendungsdateien.

Die Zugangsdaten der eigenen MariaDB in `/Apps/private/schiffeversenken.php` im bereits HTTP-gesperrten Verzeichnis hinterlegen. Dort `basispfad` auf `/Apps/schiffeversenken` setzen. Der bestehende Apache-Zugangsschutz von `/Apps/` gilt für den Online-Zwischenstand. Migration, Tests, lokale Datenbanken und Zugangsdaten liegen außerhalb des Webpakets.
