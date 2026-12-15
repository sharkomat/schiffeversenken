# Handoff

## Stand
- Das Spiel ist unter `/Apps/schiffeversenken/` in das Portal eingebunden. Der Apache-Testlogin ist entfernt.
- Direkte Aufrufe ohne Zugriff sind gesperrt. Die [README](README.md) dokumentiert die bestätigten Tests.
- Änderungen an PHP-Einstiegen müssen die [Sitzungsprüfung](AGENTS.md) beibehalten.

## Offen
- Zugriffsfehler der API liefern Text trotz JSON-Inhaltstyp. PHP- und HTTP-Tests sind wegen Norton ausgesetzt.
- Gesamt-Testabdeckung ist nicht gemessen.
- Spielstaerken bei weiteren Flotten sind nicht untersucht. Zuletzt gewann
  Leicht 56,8 % gegen Sehr leicht bei 4000 Partien mit einer festen Flotte.

## Naechster Schritt
- Entzug einer Freigabe während einer laufenden Partie prüfen. Die bestehende Partie darf enden,
  ein erneuter Spielstart muss gesperrt sein.
