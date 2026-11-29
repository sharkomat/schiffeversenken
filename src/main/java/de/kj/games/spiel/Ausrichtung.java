package de.kj.games.spiel;

/**
 * Definiert die Ausrichtung eines Schiffs und den Schritt zwischen benachbarten Feldern im eindimensionalen
 * Spielfeld.
 * AI generated
 */
public enum Ausrichtung
{
    HORIZONTAL(1),
    VERTICAL(Spielfeld.GROESSE);

    final int schrittweite;

    Ausrichtung(int schrittweite)
    {
        this.schrittweite = schrittweite;
    }
}
