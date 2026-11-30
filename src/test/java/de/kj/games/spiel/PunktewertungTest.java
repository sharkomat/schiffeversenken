package de.kj.games.spiel;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Prüft die fachlichen Regeln der Punktewertung.
 * AI generated
 */
class PunktewertungTest
{
    /** Ein perfekter Sieg wird vor Anwendung der Schwierigkeit mit 1000 Punkten bewertet. */
    @Test
    void perfekterSiegUndSchwierigkeit()
    {
        var intakt = List.of(new Punktewertung.Schiffszustand(2, 0));
        var versenkt = List.of(new Punktewertung.Schiffszustand(2, 2));
        assertEquals(1000, Punktewertung.berechne(new Punktewertung.Daten(2, 2, true,
                Schwierigkeitsgrad.SCHWER), intakt, versenkt));
        assertEquals(800, Punktewertung.berechne(new Punktewertung.Daten(2, 2, true,
                Schwierigkeitsgrad.LEICHT), intakt, versenkt));
    }

    /** Ohne Schuss gibt es auch bei intakter Flotte keine Punkte. */
    @Test
    void keineSchuesseErgebenNullPunkte()
    {
        var intakt = List.of(new Punktewertung.Schiffszustand(2, 0));
        assertEquals(0, Punktewertung.berechne(new Punktewertung.Daten(0, 0, true,
                Schwierigkeitsgrad.SCHWER), intakt, List.of()));
    }

    /** Ein teilweise getroffenes Schiff zählt anteilig; Wiederholungen senken die Zielgenauigkeit. */
    @Test
    void teiltrefferUndWiederholungen()
    {
        var intakt = List.of(new Punktewertung.Schiffszustand(4, 0));
        var getroffen = List.of(new Punktewertung.Schiffszustand(4, 2));
        assertEquals(523, Punktewertung.berechne(new Punktewertung.Daten(4, 2, false,
                Schwierigkeitsgrad.SCHWER), intakt, getroffen));
    }
}
