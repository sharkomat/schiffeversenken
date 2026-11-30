package de.kj.games.spiel;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Speichert unveränderlich, wie viele Schiffe je Länge übrig sind.
 * AI generated
 */
final class Schiffsbestand
{
    private final Map<Integer, Integer> anzahlJeLaenge;

    /**
     *
     * @param schiffslaengen Längen der Schiffe
     */
    Schiffsbestand(List<Integer> schiffslaengen)
    {
        Map<Integer, Integer> anzahl = new HashMap<>();
        for (int laenge : schiffslaengen)
        {
            anzahl.merge(laenge, 1, Integer::sum);
        }
        anzahlJeLaenge = Map.copyOf(anzahl);
    }

    private Schiffsbestand(Map<Integer, Integer> anzahlJeLaenge)
    {
        this.anzahlJeLaenge = Map.copyOf(anzahlJeLaenge);
    }

    /**
     *
     * @param laenge Länge des Schiffes
     */
    int anzahlZurLaenge(int laenge)
    {
        return anzahlJeLaenge.getOrDefault(laenge, 0);
    }

    /**
     *
     * @param laenge Länge des Schiffes
     */
    Schiffsbestand ohneSchiff(int laenge)
    {
        if (anzahlZurLaenge(laenge) == 0)
        {
            throw new IllegalArgumentException("Kein Schiff dieser Länge übrig");
        }
        Map<Integer, Integer> neuerBestand = new HashMap<>(anzahlJeLaenge);
        neuerBestand.put(laenge, anzahlZurLaenge(laenge) - 1);
        return new Schiffsbestand(neuerBestand);
    }
}
