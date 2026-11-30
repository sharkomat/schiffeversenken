package de.kj.games.spiel;

import java.util.BitSet;
import java.util.stream.IntStream;

/**
 * Verwaltet eine Auswahl von Spielfeldnummern und unterstützt Mengenoperationen für die Zielsuche.
 * Die Felder eines 10 × 10 großen Spielfelds sind zeilenweise von links nach rechts nummeriert:
 * Die erste Zeile enthält 0 bis 9, die zweite 10 bis 19 und die letzte 90 bis 99.
 * Im BitSet steht jedes gesetzte Bit dafür, dass das Feld mit dieser Nummer zur Menge gehört.
 * AI generated
 */
final class Feldmenge
{
    private final BitSet felder;

    Feldmenge()
    {
        felder = new BitSet(Spielfeld.GROESSE * Spielfeld.GROESSE);
    }

    private Feldmenge(BitSet felder)
    {
        this.felder = felder;
    }

    /**
     *
     * @param feld betroffenes Feld
     */
    void fuegeHinzu(int feld)
    {
        felder.set(feld);
    }

    /**
     *
     * @param feld betroffenes Feld
     */
    void entferne(int feld)
    {
        felder.clear(feld);
    }

    /**
     *
     * @param feld betroffenes Feld
     */
    boolean enthaelt(int feld)
    {
        return felder.get(feld);
    }

    boolean istLeer()
    {
        return felder.isEmpty();
    }

    int anzahl()
    {
        return felder.cardinality();
    }

    /**
     * Liefert die kleinste in der Menge enthaltene Feldnummer ab {@code abFeld} einschließlich oder -1,
     * wenn keine solche Nummer vorhanden ist. Die Suche folgt der Nummerierung, nicht der räumlichen
     * Nachbarschaft: Nach 9 kann sie beispielsweise bei 10 in der nächsten Zeile fortgesetzt werden und
     * nicht enthaltene Felder überspringen.
     *
     * @param abFeld erstes Feld der Suche
     */
    int naechstesFeld(int abFeld)
    {
        return felder.nextSetBit(abFeld);
    }

    IntStream stream()
    {
        return felder.stream();
    }

    /**
     *
     * @param andere andere Feldmenge oder Platzierung
     */
    boolean ueberschneidetSichMit(Feldmenge andere)
    {
        return felder.intersects(andere.felder);
    }

    /**
     *
     * @param andere andere Feldmenge oder Platzierung
     */
    void fuegeAlleHinzu(Feldmenge andere)
    {
        felder.or(andere.felder);
    }

    /**
     *
     * @param andere andere Feldmenge oder Platzierung
     */
    void entferneAlle(Feldmenge andere)
    {
        felder.andNot(andere.felder);
    }

    /**
     *
     * @param andere andere Feldmenge oder Platzierung
     */
    void behalteNur(Feldmenge andere)
    {
        felder.and(andere.felder);
    }

    void kehreUm()
    {
        felder.flip(0, Spielfeld.GROESSE * Spielfeld.GROESSE);
    }

    Feldmenge kopie()
    {
        return new Feldmenge((BitSet) felder.clone());
    }

    /**
     * Erstellt eine neue Feldmenge ohne die ausgeschlossenen Felder; beide ursprünglichen Mengen bleiben unverändert.
     *
     * @param ausgeschlosseneFelder auszuschließende Felder
     */
    Feldmenge ohne(Feldmenge ausgeschlosseneFelder)
    {
        Feldmenge ergebnis = kopie();
        ergebnis.entferneAlle(ausgeschlosseneFelder);
        return ergebnis;
    }
}
