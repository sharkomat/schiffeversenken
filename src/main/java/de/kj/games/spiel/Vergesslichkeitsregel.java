package de.kj.games.spiel;

/**
 * Beschreibt den Anstieg der Vergesslichkeitsrate anhand zweier Anzahlen bekannter Wasserfelder.
 *
 * @param garantierteAnzahl Anzahl zuverlässig bekannter Wasserfelder
 * @param vergleichsAnzahl Anzahl bekannter Wasserfelder, bei der die Vergleichsrate gilt
 * @param vergleichsrate Vergesslichkeitsrate bei der Vergleichsanzahl in Prozent
 *
 * AI generated
 */
record Vergesslichkeitsregel(int garantierteAnzahl, int vergleichsAnzahl, int vergleichsrate)
{
    /**
     * Berechnet die Vergesslichkeitsrate für die aktuell bekannten Wasserfelder.
     *
     * @param bekannteAnzahl Anzahl der aktuell bekannten Wasserfelder
     */
    double rate(int bekannteAnzahl)
    {
        return Math.max(0, bekannteAnzahl - garantierteAnzahl)
                * (double) vergleichsrate / (vergleichsAnzahl - garantierteAnzahl);
    }
}
