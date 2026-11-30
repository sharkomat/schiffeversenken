package de.kj.games.spiel;

/**
 * Beschreibt das Ergebnis eines Schusses für die Zielsuche.
 *
 * @param feld beschossenes Feld
 * @param istTreffer ob der Schuss ein Treffer war
 * @param platzierungVersenktesSchiff Platzierung des versenkten Schiffes oder {@code null}
 * AI generated
 */
record Schussergebnis(int feld, boolean istTreffer, Schiffsplatzierung platzierungVersenktesSchiff) {}
