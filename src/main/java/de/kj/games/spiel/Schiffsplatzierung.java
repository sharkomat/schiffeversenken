package de.kj.games.spiel;

import java.util.List;

import static de.kj.games.spiel.Spielfeld.GROESSE;

/**
 * Beschreibt die Position eines Schiffs über Startfeld, Ausrichtung und Länge. Dieselben Platzierungsregeln
 * gelten beim Aufstellen und bei der Zielsuche des Computers.
 */
public record Schiffsplatzierung(int startfeld, Ausrichtung ausrichtung, int laenge)
{
    /**
     *
     * @param versatz Abstand vom Startfeld entlang des Schiffes
     */
    int feld(int versatz)
    {
        return startfeld + versatz * ausrichtung.schrittweite;
    }

    /**
     * Liefert die Felder, die das Schiff an dieser Platzierung belegt.
     */
    Feldmenge belegteFelder()
    {
        Feldmenge felder = new Feldmenge();
        for (int versatz = 0; versatz < laenge; versatz++) felder.fuegeHinzu(feld(versatz));
        return felder;
    }

    /**
     * Prüft, ob das Startfeld gültig ist und das Schiff in seiner Ausrichtung vollständig auf das Spielfeld
     * passt.
     */
    boolean passtAufSpielfeld()
    {
        int versatz = ausrichtung == Ausrichtung.HORIZONTAL ? startfeld % GROESSE : startfeld / GROESSE;
        return startfeld >= 0 && startfeld < GROESSE * GROESSE && versatz + laenge <= GROESSE;
    }

    /**
     * Prüft den erforderlichen Abstand zu einer anderen Platzierung. Parallel ausgerichtete Schiffe dürfen in
     * unmittelbar benachbarten Reihen oder Spalten liegen.
     *
     * @param andere andere Feldmenge oder Platzierung
     */
    boolean istVertraeglichMitAnderemSchiff(Schiffsplatzierung andere)
    {
        int feldende = feld(laenge - 1);
        int anderesFeldende = andere.feld(andere.laenge - 1);
        int zeilenabstand = abstand(startfeld / GROESSE, feldende / GROESSE, andere.startfeld / GROESSE, anderesFeldende / GROESSE);
        int spaltenabstand = abstand(startfeld % GROESSE, feldende % GROESSE, andere.startfeld % GROESSE, anderesFeldende % GROESSE);
        if (zeilenabstand > 1 || spaltenabstand > 1) return true;
        return ausrichtung == andere.ausrichtung
                && (ausrichtung == Ausrichtung.HORIZONTAL ? zeilenabstand == 1 : spaltenabstand == 1);
    }

    /**
     * Prüft, ob diese Platzierung mit allen anderen Schiffsplatzierungen verträglich ist.
     *
     * @param andereSchiffe zu prüfende Schiffsplatzierungen
     */
    boolean istVertraeglichMitAllen(List<Schiffsplatzierung> andereSchiffe)
    {
        return andereSchiffe.stream()
                .allMatch(this::istVertraeglichMitAnderemSchiff);
    }

    /**
     * Berechnet den Abstand zwischen zwei Zeilen- oder Spaltenbereichen anhand ihrer Anfangs- und Endwerte.
     * Überlappende Bereiche haben den Abstand 0.
     */
    private static int abstand(int startposition, int endposition, int andereStartposition, int andereEndposition)
    {
        return Math.max(0, Math.max(andereStartposition - endposition, startposition - andereEndposition));
    }
}
