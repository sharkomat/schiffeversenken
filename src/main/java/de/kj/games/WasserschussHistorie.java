package de.kj.games;

import java.util.BitSet;
import java.util.random.RandomGenerator;

import static de.kj.games.Spiel.GROESSE;

/**
 * Verwaltet die noch erinnerten Wasserschüsse einer Spielseite. Ab einer konfigurierten Anzahl kann ein neuer
 * Wasserschuss einen zufällig ausgewählten Eintrag verdrängen.
 */
final class WasserschussHistorie
{
    private final int garantierteGemerkteAnzahl;
    private final int vergesslichkeitsWahrscheinlichkeit;
    private final BitSet wasserschuesse = new BitSet(GROESSE * GROESSE);

    WasserschussHistorie(int garantierteGemerkteAnzahl, int vergesslichkeitsWahrscheinlichkeit)
    {
        this.garantierteGemerkteAnzahl = garantierteGemerkteAnzahl;
        this.vergesslichkeitsWahrscheinlichkeit = vergesslichkeitsWahrscheinlichkeit;
    }

    /**
     * Speichert einen Wasserschuss. Ist das Feld bereits gespeichert, bleibt die Historie unverändert;
     * andernfalls kann ab der garantierten Anzahl ein zufälliger früherer Eintrag vergessen werden.
     */
    void fuegeHinzu(int feld, RandomGenerator zufallsgenerator)
    {
        if (wasserschuesse.get(feld)) return;

        int gemerkteAnzahl = wasserschuesse.cardinality();
        if (gemerkteAnzahl >= garantierteGemerkteAnzahl && zufallsgenerator.nextInt(100) < vergesslichkeitsWahrscheinlichkeit)
        {
            int vergessenesFeld = wasserschuesse.stream().skip(zufallsgenerator.nextInt(gemerkteAnzahl)).findFirst().orElseThrow();
            wasserschuesse.clear(vergessenesFeld);
        }
        wasserschuesse.set(feld);
    }

    boolean istWasserschussGemerkt(int feld)
    {
        return wasserschuesse.get(feld);
    }

    boolean enthaeltWasserschuss(BitSet felder)
    {
        return wasserschuesse.intersects(felder);
    }

    BitSet gemerkteWasserschussFelder()
    {
        return (BitSet) wasserschuesse.clone();
    }
}
