package de.kj.games.spiel;

import de.kj.games.json.Json;

import java.util.List;

import de.kj.games.spiel.Nation.Schiff;
import de.kj.games.spiel.Spielfeld.Aufstellungsoption;
import de.kj.games.spiel.Spielfeld.Feldzustand;
import de.kj.games.spiel.Spielfeld.Schiffsposition;

/**
 * Formatiert die bereits gefilterte Spielansicht als JSON für die Browser-API.
 */
public final class SpielzustandJson
{
    private SpielzustandJson()
    {
    }

    /**
     * Enthält die Angaben, die der Browser in beiden Spielphasen erhält.
     */
    public record Stammdaten(String id, String schwierigkeitsgrad, String spielmodus, String spielername,
                             String gegnername,
                             Long restzeitMillis)
    {
        private String toJson()
        {
            return """
                    "id":"%s","difficulty":"%s","mode":"%s","playerName":%s,"opponentName":%s
                    """.formatted(id, schwierigkeitsgrad, spielmodus, Json.inAnfuehrungszeichen(spielername), Json.inAnfuehrungszeichen(gegnername))
                    .stripTrailing();
        }
    }

    /**
     * Enthält das eigene Spielfeld und die Platzierungsoptionen für die Aufstellungsphase.
     */
    public record Aufstellung(String nation, List<Feldzustand> eigenesSpielfeld, boolean bereit,
                              List<Aufstellungsoption> schiffe,
                              List<Schiffsposition> eigeneFlotte)
    {
    }

    /**
     * Enthält die sichtbaren Spielfelder, den Zug, die Schussstatistik und gegebenenfalls das Ergebnis.
     */
    public record Gefecht(String nation, List<Feldzustand> eigenesSpielfeld, List<Feldzustand> gegnerischesSpielfeld,
                          String amZug, String sieger, boolean beendet,
                          long zugnummer, int schuesse, int treffer, int gegnerischeSchuesse, int gegnerischeTreffer,
                          List<Schiffsposition> eigeneFlotte, List<Schiffsposition> versenkteSchiffe,
                          List<Schiffsposition> aufgedeckteSchiffe,
                          String siegerLaendercode, int unbekannteSchiffe, long computerWartezeitMillis,
                          Schussansicht letzterSchuss,
                          List<Wiedergabeansicht> wiedergabeTreffer)
    {
    }

    /**
     * Beschreibt den letzten Schuss aus Sicht des Spielers, gegebenenfalls mit verborgenem Zielfeld.
     */
    public record Schussansicht(long nummer, String schuetze, Integer feld, String ergebnis, Schiff schiff)
    {
        private String toJson()
        {
            return "{\"number\":%d,\"shooter\":\"%s\",\"cell\":%s,\"result\":\"%s\",\"ship\":%s}"
                    .formatted(nummer, schuetze, feld, ergebnis, schiff == null ? "null" : schiff.toJson());
        }
    }

    /**
     * Beschreibt einen Treffer für die Wiedergabe aus Sicht des Spielers.
     */
    public record Wiedergabeansicht(boolean eigenesFeld, int feld, long zeitMillis, boolean versenkt)
    {
        private String toJson()
        {
            return "{\"own\":%s,\"cell\":%d,\"timeMillis\":%d,\"sunk\":%s}"
                    .formatted(eigenesFeld, feld, zeitMillis, versenkt);
        }
    }

