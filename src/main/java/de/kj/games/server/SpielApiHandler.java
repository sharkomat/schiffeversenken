package de.kj.games.server;

import de.kj.games.spiel.Ausrichtung;
import de.kj.games.spiel.Nation;
import de.kj.games.spiel.Platzierungswunsch;
import de.kj.games.spiel.Schwierigkeitsgrad;
import de.kj.games.spiel.Spiel;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

import de.kj.games.spiel.Spiel.Spielseite;

/**
 * Verarbeitet die HTTP-Spiel-API für Einzelspieler und Mehrspieler. Verwaltet Sitzungen und Lobby-Einladungen.
 */
final class SpielApiHandler implements HttpHandler
{
    private final Map<String, Sitzung> sitzungen = new HashMap<>();
    private final Spieleinladungen spieleinladungen = new Spieleinladungen();
    private final Bestenliste bestenliste = new Bestenliste();
    private final LongSupplier nanoZeit;

    /**
     *
     * @param nanoZeit monotone Zeitquelle in Nanosekunden
     */
    SpielApiHandler(LongSupplier nanoZeit)
    {
        this.nanoZeit = nanoZeit;
    }

    /**
     * Ordnet eine Anfrage anhand von Pfad, HTTP-Methode und Sitzungs-ID einer Partie oder der Lobby zu. Der
     * synchronisierte Aufruf führt Spielaktionen und Sitzungsänderungen nacheinander aus.
     *
     * @param anfrage eingehende HTTP-Anfrage und zugehörige Antwort
     */
    @Override
    public synchronized void handle(HttpExchange anfrage) throws IOException
    {
        try (anfrage)
        {
            String pfad = anfrage.getRequestURI().getPath();
            String methode = anfrage.getRequestMethod();
            String sitzungId = anfrage.getRequestHeaders().getFirst("X-Game-Id");
            if (pfad.equals("/api/leaderboard") && methode.equals("GET"))
            {
                sendeJson(anfrage, 200, bestenliste.toJson());
                return;
            }
            if (pfad.equals("/api/requests"))
            {
                einladungen(anfrage, methode);
                return;
            }
            if (pfad.equals("/api/requests/status") && methode.equals("GET"))
            {
                einladungsstatus(anfrage, sitzungId);
                return;
            }
            if (pfad.matches("/api/requests/[0-9a-f-]{36}/join") && methode.equals("POST"))
            {
                beitreten(anfrage, pfad.split("/")[3]);
                return;
            }
            if (pfad.equals("/api/setup") && methode.equals("POST"))
            {
                spielErstellen(anfrage, sitzungId);
                return;
            }

            Sitzung sitzung = sitzungen.get(sitzungId);
            if (sitzung == null)
            {
                sendeJson(anfrage, 404, "{\"error\":\"Partie nicht gefunden.\"}");
                return;
            }
            verarbeiteSpielaktion(anfrage, methode + " " + pfad, sitzung);
        }
    }

    private void einladungsstatus(HttpExchange anfrage, String sitzungsId) throws IOException
    {
        Sitzung sitzung = sitzungen.get(sitzungsId);
        if (sitzung != null && sitzung.spiel().istMehrspieler())
        {
            sendeJson(anfrage, 200, sitzung.spielzustand(nanoZeit.getAsLong()));
            bestenliste.erfasse(sitzung.spiel());
        }
        else
        {
            String phase = spieleinladungen.wartetAufMitspieler(sitzungsId, nanoZeit.getAsLong()) ? "WAITING" : "EXPIRED";
            sendeJson(anfrage, 200, "{\"phase\":\"" + phase + "\"}");
        }
    }

