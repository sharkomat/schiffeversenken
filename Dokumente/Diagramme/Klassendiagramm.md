# Klassendiagramm der früheren Java-Fassung

Dieses Diagramm dokumentiert die Java-Referenz. Die aktuelle PHP-Struktur und die Portalprüfung
sind in der [README](../../README.md) und der [Softwareplanung](../Softwareplanung.md) beschrieben.

Das Diagramm zeigt die wichtigsten Verbindungen zwischen den Klassen. Pfeile zeigen von der verwendenden Klasse auf die verwendete Klasse. Attribute, Konstruktoren, innere Klassen und automatisch erzeugte Record-Methoden sind ausgelassen; aufgeführt sind ausdrücklich deklarierte öffentliche Methoden.

```mermaid
classDiagram
    direction LR

    namespace server {
        class Spielserver {
            +main(args) void
        }
        class SpielApiHandler {
            +handle(anfrage) void
        }
        class WebRessourcenHandler {
            +handle(anfrage) void
        }
        class Spieleinladungen
    }

    namespace spiel {
        class Spiel {
            +istMehrspieler() boolean
            +waehleNation(spielseite, nation) boolean
            +platziereSchiff(spielseite, schiffsindex, feld, ausrichtung) boolean
            +entferneSchiff(spielseite, schiffsindex) boolean
            +stelleZufaelligAuf(spielseite, alleErsetzen) boolean
            +starte(spielseite, zeitpunkt) boolean
            +verarbeiteFristen(zeitpunkt) void
            +spielerschuss(spielseite, feld, erwarteteZugnummer, zeitpunkt) boolean
            +computerschuss(zeitpunkt) boolean
            +computerWartezeitMillis(zeitpunkt) long
            +spielzustand(id, spielseite, zeitpunkt) String
        }
        class Spielfeld
        class Zugsteuerung
        class Schiffsplatzierung {
            <<record>>
        }
        class Schiffsbestand
        class Feldmenge
        class Nation {
            <<enumeration>>
            +nationenToJson() String
        }
        class Schwierigkeitsgrad {
            <<enumeration>>
        }
        class SpielzustandJson {
            +aufstellung(stammdaten, ansicht) String
            +gefecht(stammdaten, ansicht) String
        }
        class Ausrichtung {
            <<enumeration>>
        }
        class ComputerZielsuche
        class WasserschussHistorie
    }

    namespace json {
        class Json {
            +inAnfuehrungszeichen(text) String
            +elementeToJson(elemente, toJson) String
        }
    }

    Spielserver --> SpielApiHandler
    Spielserver --> WebRessourcenHandler
    SpielApiHandler --> Spiel
    SpielApiHandler --> Nation
    SpielApiHandler --> Schwierigkeitsgrad
    SpielApiHandler --> Ausrichtungeinladungen
    SpielApiHandler --> Spiel
    SpielApiHandler --> Nation
    SpielApiHandler --> Schwierigkeitsgrad
    SpielApiHandler --> Ausrichtung
    Spieleinladungen --> Schwierigkeitsgrad
    Spieleinladungen --> Json

    Spiel --> Spielfeld
    Spiel --> Zugsteuerung
    Spiel --> ComputerZielsuche
    Spiel --> Nation
    Spiel --> Schwierigkeitsgrad
    Spiel --> SpielzustandJson
    Spiel --> Ausrichtung
    Spiel --> Schiffsplatzierung
    Spiel --> WasserschussHistorie
    Zugsteuerung --> Spiel

    Spielfeld --> Schiffsplatzierung
    Spielfeld --> Nation
    Spielfeld --> Ausrichtung
    ComputerZielsuche --> Schiffsplatzierung
    ComputerZielsuche --> Schiffsbestand
    ComputerZielsuche --> Feldmenge
    ComputerZielsuche --> WasserschussHistorie
    ComputerZielsuche --> Schwierigkeitsgrad
    ComputerZielsuche --> Spielfeld
    ComputerZielsuche --> Ausrichtung
    WasserschussHistorie --> Feldmenge
    Feldmenge --> Spielfeld
    Schiffsplatzierung --> Spielfeld
    Schiffsplatzierung --> Ausrichtung
    Ausrichtung --> Spielfeld
    Schiffsplatzierung --> Feldmenge

    SpielzustandJson --> Json
    SpielzustandJson --> Spielfeld
    SpielzustandJson --> Schiffsplatzierung
    SpielzustandJson --> Nation
    Nation --> Json
```