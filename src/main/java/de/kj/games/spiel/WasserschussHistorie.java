package de.kj.games.spiel;

import java.util.random.RandomGenerator;


/**
 * Verwaltet bekannte Wasserschüsse und wendet beim Hinzufügen die konfigurierte Vergesslichkeitsregel an.
 */
final class WasserschussHistorie
{
    private final Vergesslichkeitsregel vergesslichkeitsregel;
    private final Feldmenge wasserschuesse = new Feldmenge();

    /**
     * @param vergesslichkeitsregel Regel zur Berechnung der Vergesslichkeitsrate
     */
    WasserschussHistorie(Vergesslichkeitsregel vergesslichkeitsregel)
    {
        this.vergesslichkeitsregel = vergesslichkeitsregel;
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

        vergissWasserfelder(zufallsgenerator);
        wasserschuesse.fuegeHinzu(feld);
    }

    /**
     * Prüft zufällig ausgewählte frühere Felder unabhängig mit höchstens 80 Prozent pro Feld.
     *
     * @param zufallsgenerator Zufallsquelle für Feldauswahl und Vergessen
     */
    private void vergissWasserfelder(RandomGenerator zufallsgenerator)
    {
        double verbleibendeRate = vergesslichkeitsregel.rate(wasserschuesse.anzahl());
        Feldmenge kandidaten = wasserschuesse.kopie();
        while (verbleibendeRate > 0 && !kandidaten.istLeer())
        {
            int feld = kandidaten.stream()
                    .skip(zufallsgenerator.nextInt(kandidaten.anzahl()))
                    .findFirst()
                    .orElseThrow();
            kandidaten.entferne(feld);
            double wahrscheinlichkeit = Math.min(80, verbleibendeRate);
            if (zufallsgenerator.nextDouble(100) < wahrscheinlichkeit) wasserschuesse.entferne(feld);
            verbleibendeRate -= wahrscheinlichkeit;
        }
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
