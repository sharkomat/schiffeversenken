package de.kj.games.server;

import de.kj.games.json.Json;
import de.kj.games.spiel.Schwierigkeitsgrad;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Verwaltet offene Einladungen für Mehrspielerpartien. Einladungen können einmal angenommen werden und
 * verfallen nach einer festen Frist.
 */
final class Spieleinladungen
{
    static final long GUELTIGKEITSDAUER_MILLIS = TimeUnit.MINUTES.toMillis(3);
    private static final long GUELTIGKEITSDAUER_NANOS = TimeUnit.MILLISECONDS.toNanos(GUELTIGKEITSDAUER_MILLIS);

    private final Map<String, Einladung> offeneEinladungen = new LinkedHashMap<>();
    private final ScheduledExecutorService ablaufplanExecutor = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().name("einladungen-ablauf").daemon().factory());

    /**
     * Legt eine Einladung mit öffentlicher ID und separatem Gastgeber-Token an. Plant ihre automatische
     * Entfernung nach Ablauf der Frist.
     *
     * @param gastgeberName Name des Gastgebers
     * @param schwierigkeitsgrad Schwierigkeitsgrad der Partie
     * @param zeitpunkt Zeitpunkt in Nanosekunden
     */
    synchronized String erstelleEinladung(String gastgeberName, Schwierigkeitsgrad schwierigkeitsgrad, long zeitpunkt)
    {
        String einladungsId = UUID.randomUUID().toString();
        String gastgeberToken = UUID.randomUUID().toString();
        offeneEinladungen.put(einladungsId, new Einladung(einladungsId, gastgeberToken, gastgeberName, schwierigkeitsgrad, zeitpunkt));
        ablaufplanExecutor.schedule(() -> entferneEinladung(einladungsId), GUELTIGKEITSDAUER_NANOS, TimeUnit.NANOSECONDS);
        return "{\"id\":\"%s\",\"token\":\"%s\",\"lifetimeMillis\":%d}".formatted(einladungsId, gastgeberToken, GUELTIGKEITSDAUER_MILLIS);
    }

    /**
     * Entfernt abgelaufene Einladungen und liefert die offenen Einladungen als JSON ohne Gastgeber-Token.
     *
     * @param zeitpunkt Zeitpunkt in Nanosekunden
     */
    synchronized String listeEinladungenAuf(long zeitpunkt)
    {
        entferneAbgelaufeneEinladungen(zeitpunkt);
        String einladungen = Json.elementeToJson(offeneEinladungen.values(), einladung -> einladung.toJson(zeitpunkt));
        return "{\"lifetimeMillis\":%d,\"requests\":[%s]}".formatted(GUELTIGKEITSDAUER_MILLIS, einladungen);
    }

    /**
     * Entnimmt eine gültige Einladung für den Beitritt. Gibt {@code null} zurück, wenn sie fehlt, abgelaufen
     * ist oder mit dem Gastgeber-Token beansprucht wird.
     *
     * @param einladungsId Kennung der Einladung
     * @param anfrageToken Token aus der Beitrittsanfrage
     * @param zeitpunkt Zeitpunkt in Nanosekunden
     */
    synchronized Einladung beansprucheEinladung(String einladungsId, String anfrageToken, long zeitpunkt)
    {
        entferneAbgelaufeneEinladungen(zeitpunkt);
        Einladung einladung = offeneEinladungen.get(einladungsId);
        if (einladung == null || einladung.gastgeberToken().equals(anfrageToken)) return null;
        return offeneEinladungen.remove(einladungsId);
    }

    /**
     *
     * @param gastgeberToken Token des Gastgebers
     * @param zeitpunkt Zeitpunkt in Nanosekunden
     */
    synchronized boolean wartetAufMitspieler(String gastgeberToken, long zeitpunkt)
    {
        entferneAbgelaufeneEinladungen(zeitpunkt);
        return offeneEinladungen.values()
                .stream()
                .anyMatch(einladung -> einladung.gastgeberToken().equals(gastgeberToken));
    }

    private void entferneAbgelaufeneEinladungen(long zeitpunkt)
    {
        offeneEinladungen.values().removeIf(einladung -> zeitpunkt - einladung.erstelltAm() >= GUELTIGKEITSDAUER_NANOS);
    }

    private synchronized void entferneEinladung(String einladungsId)
    {
        offeneEinladungen.remove(einladungsId);
    }

    /**
     * Speichert die öffentliche Einladungs-ID, das Gastgeber-Token und die Angaben zur geplanten Partie.
     */
    record Einladung(String einladungsId, String gastgeberToken, String gastgeberName,
                     Schwierigkeitsgrad schwierigkeitsgrad, long erstelltAm)
    {
        private String toJson(long zeitpunkt)
        {
            long alterMillis = TimeUnit.NANOSECONDS.toMillis(zeitpunkt - erstelltAm);
            return "{\"id\":\"%s\",\"name\":%s,\"difficulty\":\"%s\",\"ageMillis\":%d}"
                    .formatted(einladungsId, Json.inAnfuehrungszeichen(gastgeberName), schwierigkeitsgrad.bezeichnung, alterMillis);
        }
    }
}
