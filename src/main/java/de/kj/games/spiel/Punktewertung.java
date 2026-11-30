package de.kj.games.spiel;

import java.util.List;

/**
 * Berechnet die Punkte einer Spielseite aus Sieg, Flottenzustand und Zielgenauigkeit.
 * AI generated
 */
final class Punktewertung
{
    private Punktewertung() {}

    /**
     * Bewertet eine abgeschlossene Partie und wendet den Schwierigkeitsfaktor an.
     *
     * @param daten Schusszahlen, Sieg und Schwierigkeitsgrad
     * @param eigeneFlotte Zustand der eigenen Schiffe
     * @param gegnerischeFlotte Zustand der gegnerischen Schiffe
     */
    static int berechne(Daten daten, List<Schiffszustand> eigeneFlotte, List<Schiffszustand> gegnerischeFlotte)
    {
        if (daten.schuesse() == 0) return 0;
        double punkte = (daten.sieg() ? 180 : 0) + eigeneFlotte(eigeneFlotte)
                + gegnerischeFlotte(gegnerischeFlotte) + 220.0 * daten.treffer() / daten.schuesse();
        return (int) Math.round(punkte * daten.stufe().punktefaktor());
    }

    private static double eigeneFlotte(List<Schiffszustand> flotte)
    {
        if (flotte.isEmpty()) return 0;
        int felder = flotte.stream().mapToInt(Schiffszustand::laenge).sum();
        int treffer = flotte.stream().mapToInt(Schiffszustand::treffer).sum();
        long schwimmend = flotte.stream().filter(schiff -> schiff.treffer() < schiff.laenge()).count();
        return 187.5 * (felder - treffer) / felder + 112.5 * schwimmend / flotte.size();
    }

    private static double gegnerischeFlotte(List<Schiffszustand> flotte)
    {
        if (flotte.isEmpty()) return 0;
        double anteil = flotte.stream()
                .mapToDouble(schiff -> schiff.treffer() == schiff.laenge()
                        ? 1 : 0.75 * schiff.treffer() / schiff.laenge())
                .sum();
        return 300 * anteil / flotte.size();
    }

    /**
     * Schussstatistik und Ergebnis einer Spielseite.
     *
     * @param schuesse Anzahl abgegebener Schüsse
     * @param treffer Anzahl neuer Schiffstreffer
     * @param sieg ob die Spielseite gewonnen hat
     * @param stufe Schwierigkeitsgrad der Partie
     *
     * AI generated
     */
    record Daten(int schuesse, int treffer, boolean sieg, Schwierigkeitsgrad stufe) {}

    /**
     * Länge und Anzahl getroffener Felder eines Schiffs.
     *
     * @param laenge Anzahl der Schiffsfelder
     * @param treffer Anzahl getroffener Schiffsfelder
     *
     * AI generated
     */
    record Schiffszustand(int laenge, int treffer) {}
}
