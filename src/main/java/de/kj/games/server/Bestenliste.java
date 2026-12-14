package de.kj.games.server;

import de.kj.games.json.Json;
import de.kj.games.spiel.Spiel;
import de.kj.games.spiel.Spiel.Spielseite;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.time.LocalDate;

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
        LocalDate datum = LocalDate.now();
        erfasseSeite(spiel, Spielseite.GASTGEBER, datum);
        if (spiel.istMehrspieler()) erfasseSeite(spiel, Spielseite.GAST, datum);
    }

    private void erfasseSeite(Spiel spiel, Spielseite seite, LocalDate datum)
    {
        Eintrag neuerEintrag = new Eintrag(spiel.spielername(seite), spiel.schwierigkeitsbezeichnung(),
                spiel.punkte(seite), datum);
        Eintrag bisher = eintraege.stream()
                .filter(eintrag -> eintrag.name().equals(neuerEintrag.name()))
                .findFirst()
                .orElse(null);
        if (bisher != null && bisher.punkte() >= neuerEintrag.punkte()) return;
        eintraege.remove(bisher);
        eintraege.add(neuerEintrag);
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
     * @param datum Datum des Spielendes
     *
     * AI generated
     */
    private record Eintrag(String name, String schwierigkeit, int punkte, LocalDate datum)
    {
        private String toJson()
        {
            return "{\"name\":%s,\"difficulty\":%s,\"points\":%d,\"date\":%s}"
                    .formatted(Json.inAnfuehrungszeichen(name), Json.inAnfuehrungszeichen(schwierigkeit), punkte,
                            Json.inAnfuehrungszeichen(datum.toString()));
        }
    }
}
