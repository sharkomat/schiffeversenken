package de.kj.games.spiel;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Prüft die abgestufte Vergesslichkeit und die Verarbeitung neuer Wasserschüsse.
 * AI generated
 */
class WasserschussHistorieTest
{
    /** Prüft die lineare Rate anhand der Werte für das Zielraster auf leicht. */
    @Test
    void rateSteigtUndSinktMitDerAnzahl()
    {
        Vergesslichkeitsregel regel = Schwierigkeitsgrad.LEICHT.spielerVergesslichkeitsregel;
        assertEquals(0, regel.rate(25));
        assertEquals(30, regel.rate(30));
        assertEquals(60, regel.rate(35));
        assertEquals(84, regel.rate(39));
        assertEquals(73, Schwierigkeitsgrad.LEICHT.computerVergesslichkeitsregel.rate(20));
        assertEquals(14.6, Schwierigkeitsgrad.LEICHT.computerVergesslichkeitsregel.rate(16), 0.00001);
    }

    /** Prüft, dass bekannte Wasserschüsse kein Vergessen auslösen. */
    @Test
    void wiederholungVeraendertHistorieNicht()
    {
        var historie = new WasserschussHistorie(new Vergesslichkeitsregel(1, 2, 113));
        var zufall = new VorgabeZufall(0, 0);
        historie.fuegeHinzu(0, zufall);
        historie.fuegeHinzu(1, zufall);
        historie.fuegeHinzu(1, zufall);
        assertTrue(historie.istWasserschussGemerkt(0));
        assertTrue(historie.istWasserschussGemerkt(1));
    }

    /** Prüft bei 113 Prozent die unabhängige Prüfung zweier verschiedener alter Wasserfelder. */
    @Test
    void zweitesFeldKannUnabhaengigVomErstenVergessenWerden()
    {
        var historie = new WasserschussHistorie(new Vergesslichkeitsregel(1, 2, 113));
        var zufall = new VorgabeZufall(0.9, 0.2);
        historie.fuegeHinzu(0, zufall);
        historie.fuegeHinzu(1, zufall);
        historie.fuegeHinzu(2, zufall);
        assertTrue(historie.istWasserschussGemerkt(0));
        assertFalse(historie.istWasserschussGemerkt(1));
        assertTrue(historie.istWasserschussGemerkt(2));
    }

    /** Liefert feste Werte für Feldauswahl und unabhängige Vergessensprüfungen.
     * AI generated
     */
    private static final class VorgabeZufall extends Random
    {
        private final double[] werte;
        private int index;

        private VorgabeZufall(double ersterWert, double zweiterWert)
        {
            werte = new double[] {ersterWert, zweiterWert};
        }

        @Override
        public int nextInt(int grenze)
        {
            return 0;
        }

        @Override
        public double nextDouble()
        {
            return werte[index++];
        }
    }
}