    /**
     * Erstellt eine Einzelspielerpartie nach Prüfung der Schwierigkeit und ersetzt bei Erfolg eine alte Sitzung.
     */
    private void spielErstellen(HttpExchange anfrage, String vorherigeSitzungsId) throws IOException
    {
        String[] daten = anfrageinhalt(anfrage, 512).split("\n", 2);
        String auswahl = daten[0];
        String name = daten.length == 2 ? daten[1].strip() : "Spieler";
        if (!istGueltigerName(name))
        {
            sendeJson(anfrage, 400, "{\"error\":\"Geben Sie einen gültigen Spielernamen mit höchstens 60 Zeichen ein.\"}");
            return;
        }
        Schwierigkeitsgrad schwierigkeitsgrad;
        try
        {
            schwierigkeitsgrad = auswahl.isEmpty() ? Schwierigkeitsgrad.LEICHT : Schwierigkeitsgrad.valueOf(auswahl);
        }
        catch (IllegalArgumentException ungueltig)
        {
            sendeJson(anfrage, 400, "{\"error\":\"Unbekannte Schwierigkeitsstufe.\"}");
            return;
        }
        sitzungen.remove(vorherigeSitzungsId);
        String sitzungsId = UUID.randomUUID().toString();
        Sitzung sitzung = new Sitzung(new Spiel(schwierigkeitsgrad, name, null, 0), Spielseite.GASTGEBER, sitzungsId);
        sitzungen.put(sitzungsId, sitzung);
        sendeJson(anfrage, 201, sitzung.spielzustand(nanoZeit.getAsLong()));
    }

    /**
     * Verarbeitet abgelaufene Fristen der zugeordneten Partie und leitet die Anfrage an die passende Spielaktion weiter.
     */
    private void verarbeiteSpielaktion(HttpExchange anfrage, String aktionspfad, Sitzung sitzung)
            throws IOException
    {
        sitzung.spiel().verarbeiteFristen(nanoZeit.getAsLong());
        try
        {
            switch (aktionspfad)
            {
            case "GET /api/game" -> sendeJson(anfrage, 200, sitzung.spielzustand(nanoZeit.getAsLong()));
            case "POST /api/nation" -> waehleNation(anfrage, sitzung);
            case "POST /api/placement/random" -> stelleZufaelligAuf(anfrage, sitzung);
            case "POST /api/placement" -> platziereSchiff(anfrage, sitzung);
            case "DELETE /api/placement" -> entferneSchiff(anfrage, sitzung);
            case "POST /api/game" -> starteSpiel(anfrage, sitzung);
            case "POST /api/shot" -> spielerschuss(anfrage, sitzung);
            case "POST /api/computer" -> computerschuss(anfrage, sitzung);
            default -> sendeJson(anfrage, 404, "{\"error\":\"Unbekannte Anfrage.\"}");
            }
        }
        finally
        {
            bestenliste.erfasse(sitzung.spiel());
        }
    }

    private void waehleNation(HttpExchange anfrage, Sitzung sitzung) throws IOException
    {
        String auswahl = anfrageinhalt(anfrage, 32);
        Nation nation;
        try
        {
            nation = Nation.valueOf(auswahl);
        }
        catch (IllegalArgumentException ungueltig)
        {
            sendeJson(anfrage, 400, "{\"error\":\"Unbekannte Nation.\"}");
            return;
        }
        Spiel spiel = sitzung.spiel();
        spiel.verarbeiteFristen(nanoZeit.getAsLong());
        aktualisiere(anfrage, sitzung, spiel.waehleNation(sitzung.spielseite(), nation), "Die Platzierung ist abgeschlossen.");
    }

    private void stelleZufaelligAuf(HttpExchange anfrage, Sitzung sitzung) throws IOException
    {
        String modus = anfrageinhalt(anfrage, 16);
        if (!modus.equals("ALL") && !modus.equals("REMAINING"))
        {
            sendeJson(anfrage, 400, "{\"error\":\"Unbekannte Option für die Zufallsplatzierung.\"}");
            return;
        }
        Spiel spiel = sitzung.spiel();
        spiel.verarbeiteFristen(nanoZeit.getAsLong());
        aktualisiere(anfrage, sitzung, spiel.stelleZufaelligAuf(sitzung.spielseite(), modus.equals("ALL")),
                "Zufallsplatzierung nicht möglich. Entfernen Sie ein Schiff oder losen Sie die ganze Flotte neu aus.");
    }

    /**
     * Liest Schiff, Startfeld und Ausrichtung aus der Anfrage und prüft die Platzierung nach Aktualisierung der Frist.
     */
    private void platziereSchiff(HttpExchange anfrage, Sitzung sitzung) throws IOException
    {
        String platzierung = anfrageinhalt(anfrage, 32);
        if (!platzierung.matches("[0-4] [0-9]{1,2} (HORIZONTAL|VERTICAL)"))
        {
            sendeJson(anfrage, 400, "{\"error\":\"Ungültige Platzierungsdaten.\"}");
            return;
        }
        String[] teile = platzierung.split(" ");
        Spiel spiel = sitzung.spiel();
        spiel.verarbeiteFristen(nanoZeit.getAsLong());
        boolean platziert = spiel.platziereSchiff(sitzung.spielseite(), Integer.parseInt(teile[0]),
                new Platzierungswunsch(Integer.parseInt(teile[1]), Ausrichtung.valueOf(teile[2])));
        aktualisiere(anfrage, sitzung, platziert, "Dieses Schiff kann dort nicht platziert werden.");
    }

