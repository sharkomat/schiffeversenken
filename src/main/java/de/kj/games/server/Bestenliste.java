package de.kj.games.server;

import de.kj.games.json.Json;
import de.kj.games.spiel.Spiel;
import de.kj.games.spiel.Spiel.Spielseite;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** Verwaltet die Ergebnisse abgeschlossener Partien im Arbeitsspeicher.
 * AI generated
 */
final class Bestenliste
{
    private final Set<Spiel> erfasstePartien = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<Eintrag> eintraege = new ArrayList<>();

    /** Erfasst menschliche Spieler einer beendeten Partie einmalig.
     * @param spiel abgeschlossene oder noch laufende Partie
     */
    void erfasse(Spiel spiel)
    {
        if (!spiel.istBeendet() || !erfasstePartien.add(spiel)) return;
        erfasseSeite(spiel, Spielseite.GASTGEBER);
        if (spiel.istMehrspieler()) erfasseSeite(spiel, Spielseite.GAST);
    }

    private void erfasseSeite(Spiel spiel, Spielseite seite)
    {
        eintraege.add(new Eintrag(spiel.spielername(seite), spiel.schwierigkeitsbezeichnung(), spiel.punkte(seite)));
        eintraege.sort(Comparator.comparingInt(Eintrag::punkte).reversed());
    }

    /** Gibt die Ergebnisse absteigend nach Punkten als JSON aus. */
    String toJson()
    {
        return "{\"entries\":[%s]}".formatted(Json.elementeToJson(eintraege, Eintrag::toJson));
    }

    /**
     * Speichert Name, Schwierigkeit und Punkte einer menschlichen Spielseite.
     *
     * @param name Name des Spielers
     * @param schwierigkeit Bezeichnung der Schwierigkeitsstufe
     * @param punkte erreichte Punktzahl
     *
     * AI generated
     */
    private record Eintrag(String name, String schwierigkeit, int punkte)
    {
        private String toJson()
        {
            return "{\"name\":%s,\"difficulty\":%s,\"points\":%d}"
                    .formatted(Json.inAnfuehrungszeichen(name), Json.inAnfuehrungszeichen(schwierigkeit), punkte);
        }
    }
}
