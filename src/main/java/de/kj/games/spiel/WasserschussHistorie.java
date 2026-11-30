package de.kj.games.spiel;

import java.util.random.RandomGenerator;


/**
 * Verwaltet die noch erinnerten Wasserschüsse einer Spielseite. Ab einer konfigurierten Anzahl kann ein neuer
 * Wasserschuss einen zufällig ausgewählten Eintrag verdrängen.
 */
final class WasserschussHistorie
{
    private final int garantierteGemerkteAnzahl;
    private final int vergesslichkeitsWahrscheinlichkeit;
    private final Feldmenge wasserschuesse = new Feldmenge();

    /**
     *
     * @param garantierteGemerkteAnzahl Anzahl garantiert gemerkter Wasserschüsse
     * @param vergesslichkeitsWahrscheinlichkeit Wahrscheinlichkeit für das Vergessen in Prozent
     */
    WasserschussHistorie(int garantierteGemerkteAnzahl, int vergesslichkeitsWahrscheinlichkeit)
    {
        this.garantierteGemerkteAnzahl = garantierteGemerkteAnzahl;
        this.vergesslichkeitsWahrscheinlichkeit = vergesslichkeitsWahrscheinlichkeit;
    }

    /**
     * Speichert einen Wasserschuss. Ist das Feld bereits gespeichert, bleibt die Historie unverändert;
     * andernfalls kann ab der garantierten Anzahl ein zufälliger früherer Eintrag vergessen werden.
     *
     * @param feld betroffenes Feld
     * @param zufallsgenerator Zufallsquelle für die Auswahl
     */
    void fuegeHinzu(int feld, RandomGenerator zufallsgenerator)
    {
        if (wasserschuesse.enthaelt(feld)) return;

        int gemerkteAnzahl = wasserschuesse.anzahl();
        if (gemerkteAnzahl >= garantierteGemerkteAnzahl && zufallsgenerator.nextInt(100) < vergesslichkeitsWahrscheinlichkeit)
        {
            int vergessenesFeld = wasserschuesse.stream()
                    .skip(zufallsgenerator.nextInt(gemerkteAnzahl))
                    .findFirst()
                    .orElseThrow();
            wasserschuesse.entferne(vergessenesFeld);
        }
        wasserschuesse.fuegeHinzu(feld);
    }

    /**
     *
     * @param feld betroffenes Feld
     */
    boolean istWasserschussGemerkt(int feld)
    {
        return wasserschuesse.enthaelt(feld);
    }

    /**
     *
     * @param felder zu prüfende Felder
     */
    boolean enthaeltWasserschuss(Feldmenge felder)
    {
        return wasserschuesse.ueberschneidetSichMit(felder);
    }

    Feldmenge gemerkteWasserschussFelder()
    {
        return wasserschuesse.kopie();
    }
}