    private void entferneSchiff(HttpExchange anfrage, Sitzung sitzung) throws IOException
    {
        String schiffsindex = anfrageinhalt(anfrage, 2);
        if (!schiffsindex.matches("[0-4]"))
        {
            sendeJson(anfrage, 400, "{\"error\":\"Unbekanntes Schiff.\"}");
            return;
        }
        Spiel spiel = sitzung.spiel();
        spiel.verarbeiteFristen(nanoZeit.getAsLong());
        aktualisiere(anfrage, sitzung, spiel.entferneSchiff(sitzung.spielseite(), Integer.parseInt(schiffsindex)),
                "Dieses Schiff kann nicht entfernt werden.");
    }

    private void starteSpiel(HttpExchange anfrage, Sitzung sitzung) throws IOException
    {
        long zeitpunkt = nanoZeit.getAsLong();
        Spiel spiel = sitzung.spiel();
        spiel.verarbeiteFristen(zeitpunkt);
        aktualisiere(anfrage, sitzung, spiel.starte(sitzung.spielseite(), zeitpunkt), "Platzieren Sie zuerst alle fünf Schiffe.");
    }

    /**
     * Liest das Zielfeld und im Mehrspielermodus die erwartete Zugnummer. Aktualisiert die Frist vor dem Schuss.
     */
    private void spielerschuss(HttpExchange anfrage, Sitzung sitzung) throws IOException
    {
        Spiel spiel = sitzung.spiel();
        String schuss = anfrageinhalt(anfrage, 24);
        String format = spiel.istMehrspieler() ? "[0-9]{1,2} [0-9]{1,18}" : "[0-9]{1,2}";
        if (!schuss.matches(format))
        {
            sendeJson(anfrage, 400, "{\"error\":\"Ungültige Koordinate.\"}");
            return;
        }
        String[] teile = schuss.split(" ");
        long erwarteteZugnummer = spiel.istMehrspieler() ? Long.parseLong(teile[1]) : 0;
        long zeitpunkt = nanoZeit.getAsLong();
        spiel.verarbeiteFristen(zeitpunkt);
        aktualisiere(anfrage, sitzung, spiel.spielerschuss(sitzung.spielseite(), Integer.parseInt(teile[0]), erwarteteZugnummer, zeitpunkt),
                "Sie sind gerade nicht am Zug oder die Schusszeit ist abgelaufen.");
    }

    /**
     * Fordert einen Computerschuss an und unterscheidet bei Ablehnung zwischen Wartezeit und falschem Zug.
     */
    private void computerschuss(HttpExchange anfrage, Sitzung sitzung) throws IOException
    {
        long zeitpunkt = nanoZeit.getAsLong();
        Spiel spiel = sitzung.spiel();
        if (spiel.computerschuss(zeitpunkt))
        {
            sendeJson(anfrage, 200, sitzung.spielzustand(nanoZeit.getAsLong()));
        }
        else
        {
            String meldung = spiel.computerWartezeitMillis(zeitpunkt) > 0
                    ? "Der Computer wartet noch auf seinen nächsten Schuss."
                    : "Der Computer ist gerade nicht am Zug.";
            sendeJson(anfrage, 409, "{\"error\":\"" + meldung + "\"}");
        }
    }