    /**
     * Serialisiert die Aufstellung mit der eigenen Flotte und den wählbaren Nationen.
     *
     * @param stammdaten allgemeine Daten der Partie
     * @param ansicht sichtbare Daten der Aufstellungsphase
     */
    public static String aufstellung(Stammdaten stammdaten, Aufstellung ansicht)
    {
        return """
                {%s,"phase":"SETUP","nation":"%s","own":"%s","placed":%d,"ready":%s,
                 "remainingMillis":%s,"ships":[%s],"ownFleet":[%s],"nations":[%s]}
                """.formatted(stammdaten.toJson(), ansicht.nation(), felderAlsZeichenkette(ansicht.eigenesSpielfeld()), ansicht.eigeneFlotte()
                        .size(), ansicht.bereit(),
                stammdaten.restzeitMillis(), Json.elementeToJson(ansicht.schiffe(), SpielzustandJson::aufstellungsoptionToJson),
                Json.elementeToJson(ansicht.eigeneFlotte(), SpielzustandJson::schiffspositionToJson), Nation.nationenToJson());
    }

    /**
     * Serialisiert die sichtbare Gefechtsansicht mit optionalem Ergebnis und Wiedergabedaten.
     *
     * @param stammdaten allgemeine Daten der Partie
     * @param ansicht sichtbare Daten des Gefechts
     */
    public static String gefecht(Stammdaten stammdaten, Gefecht ansicht)
    {
        return """
                {%s,"phase":"PLAY","nation":"%s","own":"%s","target":"%s","turn":"%s","winner":%s,"finished":%s,
                 "remainingMillis":%s,"turnNumber":%d,"shots":%d,"hits":%d,"opponentShots":%d,"opponentHits":%d,
                 "ownFleet":[%s],"sunk":[%s],"revealed":[%s],"winnerCountryCode":%s,"unknown":%d,
                 "computerWaitMillis":%d,"lastShot":%s,"replayHits":[%s]}
                """.formatted(stammdaten.toJson(), ansicht.nation(), felderAlsZeichenkette(ansicht.eigenesSpielfeld()), felderAlsZeichenkette(ansicht.gegnerischesSpielfeld()), ansicht.amZug(),
                textOderNull(ansicht.sieger()), ansicht.beendet(), stammdaten.restzeitMillis(), ansicht.zugnummer(),
                ansicht.schuesse(), ansicht.treffer(), ansicht.gegnerischeSchuesse(), ansicht.gegnerischeTreffer(),
                Json.elementeToJson(ansicht.eigeneFlotte(), SpielzustandJson::schiffspositionToJson),
                Json.elementeToJson(ansicht.versenkteSchiffe(), SpielzustandJson::schiffspositionToJson),
                Json.elementeToJson(ansicht.aufgedeckteSchiffe(), SpielzustandJson::schiffspositionToJson),
                textOderNull(ansicht.siegerLaendercode()), ansicht.unbekannteSchiffe(),
                ansicht.computerWartezeitMillis(), ansicht.letzterSchuss() == null ? "null" : ansicht.letzterSchuss()
                        .toJson(),
                Json.elementeToJson(ansicht.wiedergabeTreffer(), Wiedergabeansicht::toJson));
    }

    /**
     * Kodiert sichtbare Feldzustände für die kompakte Spielfelddarstellung der Browser-API.
     */
    private static String felderAlsZeichenkette(List<Feldzustand> felder)
    {
        StringBuilder darstellung = new StringBuilder(felder.size());
        for (Feldzustand feld : felder)
        {
            darstellung.append(feld.getChar());
        }
        return darstellung.toString();
    }

    private static String schiffspositionToJson(Schiffsposition schiff)
    {
        Schiffsplatzierung platzierung = schiff.platzierung();
        return "{\"type\":%s,\"start\":%d,\"direction\":\"%s\"}"
                .formatted(schiff.typ().toJson(), platzierung.startfeld(), platzierung.ausrichtung());
    }

    private static String aufstellungsoptionToJson(Aufstellungsoption schiff)
    {
        return """
                {"type":%s,"placed":%s,"horizontal":"%s","vertical":"%s"}
                """.formatted(schiff.typ().toJson(), schiff.platziert(), schiff.horizontal(), schiff.vertikal())
                .stripTrailing();
    }

    private static String textOderNull(String wert)
    {
        return wert == null ? "null" : Json.inAnfuehrungszeichen(wert);
    }

}
