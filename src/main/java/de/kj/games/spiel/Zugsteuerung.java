package de.kj.games.spiel;

import java.util.concurrent.TimeUnit;

import de.kj.games.spiel.Spiel.Spielseite;

/**
 * Verwaltet die aktive Spielseite, die Zugnummer und die Fristen ab Beginn der Aufstellung.
 * Alle Zeitpunkte stammen aus derselben monotonen Zeitquelle und werden in Nanosekunden übergeben.
 */
final class Zugsteuerung
{
    private static final long AUFSTELLUNGSZEIT = TimeUnit.SECONDS.toNanos(60);
    private static final long ZUGZEIT = TimeUnit.SECONDS.toNanos(12);
    private static final long COMPUTERPAUSE = TimeUnit.MILLISECONDS.toNanos(1100);
    private static final long NANOS_PRO_MILLISEKUNDE = TimeUnit.MILLISECONDS.toNanos(1);

    private final long schussintervall;
    private Spielseite aktiveSeite = Spielseite.GASTGEBER;
    private long zugnummer;
    private long frist;
    private long gefechtBegonnenUm;

    /**
     *
     * @param mehrspieler ob eine Mehrspielerpartie gesteuert wird
     * @param jetzt aktueller Zeitpunkt in Nanosekunden
     */
    Zugsteuerung(boolean mehrspieler, long jetzt)
    {
        schussintervall = mehrspieler ? ZUGZEIT : COMPUTERPAUSE;
        frist = jetzt + AUFSTELLUNGSZEIT;
    }

    Spielseite getAktiveSeite()
    {
        return aktiveSeite;
    }

    long getZugnummer()
    {
        return zugnummer;
    }

    long getFrist()
    {
        return frist;
    }

    /**
     *
     * @param jetzt aktueller Zeitpunkt in Nanosekunden
     */
    boolean fristAbgelaufen(long jetzt)
    {
        return jetzt - frist >= 0;
    }

    /**
     *
     * @param zeitpunkt Zeitpunkt in Nanosekunden
     */
    void beginneGefecht(long zeitpunkt)
    {
        gefechtBegonnenUm = zeitpunkt;
        zugnummer = 1;
        frist = zeitpunkt + ZUGZEIT;
    }

    /**
     * Holt alle abgelaufenen Gefechtszüge nach. Die neue Frist richtet sich nach dem bisherigen Zugtakt.
     *
     * @param jetzt aktueller Zeitpunkt in Nanosekunden
     */
    void ueberspringeAbgelaufeneZuege(long jetzt)
    {
        if (!fristAbgelaufen(jetzt)) return;
        long abgelaufen = 1 + (jetzt - frist) / ZUGZEIT;
        if (abgelaufen % 2 == 1) aktiveSeite = aktiveSeite.andereSeite();
        zugnummer += abgelaufen;
        frist += abgelaufen * ZUGZEIT;
    }

    /**
     * Übernimmt die nächste Spielseite, erhöht die Zugnummer und setzt die Frist für den nächsten Schuss.
     *
     * @param naechsteSeite Seite, die als Nächstes am Zug ist
     * @param jetzt aktueller Zeitpunkt in Nanosekunden
     */
    void aktualisiereNachSchuss(Spielseite naechsteSeite, long jetzt)
    {
        aktiveSeite = naechsteSeite;
        zugnummer++;
        frist = jetzt + schussintervall;
    }

    /**
     *
     * @param jetzt aktueller Zeitpunkt in Nanosekunden
     */
    long restzeitMillis(long jetzt)
    {
        return Math.max(0, Math.ceilDiv(frist - jetzt, NANOS_PRO_MILLISEKUNDE));
    }

    /**
     *
     * @param jetzt aktueller Zeitpunkt in Nanosekunden
     */
    long gefechtsdauerMillis(long jetzt)
    {
        return TimeUnit.NANOSECONDS.toMillis(jetzt - gefechtBegonnenUm);
    }
}