    /**
     * Liefert offene Lobby-Einladungen oder legt nach Prüfung von Spielername und Schwierigkeitsgrad eine neue
     * Einladung an.
     */
    private void einladungen(HttpExchange anfrage, String methode) throws IOException
    {
        if (methode.equals("GET"))
        {
            sendeJson(anfrage, 200, spieleinladungen.listeEinladungenAuf(nanoZeit.getAsLong()));
            return;
        }
        if (!methode.equals("POST"))
        {
            anfrage.getResponseHeaders().set("Allow", "GET, POST");
            sendeJson(anfrage, 405, "{\"error\":\"Unbekannte Anfrage.\"}");
            return;
        }
        String[] daten = anfrageinhalt(anfrage, 512).split("\n", 2);
        String name = daten.length == 2 ? daten[1].strip() : "";
        if (!istGueltigerName(name))
        {
            sendeJson(anfrage, 400, "{\"error\":\"Geben Sie einen gültigen Spielernamen mit höchstens 60 Zeichen ein.\"}");
            return;
        }
        Schwierigkeitsgrad schwierigkeitsgrad;
        try
        {
            schwierigkeitsgrad = Schwierigkeitsgrad.valueOf(daten[0]);
        }
        catch (IllegalArgumentException ungueltig)
        {
            sendeJson(anfrage, 400, "{\"error\":\"Unbekannte Schwierigkeitsstufe.\"}");
            return;
        }
        sendeJson(anfrage, 201, spieleinladungen.erstelleEinladung(name, schwierigkeitsgrad, nanoZeit.getAsLong()));
    }

    /**
     * Löst eine offene Einladung ein und erstellt eine gemeinsame Partie mit getrennten Sitzungen für Gastgeber
     * und Gast.
     */
    private void beitreten(HttpExchange anfrage, String einladungsId) throws IOException
    {
        String name = anfrageinhalt(anfrage, 512).strip();
        if (!istGueltigerName(name))
        {
            sendeJson(anfrage, 400, "{\"error\":\"Geben Sie zuerst einen gültigen Spielernamen ein.\"}");
            return;
        }
        long zeitpunkt = nanoZeit.getAsLong();
        Spieleinladungen.Einladung einladung = spieleinladungen.beansprucheEinladung(einladungsId, anfrage.getRequestHeaders()
                .getFirst("X-Game-Id"), zeitpunkt);
        if (einladung == null)
        {
            sendeJson(anfrage, 409, "{\"error\":\"Diese Spielanfrage ist nicht mehr verfügbar.\"}");
            return;
        }
        Spiel spiel = new Spiel(einladung.schwierigkeitsgrad(), einladung.gastgeberName(), name, zeitpunkt);
        String gastSitzungsId = UUID.randomUUID().toString();
        sitzungen.put(einladung.gastgeberToken(), new Sitzung(spiel, Spielseite.GASTGEBER, einladung.gastgeberToken()));
        Sitzung gast = new Sitzung(spiel, Spielseite.GAST, gastSitzungsId);
        sitzungen.put(gastSitzungsId, gast);
        sendeJson(anfrage, 201, gast.spielzustand(nanoZeit.getAsLong()));
    }

    private static boolean istGueltigerName(String name)
    {
        return !name.isEmpty() && name.length() <= 60 && name.chars().noneMatch(Character::isISOControl);
    }

    /**
     * Verknüpft eine HTTP-Sitzung mit einer Partie und dem Sitz des zugehörigen Spielers.
     */
    private record Sitzung(Spiel spiel, Spielseite spielseite, String sitzungsId)
    {
        /**
         * Verarbeitet abgelaufene Fristen und erzeugt den Spielzustand aus Sicht dieser Sitzung.
         */
        private String spielzustand(long zeitpunkt)
        {
            spiel.verarbeiteFristen(zeitpunkt);
            return spiel.spielzustand(sitzungsId, spielseite, zeitpunkt);
        }
    }

    private static String anfrageinhalt(HttpExchange anfrage, int grenze) throws IOException
    {
        return new String(anfrage.getRequestBody().readNBytes(grenze), StandardCharsets.UTF_8);
    }

    private void aktualisiere(HttpExchange anfrage, Sitzung sitzung, boolean erfolg, String fehler)
            throws IOException
    {
        if (erfolg)
        {
            sendeJson(anfrage, 200, sitzung.spielzustand(nanoZeit.getAsLong()));
        }
        else
        {
            sendeJson(anfrage, 409, "{\"error\":\"" + fehler + "\"}");
        }
    }

    private static void sendeJson(HttpExchange anfrage, int status, String inhalt) throws IOException
    {
        anfrage.getResponseHeaders().set("Cache-Control", "no-store");
        anfrage.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        byte[] daten = inhalt.getBytes(StandardCharsets.UTF_8);
        anfrage.sendResponseHeaders(status, daten.length);
        anfrage.getResponseBody().write(daten);
    }
}
