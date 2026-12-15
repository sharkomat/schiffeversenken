# Schiffeversenken – Softwareplanung

Schiffeversenken läuft lokal und im [App-Portal](https://www.kjunker.de/Apps/?action=app&ordner=schiffeversenken). Die folgenden Stufen beschreiben den abgeglichenen Umsetzungsstand von Einzelspiel, Mehrspieler und Bestenliste. Die noch offenen Punkte der Planung stehen am Ende.

## Grundlagen

- [Anzeige.md](Anzeige.md) beschreibt die Startseite, die Schiffsplatzierung und die Spielansicht. Die eingebundenen Skizzen dienen als Vorlage für Layout und Beschriftungen.
- [Spielverlauf.md](Spielverlauf.md) beschreibt Platzierung, Schüsse, Zugwechsel, Zeitlimits, Schwierigkeitsstufen und Spielanfragen. Für den geprüften PHP-Stand gelten die Werte in den Stufen 3, 4 und 9 dieser Planung.
- [Schiffstypen.md](Schiffstypen.md) liefert die Flotten für sieben Nationen. Alle verwenden die Längen **5, 4, 3, 3 und 2**. Für die Platzierungsregeln zählen die belegten Felder.
- Die **35 Bildquellen.md** unter [Schiffsbilder](Schiffsbilder/) dokumentieren Fotos, Quellen und Lizenzangaben zu den Schiffsklassen. Die verwendeten SVGs liegen in [php/schiffsbilder/](../php/schiffsbilder/), die verwendeten Sounds in [php/sounds/](../php/sounds/). Für ein Foto, das später in der Spieloberfläche erscheint, werden Quelle und Lizenz aus der zugehörigen Datei übernommen.

## Lokal starten und testen

Vor dem Start die [Hinweise zu Norton](../AGENTS.md) beachten. PHP- und HTTP-Tests sind derzeit ausgesetzt.

1. PHP 8.4 mit PDO und `pdo_sqlite` für die lokale Ausführung oder `pdo_mysql` für MariaDB verwenden. Die Datenbank in der privaten Konfiguration ausdrücklich auswählen.
2. Im Projektordner `php php/datenbank.php migrieren` und `php php/paket.php` ausführen. Die PowerShell-Befehle für die private Konfiguration stehen in der [README](../README.md#lokal-starten).
3. Mit `php -S 127.0.0.1:8080 -t target/php-site php/router.php` starten. Alternativ die IntelliJ-Konfiguration **Schiffeversenken PHP** verwenden, wenn das Webpaket und die lokale Konfiguration wie beschrieben eingerichtet sind. Das Spiel ist unter [localhost:8080](http://127.0.0.1:8080/) erreichbar.

| Testbefehl | Prüft |
| --- | --- |
| `php tests/php/spielregeln.php` | PHP-Regeln für Platzierung, Beschuss, Fristen, Gedächtnis, Computerziele und Punkte |
| `php tests/php/partiezugang.php` | Bindung der Spielseite an die laufende Partie |
| `node --test tests/php/mehrprozess.test.cjs` | PHP-API über mehrere Prozesse, parallele Beitritte und Schüsse, Wiederanlauf, Unterpfad sowie Rangliste |
| `node --test "tests/js/*.test.cjs"` | Browserlogik für Spielstart und Abspann |

Im Browser werden Platzierung per Ziehen, Zwei-Spieler-Ablauf, Grafiken, Ton und Abspann zusätzlich geprüft.

## Stufe 1 · Erste spielbare Browserfassung

1. **Ansicht.** Die Browseroberfläche zeigt das anklickbare 10 × 10-Zielraster, das gleich große eigene Raster darunter und die Protokolltafel mit Schuss- und Trefferzählern. Der PHP-Server liefert die Oberfläche und den für den Spieler sichtbaren Spielstand per HTTP aus.
2. **Partie.** „Gegen Computer spielen“ öffnet die Aufstellung. Der Spieler startet mit **Deutschland** als Vorwahl und kann die Nation ändern. Der Computer erhält eine zufällige Nation und löst seine Flotte beim Gefechtsstart aus. Der Spieler kann seine Flotte selbst setzen oder auslosen. Jedes Schiff liegt waagerecht oder senkrecht vollständig im Raster. Berührungen sind nur bei parallelen Schiffen in benachbarten Zeilen oder Spalten erlaubt.
3. **Grundregeln.** Ein Treffer erlaubt einen weiteren Schuss. Wasser wechselt den Zug. Für beide Seiten werden abgegebene Schüsse und erstmals getroffene Schiffsfelder gezählt. Treffer erscheinen als Flammen, sichtbare Wasserschüsse als hellblaue Punkte. Versenkte Schiffe und das Spielende werden angezeigt. PHP speichert den Zustand in der konfigurierten Datenbank. Die Sichtbarkeit der Schussmarkierungen richtet sich nach Stufe 4.

**Abnahme:** Eine Partie lässt sich im Browser starten, bis zum Sieg oder zur Niederlage spielen und neu starten. Beide Seiten starten mit gültigen Flotten. Ein erneuter Schuss auf ein getroffenes Schiffsfeld erhöht den Zähler für abgegebene Schüsse um eins. Die Trefferzahl und der Schiffsschaden bleiben gleich.

## Stufe 2 · Startfenster und eigene Schiffe platzieren

1. Startfenster mit Kontonamen aus dem Portal oder lokalem Namensfeld und „Gegen Computer spielen“ ergänzen.
2. Auf der Platzierungsseite links die Nation und die verfügbaren Schiffe mit Typ, Länge und einer Vorschau aus den [SVGs der Anwendung](../php/schiffsbilder/) anzeigen. Die Grafik wird nach Schiffstyp zugeordnet. Rechts steht das große eigene Raster. Die Platzierung ist durch Schiffsauswahl und Klick aufs Raster möglich. Eine Schaltfläche wechselt zwischen waagerechter und senkrechter Ausrichtung.
3. Drag-and-drop aus der Schiffsliste verwenden. Beim Ziehen hebt die Vorschau die vorgesehenen Felder hervor. Nach dem Ablegen zeigt das Raster das Schiff mit seiner tatsächlichen Position und Ausrichtung. Beide Bedienwege prüfen dieselben Regeln für Rastergrenzen, Überlappung und Berührungen wie die automatische Platzierung in Stufe 1.
4. „Platzierung abschließen“ startet im Einzelspiel die Partie mit der fertig platzierten Flotte. Im Mehrspielerbetrieb bestätigt die Schaltfläche die eigene Aufstellung. Das Gefecht startet, sobald beide bereit sind oder die Aufstellungsfrist abläuft.

**Abnahme:** Die gewählte Nation bestimmt die angebotenen Schiffe mit ihren SVG-Vorschauen. Der Spieler kann ein Schiff aus der Liste aufs Raster ziehen und seine Flotte anschließend im eigenen Raster wiederfinden. Ungültige Platzierungen verändern das Spielfeld nicht.

## Stufe 3 · Countdown und Rückmeldung

- **60 Sekunden Platzierung im Mehrspielermodus.** Bei Ablauf startet die Partie mit den gültig platzierten Schiffen. Eine leere Flotte verliert sofort. Sind beide Flotten leer, endet die Partie unentschieden. Im Einzelspiel schließt der Spieler seine Aufstellung ohne Countdown ab.
- **Zufällige Platzierung.** „Flotte zufällig setzen“ erzeugt eine vollständige Aufstellung für die gewählte Nation. „Fehlende Schiffe ergänzen“ wird bei einer teilweise gesetzten Flotte angeboten und behält bereits platzierte Schiffe bei. Für beide Optionen gelten dieselben Regeln wie beim manuellen Setzen.
- **12 Sekunden pro Schuss im Mehrspielermodus.** Ohne gültigen Schuss wechselt der Zug. Der Computer wartet vor dem ersten Schuss seines Zuges **1,1 Sekunden**.
- **Sofortige Rückmeldung pro Schuss.** Das Ergebnis wird direkt im Raster markiert, soweit es für den Spieler sichtbar ist. Ein Ton von rund **einer bis zwei Sekunden** unterscheidet Wasser und Schiffstreffer. Beim Versenken ertönt eines von sieben zufällig ausgewählten SOS-Signalen von etwa **drei bis vier Sekunden**. Bei sichtbaren gegnerischen Schüssen pulsiert zusätzlich der Rahmen des Feldes im eigenen Raster. Bei einem Treffer bleibt dieselbe Seite am Zug. Der Computer wartet auch vor jedem Folgeschuss **1,1 Sekunden**, gerechnet ab seinem letzten Treffer.
- Countdown in der Platzierungsansicht links und während der Partie im eigenen Rahmen über der Protokolltafel anzeigen. Der Rahmen zeigt durchgehend an, wer am Zug ist.

**Abnahme:** Beide Zufallsoptionen erzeugen eine vollständige, gültige Aufstellung, sofern die vorhandenen Schiffe genug Platz lassen. Beim Ergänzen bleiben bereits platzierte Schiffe auf ihren Feldern. Im Mehrspielermodus löst ein verspäteter Klick keinen Schuss aus. Nach einem Treffer kann ein Mensch sofort erneut schießen und hat in der Mehrspielerpartie wieder 12 Sekunden. Der Computer kann seinen ersten Schuss und jeden Folgeschuss nach jeweils 1,1 Sekunden abgeben. Das Ergebnis erscheint sofort und der Zugstatus bleibt sichtbar.

## Stufe 4 · Schwierigkeitsstufen

Die Auswahl **Sehr leicht**, **Leicht**, **Mittel** und **Schwer** erscheint im Startfenster. Standard ist **Leicht**. Die Stufe steuert die Schussmarkierungen und die Zielwahl des Computers. Die Treffer- und Versenkungsregeln bleiben für alle Stufen gleich.

| Stufe | Zielraster des Spielers | Wassergedächtnis des Computers | Zielwahl des Computers |
| --- | --- | --- | --- |
| **Sehr leicht** | 30 garantierte Wasserfelder, 60 % Rate bei 40 bekannten Feldern | 12 garantierte Wasserfelder, 90 % Rate bei 17 bekannten Feldern | Schachbrett, Nachbarn und Trefferlinien. 20 % absichtliche Wasserschüsse bei freier Suche. |
| **Leicht** | 25 garantierte Wasserfelder, 60 % Rate bei 35 bekannten Feldern | 15 garantierte Wasserfelder, 73 % Rate bei 20 bekannten Feldern | Schachbrett, Nachbarn und Trefferlinien. 16 % absichtliche Wasserschüsse bei freier Suche. |
| **Mittel** | 21 garantierte Wasserfelder, 60 % Rate bei 31 bekannten Feldern | 15 garantierte Wasserfelder, 57 % Rate bei 20 bekannten Feldern | Schachbrett, Nachbarn und Trefferlinien. 8 % absichtliche Wasserschüsse bei freier Suche. |
| **Schwer** | 17 garantierte Wasserfelder, 60 % Rate bei 27 bekannten Feldern | 15 garantierte Wasserfelder, 55 % Rate bei 20 bekannten Feldern | Bewertung möglicher Schiffslagen. 4 % absichtliche Wasserschüsse bei freier Suche. |

Schiffstreffer bleiben im Zielraster und im Computergedächtnis dauerhaft bekannt. Die Vergesslichkeitsrate für Wasser steigt linear mit der Anzahl bekannter Wasserfelder oberhalb der garantierten Anzahl. Bei einem neu hinzukommenden Wasserfeld wählt das Spiel frühere Felder zufällig und ohne Wiederholung aus und prüft jedes mit höchstens 80 % Wahrscheinlichkeit. Eine Rate von 113 % verteilt sich so auf zwei Felder mit 80 % und 33 %. Treffer und Wiederholungen auf bekannten Wasserfeldern lösen diese Prüfung nicht aus.

Für einen erzwungenen Wasserschuss wählt das Spiel ein tatsächliches Wasserfeld, das der Computer für unbeschossen hält. Die freie Suche beginnt, sobald keine Treffer an noch schwimmenden Schiffen offen sind. Wenn kein geeignetes Wasserfeld verfügbar ist, greift die normale Zielwahl. Der Wasserschuss zählt zum Gedächtnis und beendet den Zug. Die [genaue Zielwahl je Stufe](Spielverlauf.md#schwierigkeitsstufen) steht im Spielverlauf.

**Pulsierende Rückmeldung im eigenen Raster.** Ist der aktuelle gegnerische Schuss sichtbar, pulsiert der Rahmen des betroffenen Feldes. Bleibt die Position verborgen, pulsiert stattdessen der Außenrahmen des gesamten eigenen Rasters. Die Rückmeldung zeigt dann nur die Art des Ergebnisses. Für beide Rahmen gelten die [bestehenden Farben und die Dauer](Anzeige.md#eigenes-raster). Rund drei Sekunden lang wechselt die Farbe bei Wasser von Hellblau zu Dunkelblau und bei einem Schiffstreffer von Hellgelb zu Dunkelorange. Die Partie läuft während des Pulsierens weiter.

**Abnahme:** Dieselbe Schussfolge erzeugt in allen Stufen dieselben Trefferzahlen. Der PHP-Regeltest prüft ausgewählte Fälle des Wassergedächtnisses und die Trefferverfolgung auf allen vier Stufen. Die Wahrscheinlichkeiten für absichtliche Wasserschüsse sind in [Spielregeln.php](../php/app/Spielregeln.php) festgelegt. Im Browser pulsiert bei Wasserschüssen bis zu zwei Schritte von einem eigenen Schiffsfeld entfernt das jeweilige Feld blau, bei weiter entfernten Wasserschüssen der Außenrahmen. Bei einem Schiffstreffer pulsiert das betroffene Feld ab dem ersten Treffer gelb-orange.

## Stufe 5 · SVG-Grafiken in der Partie

1. Die digitale Anzeige rechts oben mit zwei umrahmten Flottenbereichen ausstatten. Eigene Schiffe erscheinen dort mit den bereits zugeordneten SVGs gleich ausgerichtet untereinander. Rote Markierungen zeigen die nach der Schwierigkeitsstufe sichtbaren Treffer an den betreffenden Schiffsabschnitten.
2. Beim Versenken erscheint das gegnerische Schiff mit seiner SVG-Grafik an der tatsächlichen Position und Ausrichtung im Zielraster. Die Flottenübersicht zeigt dazu Grafik, Typ, Länge und Status. Von der übrigen gegnerischen Flotte erscheint nur die Anzahl.
3. Die SVG-Darstellung auf dem eigenen Raster anhand der tatsächlichen Schiffsposition und Ausrichtung ergänzen.

**Abnahme:** Die gleiche Position ergibt mit schwarzen Feldern oder mit SVG dieselben belegten Koordinaten. Eine ausgeblendete Trefferinformation lässt sich auch in der Flottenübersicht nicht ablesen.

## Stufe 6 · Spielanfragen erstellen und anzeigen

Der PHP-Server speichert offene Anfragen in der Datenbank. Die Startseite bietet „Spielanfrage erstellen“ und zeigt Name, Schwierigkeitsstufe und laufende Wartezeit im Format **MM:SS**. Nach **drei Minuten** ist eine Einladung abgelaufen. Der Server filtert sie aus der Liste und lehnt einen Beitritt ab. Der Wartungsbefehl aus Stufe 9 löscht abgelaufene Einladungen aus der Datenbank.

**Abnahme:** Eine Anfrage aus Fenster A erscheint in Fenster B mit derselben Schwierigkeitsstufe. Nach Ablauf der Wartezeit verschwindet sie aus beiden Fenstern.

## Stufe 7 · Beitreten und gegen einen Menschen spielen

„Beitreten“ übernimmt die Stufe der Anfrage. Der Server vergibt die Anfrage in einer Transaktion an genau einen Gegner, entfernt sie aus der Liste und startet für beide Spieler sofort die Platzierung. Gastgeber und Gast haben getrennte Sitzungstokens für dieselbe Partie. Der PHP-Server entscheidet über Platzierungen, gültige Schüsse, Zugwechsel, Zeitlimits und Spielende. Er liefert jedem Browser nur seinen sichtbaren Ausschnitt des Spielstands. Die Zugnummer schützt vor verspäteten und doppelten Schussanfragen.

**Abnahme:** Zwei getrennte Browserfenster spielen eine Partie vollständig. Ein drittes Fenster kann einer angenommenen oder abgelaufenen Anfrage nicht mehr beitreten. Während der Partie erhält jede Seite nur die für sie sichtbaren gegnerischen Felder und Schüsse. Der Mehrprozess-Test prüft parallele Beitritte und Schüsse sowie getrennte Sicht und Sitzungstokens.

## Stufe 8 · Score berechnen und Bestenliste anzeigen

1. **Wertung.** Die [Punkteformel](Spielverlauf.md#punktewertung-und-bestenliste) berücksichtigt Sieg, Zustand beider Flotten und Zielgenauigkeit. PHP übernimmt die Formel der Java-Referenz mit den Faktoren 70 %, 80 %, 90 % und 100 %. Ohne abgegebenen Schuss beträgt der Ausgangswert 0 Punkte.
   Bei regulärem Ende und einseitiger Inaktivität kostet jeder eigene verpasste Schuss nach der Rundung
   10 Punkte. Negative Ergebnisse sind möglich. Ein beidseitiger Inaktivitätsabbruch bleibt ohne Wertung.
2. **Ergebnisse.** Der Abspann zeigt die Punkte beider Seiten. In der gemeinsamen Bestenliste erscheinen menschliche Spieler aus Einzel- und Mehrspielerpartien aller Schwierigkeitsstufen. Im Portal zählt der Bestwert pro Kontokennung, lokal pro exakt geschriebenem Namen. Bei Gleichstand des bisherigen Bestwerts bleibt der bisherige Eintrag erhalten. Bei gleich hohen Punkten verschiedener Namen steht der frühere Bestwerteintrag zuerst.
3. **Anzeige.** Die Startseite zeigt bei vorhandenen Ergebnissen eine Tabelle mit Platz, Name, Schwierigkeitsstufe, Punkten und Datum. Diese Anzeige entspricht der Java-Referenz. Die ursprünglich geplante aufklappbare Top 30 mit sichtbarem Platz 1 und gespielter Nation ist noch offen.

**Abnahme:** Die PHP-Regeltests prüfen die Formel anhand vorgegebener Partieergebnisse. Der Mehrprozess-Test prüft die sortierte Rangliste sowie getrennte Einträge für unterschiedlich geschriebene Namen.

## Stufe 9 · Bestenliste dauerhaft speichern und laden

Der PHP-Server speichert Partien, Sitzungstokens, Einladungen und Bestenliste in der konfigurierten Datenbank. Das IONOS-Hosting verwendet MariaDB. Lokal ist SQLite möglich. Beide Wege haben ein [Migrationsschema](../php/migration/).

Eine beendete Partie wird außer bei beidseitigem Inaktivitätsabbruch innerhalb derselben Datenbanktransaktion einmalig für ihre menschlichen Spieler gewertet. Ein Ranglisteneintrag speichert den Namen, die Schwierigkeitsstufe, den Bestwert und das Datum. Der Browser lädt die Rangliste über die Spiel-API. Partien laufen nach sieben Tagen ohne Aktivität oder sieben Tage nach Spielende ab. `php php/datenbank.php bereinigen` entfernt diese Partien und abgelaufene Einladungen. Die Bestwerte bleiben gespeichert.

**Abnahme:** Nach einem Serverneustart sind die gespeicherten Ergebnisse wieder sichtbar. Gleichzeitige Abschlüsse gehen vollständig in die Wertung ein. Ein erneut übertragenes Ergebnis führt zu keinem doppelten Eintrag.

## App-Portal und Mehrspielerbetrieb

Das Spiel läuft unter `/Apps/schiffeversenken/` mit MariaDB. Das Portal bettet es in einen iframe ein.
Die Datenbank hält den gemeinsamen Zustand einer Mehrspielerpartie für beide Browser vor.
Das Fortsetzen über die Startseite bleibt Computerpartien vorbehalten.
Für Zeitüberschreitungen gelten die [Inaktivitätsregeln](Spielverlauf.md#inaktivität-im-mehrspielermodus).

## Offene Entscheidungen und Prüfungen

- Entscheiden, ob die geplante aufklappbare Top 30 mit eingeblendetem Platz 1 und Nation die aktuelle Ranglistentabelle ersetzen soll.
- Die [Zugriffsprüfung](../README.md#betrieb-im-app-portal) während einer laufenden Partie online prüfen.
  Nach Entzug der Freigabe soll eine laufende Partie zu Ende gespielt werden können.
  Ein erneuter Start muss gesperrt sein.
