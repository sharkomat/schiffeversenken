# Schiffe versenken

## PHP-Zugriff und Sitzung

- Jede direkt erreichbare PHP-Seite und jede API-Aktion muss vor Ausgabe, Zugriff auf Spieldaten
  oder Änderungen die aktuelle Sitzung und Berechtigung serverseitig prüfen. Auch ein direkter
  Aufruf muss geschützt sein. Eine Kachel, der iframe, ein Name oder ein Spieltoken allein genügen nie.
- [spiel.php](php/public/spiel.php) ruft `portalSpieler()` auf. Die API läuft ausschließlich über
  [index.php](php/public/index.php) und `portalZugang()` aus [portal.php](php/app/portal.php).
  Neue Aktionen standardmäßig vollständig mit `app_zugriff_erfordern('schiffeversenken')` prüfen.
  Keine alternativen PHP- oder HTML-Einstiege ohne denselben Schutz veröffentlichen.
- Bei laufenden Partien muss die serverseitige App-Sitzung den Seitennachweis `X-Spielseite`
  und `X-Game-Id` an dieselbe bestätigte Teilnahme binden. Die Spieldatenbank prüft die Kennung.
  Die Ausnahme gilt nur für die in `laufendePartie()` aufgeführten Aktionen. Lobby, Neustart,
  Beitritt und Fortsetzen prüfen die Freigabe erneut. Das Ende der Partie hebt die Bindung auf.
- Interne Module und HTML-Vorlage bleiben unter `server/` per Webserver gesperrt.
  Der lokale Entwicklungsrouter gehört nicht ins Webpaket. Keine Freigabe bei Prüfungsfehlern.
- Direkte Aufrufe ohne Sitzung (401), ohne Freigabe (403), mit Freigabe und bei Prüffehlern (503)
  berücksichtigen. Keine fremden Daten oder Änderungen bei Ablehnung. Auch die alte `index.html` prüfen.
- Wegen der Norton-Meldungen auf Kais Rechner vorerst keine PHP- oder HTTP-Tests einschließlich
  Syntaxprüfungen und indirekter PHP-Starts über Node ausführen. Die reinen JS-Tests sind unabhängig.

## Zusammenarbeit

Starte den Chat mit einem Witz, aber maximal zwei am Tag
- Beschreibe bei Vorschlägen die betroffenen Codestellen und ihren Zusammenhang; biete stets direkte Links zur Klasse und zur betroffenen Methode an.
- Setze eindeutige, einfache Umbenennungen direkt um; frage bei mehreren sinnvollen Übersetzungen oder wenn Englisch vorzuziehen wäre.
- Wenn Kai nach Links fragt, zusätzlich den relativen Dateipfad und Suchbegriffe für Klasse und Methode als Klartext nennen, da Links in seiner Oberfläche möglicherweise nicht sichtbar sind.
- Stelle nach Umsetzung den nächsten unklaren Kandidaten mit einer einzelnen Entscheidungsfrage vor.
- Gib bei betroffenen Klassen und Methoden neben Dateipfad und Suchbegriff auch die aktuelle Zeilennummer an.
