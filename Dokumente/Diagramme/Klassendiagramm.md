# Klassendiagramm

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
            +spielerschuss(spielseite, feld, zugnummer, zeitpunkt) boolean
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
    SpielApiHandler --> Spieleinladungen
    SpielApiHandler --> Spiel
    Spieleinladungen --> Schwierigkeitsgrad
    Spieleinladungen --> Json

    Spiel --> Spielfeld
    Spiel --> Zugsteuerung
    Spiel --> ComputerZielsuche
    Spiel --> Nation
    Spiel --> Schwierigkeitsgrad
    Spiel --> SpielzustandJson

    Spielfeld --> Schiffsplatzierung
    Spielfeld --> Nation
    ComputerZielsuche --> Schiffsplatzierung
    ComputerZielsuche --> Schiffsbestand
    ComputerZielsuche --> Feldmenge
    ComputerZielsuche --> WasserschussHistorie
    ComputerZielsuche --> Schwierigkeitsgrad
    WasserschussHistorie --> Feldmenge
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