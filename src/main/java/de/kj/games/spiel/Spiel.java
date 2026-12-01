package de.kj.games.spiel;


import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntPredicate;
import java.util.random.RandomGenerator;

import de.kj.games.spiel.SpielzustandJson.Wiedergabeansicht;
import de.kj.games.spiel.SpielzustandJson.Schussansicht;
import de.kj.games.spiel.Nation.Schiff;
import de.kj.games.spiel.Spielfeld.Ergebnis;
import de.kj.games.spiel.Spielfeld.Schiffsposition;

/**
 * Verwaltet den Zustand einer Einzel- oder Mehrspielerpartie von der Flottenaufstellung bis zum Ergebnis.
 * Wendet die Spielregeln an und stellt den für den jeweiligen Spieler sichtbaren Zustand bereit.
 */
public final class Spiel
{
    private static final int FELDER = Spielfeld.GROESSE * Spielfeld.GROESSE;
    private final Schwierigkeitsgrad schwierigkeitsgrad;
    private final Spieler gastgeber;
    private final Spieler gast;
    private final boolean mehrspieler;
    private final Zugsteuerung zugsteuerung;
    private ComputerZielsuche computer;
    private boolean gestartet;
    private boolean beendet;
    private Spielseite sieger;
    private Schuss letzterSchuss;
    private final List<WiedergabeTreffer> wiedergabeTreffer = new ArrayList<>();
    private long schussnummer;

    /**
     * Erstellt ein Einzelspiel.
     *
     * @param stufe Schwierigkeitsgrad des Computers
     */
    public Spiel(Schwierigkeitsgrad stufe)
    {
        this(stufe, "", null, 0);
    }

    /**
     * Erstellt eine Partie.
     *
     * @param stufe Schwierigkeitsgrad der Partie
     * @param gastgebername Name des Gastgebers
     * @param gastname Name des Gastes; {@code null} für ein Einzelspiel
     * @param zeitpunkt Beginn der Aufstellungsfrist in Nanosekunden
     */
    public Spiel(Schwierigkeitsgrad stufe, String gastgebername, String gastname, long zeitpunkt)
    {
        this.schwierigkeitsgrad = stufe;
        this.mehrspieler = gastname != null;
        this.gastgeber = new Spieler(gastgebername, stufe, Nation.DEUTSCHLAND);
        this.gast = new Spieler(gastname, stufe, mehrspieler ? Nation.DEUTSCHLAND : Nation.zufaelligeNation());
        this.zugsteuerung = new Zugsteuerung(mehrspieler, zeitpunkt);
    }

    public boolean istMehrspieler()
    {
        return mehrspieler;
    }

    /** Liefert die Punkte einer Spielseite nach Spielende.
     * @param spielseite zu bewertende Seite
     */
    public int punkte(Spielseite spielseite)
    {
        if (!beendet) throw new IllegalStateException("Die Partie ist noch nicht beendet.");
        return punkte(spielseite, schwierigkeitsgrad);
    }

    private int punkte(Spielseite spielseite, Schwierigkeitsgrad stufe)
    {
        Spieler seite = spieler(spielseite);
        Spieler gegner = spieler(spielseite.andereSeite());
        var daten = new Punktewertung.Daten(seite.abgegebeneSchuesse, seite.treffer, sieger == spielseite,
                stufe);
        return Punktewertung.berechne(daten, seite.spielfeld.schiffszustaende(), gegner.spielfeld.schiffszustaende());
    }

    /** Gibt an, ob die Partie beendet ist. */
    public boolean istBeendet()
    {
        return beendet;
    }

    /** Liefert den Namen einer Spielseite.
     * @param spielseite angefragte Seite
     */
    public String spielername(Spielseite spielseite)
    {
        return spieler(spielseite).name;
    }

    /** Liefert die Bezeichnung der gewählten Schwierigkeitsstufe. */
    public String schwierigkeitsbezeichnung()
    {
        return schwierigkeitsgrad.bezeichnung;
    }

    private Spieler spieler(Spielseite spielseite)
    {
        return spielseite == Spielseite.GASTGEBER ? gastgeber : gast;
    }

    /**
     * Wechselt vor der Bereitschaftsmeldung die Nation eines Spielers. Ein Wechsel erstellt ein neues Spielfeld
     * für die gewählte Flotte und verwirft die bisherige Aufstellung.
     *
     * @param spielseite Seite des Spielers
     * @param nation gewählte Nation
     */
    public boolean waehleNation(Spielseite spielseite, Nation nation)
    {
        Spieler spieler = spieler(spielseite);
        if (gestartet || spieler.bereit) return false;
        if (spieler.nation != nation)
        {
            spieler.nation = nation;
            spieler.spielfeld = new Spielfeld(nation.flotte);
        }
        return true;
    }

    /**
     * Platziert ein Schiff.
     *
     * @param spielseite Seite des Spielers
     * @param schiffsindex Index des Schiffes in der Flotte
     * @param platzierungswunsch Startfeld und Ausrichtung der Platzierung
     */
    public boolean platziereSchiff(Spielseite spielseite, int schiffsindex, Platzierungswunsch platzierungswunsch)
    {
        Spieler spieler = spieler(spielseite);
        return !gestartet && !spieler.bereit && spieler.spielfeld.platziereSchiff(schiffsindex, platzierungswunsch);
    }

    /**
     * Entfernt ein Schiff.
     *
     * @param spielseite Seite des Spielers
     * @param schiffsindex Index des Schiffes in der Flotte
     */
    public boolean entferneSchiff(Spielseite spielseite, int schiffsindex)
    {
        Spieler spieler = spieler(spielseite);
        return !gestartet && !spieler.bereit && spieler.spielfeld.entferneSchiff(schiffsindex);
    }

    /**
     * Ergänzt die fehlenden Schiffe per Zufall oder ersetzt die gesamte Aufstellung. Übernimmt eine neue
     * Aufstellung nur, wenn die Flotte vollständig platziert werden kann.
     *
     * @param spielseite Seite des Spielers
     * @param alleErsetzen ob die gesamte Aufstellung ersetzt wird
     */
    public boolean stelleZufaelligAuf(Spielseite spielseite, boolean alleErsetzen)
    {
        Spieler spieler = spieler(spielseite);
        if (gestartet || spieler.bereit) return false;
        Spielfeld spielfeld = alleErsetzen ? new Spielfeld(spieler.nation.flotte) : spieler.spielfeld;
        if (!spielfeld.versucheFlotteZufaelligZuVervollstaendigen()) return false;
        spieler.spielfeld = spielfeld;
        return true;
    }

    /**
     * Meldet einen Spieler mit vollständiger Aufstellung als bereit. Im Mehrspielermodus beginnt das Gefecht
     * nach der Bereitschaftsmeldung beider Spieler, im Einzelspiel nach dem Aufstellen der Computerflotte.
     *
     * @param spielseite Seite des bereiten Spielers
     * @param zeitpunkt Zeitpunkt der Bereitschaftsmeldung in Nanosekunden
     */
    public boolean starte(Spielseite spielseite, long zeitpunkt)
    {
        if (gestartet) return true;
        Spieler spieler = spieler(spielseite);
        if (spieler.spielfeld.anzahlPlatzierterSchiffe() != spieler.nation.flotte.size()) return false;
        spieler.bereit = true;
        if (mehrspieler)
        {
            if (gastgeber.bereit && gast.bereit) beginneGefecht(zeitpunkt);
        }
        else
        {
            if (!gast.spielfeld.versucheFlotteZufaelligZuVervollstaendigen())
                throw new IllegalStateException("Computerflotte kann nicht platziert werden");
            computer = new ComputerZielsuche(gastgeber.nation.flotte.stream()
                    .map(Schiff::laenge)
                    .toList(), schwierigkeitsgrad);
            beginneGefecht(zeitpunkt);
        }
        return true;
    }

    /**
     * Startet das Gefecht und setzt die erste Zugfrist. Hat mindestens eine Seite kein Schiff platziert, endet
     * die Partie sofort.
     */
    private void beginneGefecht(long zeitpunkt)
    {
        gestartet = true;
        zugsteuerung.beginneGefecht(zeitpunkt);
        boolean gastgeberOhneSchiffe = gastgeber.spielfeld.anzahlPlatzierterSchiffe() == 0;
        boolean gastOhneSchiffe = gast.spielfeld.anzahlPlatzierterSchiffe() == 0;
        if (gastgeberOhneSchiffe || gastOhneSchiffe)
        {
            beendet = true;
            if (gastgeberOhneSchiffe != gastOhneSchiffe)
                sieger = gastgeberOhneSchiffe ? Spielseite.GAST : Spielseite.GASTGEBER;
        }
    }

    /**
     * Verarbeitet abgelaufene Aufstellungs- und Zugfristen im Mehrspielermodus. Überspringt bei Bedarf mehrere
     * abgelaufene Züge in einem Aufruf.
     *
     * @param zeitpunkt aktueller Zeitpunkt in Nanosekunden
     */
    public void verarbeiteFristen(long zeitpunkt)
    {
        if (!mehrspieler || beendet) return;
        if (!gestartet && zugsteuerung.fristAbgelaufen(zeitpunkt)) beginneGefecht(zugsteuerung.getFrist());
        if (gestartet && !beendet) zugsteuerung.ueberspringeAbgelaufeneZuege(zeitpunkt);
    }

    /**
     * Führt einen zulässigen Schuss aus und aktualisiert das Wasserschussgedächtnis. Im Mehrspielermodus muss
     * die übermittelte Zugnummer zum aktuellen Zug passen.
     *
     * @param spielseite Seite des Schützen
     * @param feld Zielfeld
     * @param erwarteteZugnummer erwartete Nummer des aktuellen Zuges
     * @param zeitpunkt Zeitpunkt des Schusses in Nanosekunden
     */
    public boolean spielerschuss(Spielseite spielseite, int feld, long erwarteteZugnummer, long zeitpunkt)
    {
        if (!gestartet || beendet || zugsteuerung.getAktiveSeite() != spielseite || feld < 0 || feld >= FELDER
                || (mehrspieler && erwarteteZugnummer != zugsteuerung.getZugnummer())) return false;
        Schuss schuss = schiessen(spielseite, feld, zeitpunkt);
        if (schuss.ergebnis() == Ergebnis.WATER)
        {
            spieler(spielseite).wasserschussHistorie.fuegeHinzu(feld, ThreadLocalRandom.current());
        }
        return true;
    }

    /**
     * Führt den nächsten Computerschuss im Einzelspiel aus, sobald der Computer am Zug und seine Wartezeit
     * abgelaufen ist.
     *
     * @param zeitpunkt aktueller Zeitpunkt in Nanosekunden
     */
    public boolean computerschuss(long zeitpunkt)
    {
        if (mehrspieler || !gestartet || beendet || zugsteuerung.getAktiveSeite() != Spielseite.GAST
                || computerWartezeitMillis(zeitpunkt) > 0) return false;
        computerschussAusfuehren(Spielseite.GAST, computer, ThreadLocalRandom.current(), zeitpunkt);
        return true;
    }

    /**
     * Lässt die Zielsuche ein Feld wählen, wertet den Schuss aus und meldet das Ergebnis an die Zielsuche
     * zurück.
     */
    private void computerschussAusfuehren(Spielseite schuetze, ComputerZielsuche zielsuche, RandomGenerator zufallsgenerator, long zeitpunkt)
    {
        Spielfeld zielSpielfeld = spieler(schuetze.andereSeite()).spielfeld;
        int feld = zielsuche.waehleZiel(zufallsgenerator, zielSpielfeld::istWasser);
        Schuss schuss = schiessen(schuetze, feld, zeitpunkt);
        boolean istTreffer = schuss.ergebnis() != Ergebnis.WATER;
        Schiffsposition versenkt = schuss.versenktesSchiff();
        Schussergebnis ergebnis = new Schussergebnis(feld, istTreffer,
                versenkt == null ? null : versenkt.platzierung());
        zielsuche.schussergebnisMerken(ergebnis, zufallsgenerator);
    }

    /**
     * Simuliert ein Duell mit identischen Flottenaufstellungen und unabhängig gewählten Schwierigkeitsstufen.
     * Gibt bei Erreichen des Schusslimits ohne Sieger ein Ergebnis ohne Punkte zurück.
     *
     * @param gastgeberStufe Schwierigkeitsgrad des Gastgebers
     * @param gastStufe Schwierigkeitsgrad des Gastes
     * @param flotte Schiffe der Flotte
     * @param zufallsgenerator Zufallsquelle für die Auswahl
     * @param schusslimit maximale Anzahl von Schüssen
     */
    static ComputerduellErgebnis spieleComputerduell(Schwierigkeitsgrad gastgeberStufe, Schwierigkeitsgrad gastStufe, List<Schiffsplatzierung> flotte,
                                          RandomGenerator zufallsgenerator, int schusslimit)
    {
        Spiel spiel = new Spiel(gastgeberStufe, gastgeberStufe.bezeichnung, gastStufe.bezeichnung, 0);
        for (Spielseite spielseite : Spielseite.values())
        {
            List<Schiff> schiffstypen = spiel.spieler(spielseite).nation.flotte;
            if (flotte.size() != schiffstypen.size()) throw new IllegalArgumentException("Unvollstaendige Flotte");
            for (int schiffsindex = 0; schiffsindex < flotte.size(); schiffsindex++)
            {
                Schiffsplatzierung platzierung = flotte.get(schiffsindex);
                if (platzierung.laenge() != schiffstypen.get(schiffsindex).laenge()
                        || !spiel.platziereSchiff(spielseite, schiffsindex,
                                new Platzierungswunsch(platzierung.startfeld(), platzierung.ausrichtung())))
                {
                    throw new IllegalArgumentException("Ungueltige Platzierung fuer Schiff " + schiffsindex);
                }
            }
            spiel.starte(spielseite, 0);
        }
        List<Integer> schiffslaengen = flotte.stream().map(Schiffsplatzierung::laenge).toList();
        ComputerZielsuche gastgeberZielsuche = new ComputerZielsuche(schiffslaengen, gastgeberStufe);
        ComputerZielsuche gastZielsuche = new ComputerZielsuche(schiffslaengen, gastStufe);
        for (int schuss = 0; schuss < schusslimit && !spiel.beendet; schuss++)
        {
            Spielseite amZug = spiel.zugsteuerung.getAktiveSeite();
            spiel.computerschussAusfuehren(amZug, amZug == Spielseite.GASTGEBER ? gastgeberZielsuche : gastZielsuche, zufallsgenerator, 0);
        }
        if (!spiel.beendet) return new ComputerduellErgebnis(null, null, null);
        return new ComputerduellErgebnis(spiel.sieger, spiel.punkte(Spielseite.GASTGEBER, gastgeberStufe),
                spiel.punkte(Spielseite.GAST, gastStufe));
    }

    /**
     * Enthält Sieger und Punkte der beiden Seiten eines simulierten Computerduells.
     *
     * @param sieger siegreiche Seite oder {@code null} bei unvollständiger Partie
     * @param gastgeberPunkte Punkte des Gastgebers oder {@code null}
     * @param gastPunkte Punkte des Gastes oder {@code null}
     *
     * AI generated
     */
    record ComputerduellErgebnis(Spielseite sieger, Integer gastgeberPunkte, Integer gastPunkte) {}

    /**
     * Ermittelt die verbleibende Wartezeit bis zum Computerschuss.
     *
     * @param zeitpunkt aktueller Zeitpunkt in Nanosekunden
     */
    public long computerWartezeitMillis(long zeitpunkt)
    {
        return !mehrspieler && gestartet && !beendet && zugsteuerung.getAktiveSeite() == Spielseite.GAST
                ? zugsteuerung.restzeitMillis(zeitpunkt) : 0;
    }

    /**
     * Wertet den Schuss aus und aktualisiert Zug, Frist und gegebenenfalls den Sieger. Erfasst neue Treffer und
     * Versenkungen für die spätere Wiedergabe.
     */
    private Schuss schiessen(Spielseite schuetze, int feld, long zeitpunkt)
    {
        Spielfeld zielSpielfeld = spieler(schuetze.andereSeite()).spielfeld;
        var wirkung = zielSpielfeld.beschiessen(feld);
        Ergebnis ergebnis = wirkung.ergebnis();
        if (ergebnis == Ergebnis.SUNK
                && zielSpielfeld.anzahlVersenkterSchiffe() == zielSpielfeld.anzahlPlatzierterSchiffe())
        {
            sieger = schuetze;
            beendet = true;
        }
        Spieler angreifer = spieler(schuetze);
        angreifer.abgegebeneSchuesse++;
        if (ergebnis == Ergebnis.HIT || ergebnis == Ergebnis.SUNK)
        {
            angreifer.treffer++;
            wiedergabeTreffer.add(new WiedergabeTreffer(schuetze.andereSeite(), feld, zugsteuerung.gefechtsdauerMillis(zeitpunkt),
                    ergebnis == Ergebnis.SUNK));
        }
        letzterSchuss = new Schuss(++schussnummer, schuetze, feld, ergebnis, wirkung.versenktesSchiff());
        Spielseite naechsteSeite = ergebnis == Ergebnis.WATER ? schuetze.andereSeite() : zugsteuerung.getAktiveSeite();
        zugsteuerung.aktualisiereNachSchuss(naechsteSeite, zeitpunkt);
        return letzterSchuss;
    }

    /**
     * Stellt die sichtbaren Daten aus Sicht eines Spielers zusammen und übergibt sie zur JSON-Ausgabe.
     *
     * @param sitzungsId Kennung der Sitzung des Betrachters
     * @param spielseite Seite des Betrachters
     * @param zeitpunkt aktueller Zeitpunkt in Nanosekunden
     */
    public String spielzustand(String sitzungsId, Spielseite spielseite, long zeitpunkt)
    {
        Spieler betrachter = spieler(spielseite);
        Spieler gegner = spieler(spielseite.andereSeite());
        var stammdaten = new SpielzustandJson.Stammdaten(sitzungsId, schwierigkeitsgrad.bezeichnung, mehrspieler ? "HUMAN" : "COMPUTER",
                betrachter.name, mehrspieler ? gegner.name : "Computer",
                mehrspieler && !beendet ? zugsteuerung.restzeitMillis(zeitpunkt) : null);
        if (!gestartet)
        {
            return SpielzustandJson.aufstellung(stammdaten, new SpielzustandJson.Aufstellung(betrachter.nation.name(),
                    betrachter.spielfeld.sichtbareFelder(true, feld -> true), betrachter.bereit, betrachter.spielfeld.schiffeFuerAufstellung(),
                    betrachter.spielfeld.platzierteFlotte()));
        }
        return SpielzustandJson.gefecht(stammdaten, gefechtsansicht(spielseite, betrachter, gegner, zeitpunkt));
    }

    /**
     * Filtert Flotten, Wasserschüsse und Wiedergabedaten nach den Sichtbarkeitsregeln des Gefechts.
     */
    private SpielzustandJson.Gefecht gefechtsansicht(Spielseite spielseite, Spieler betrachter, Spieler gegner, long zeitpunkt)
    {
        IntPredicate wasserAnzeigen = betrachter.spielfeld::istSchiffInDerNaehe;
        Spielfeld gegnerischesSpielfeld = gegner.spielfeld;
        boolean gegnerAufdecken = beendet && sieger == spielseite.andereSeite();
        List<Schiffsposition> versenkteSchiffe = gegnerischesSpielfeld.versenkteFlotte();
        List<Schiffsposition> aufgedeckteSchiffe = gegnerAufdecken ? gegnerischesSpielfeld.verbleibendeFlotte() : List.of();
        int unbekannteSchiffe = gegnerAufdecken ? 0 : gegnerischesSpielfeld.anzahlPlatzierterSchiffe() - gegnerischesSpielfeld.anzahlVersenkterSchiffe();
        List<Wiedergabeansicht> wiedergabe = beendet ? wiedergabeTreffer.stream()
                .map(treffer -> treffer.ansichtFuer(spielseite))
                .toList() : List.of();
        return new SpielzustandJson.Gefecht(betrachter.nation.bezeichnung, betrachter.spielfeld.sichtbareFelder(true, wasserAnzeigen),
                gegnerischesSpielfeld.sichtbareFelder(gegnerAufdecken, betrachter.wasserschussHistorie::istWasserschussGemerkt),
                relativeSeite(zugsteuerung.getAktiveSeite(), spielseite),
                sieger == null ? null : relativeSeite(sieger, spielseite), beendet,
                zugsteuerung.getZugnummer(), betrachter.abgegebeneSchuesse, betrachter.treffer, gegner.abgegebeneSchuesse, gegner.treffer,
                betrachter.spielfeld.platzierteFlotte(), versenkteSchiffe, aufgedeckteSchiffe, sieger == null ? null : spieler(sieger).nation.laendercode,
                unbekannteSchiffe, computerWartezeitMillis(zeitpunkt), letzterSichtbarerSchuss(spielseite, wasserAnzeigen), wiedergabe,
                beendet ? punkte(spielseite) : null, beendet ? punkte(spielseite.andereSeite()) : null);
    }

    private Schussansicht letzterSichtbarerSchuss(Spielseite betrachter, IntPredicate wasserAnzeigen)
    {
        if (letzterSchuss == null) return null;
        boolean feldAnzeigen = letzterSchuss.schuetze() == betrachter || letzterSchuss.ergebnis() != Ergebnis.WATER
                || wasserAnzeigen.test(letzterSchuss.feld());
        Schiffsposition versenkt = letzterSchuss.versenktesSchiff();
        return new Schussansicht(letzterSchuss.nummer(), relativeSeite(letzterSchuss.schuetze(), betrachter),
                feldAnzeigen ? letzterSchuss.feld() : null, letzterSchuss.ergebnis()
                .name(), versenkt == null ? null : versenkt.typ());
    }

    private String relativeSeite(Spielseite spielseite, Spielseite betrachter)
    {
        if (spielseite == betrachter) return "PLAYER";
        return mehrspieler ? "OPPONENT" : "COMPUTER";
    }

    /**
     * Unterscheidet die beiden Seiten einer Partie. Im Einzelspiel belegt der Computer den Gastplatz.
     */
    public enum Spielseite
    {
        GASTGEBER,
        GAST;

        Spielseite andereSeite()
        {
            return this == GASTGEBER ? GAST : GASTGEBER;
        }
    }

    /**
     * Erfasst einen ausgewerteten Schuss für die Spielansicht und die Zielsuche. Bei einer Versenkung enthält
     * er auch Typ und Lage des versenkten Schiffs.
     */
    private record Schuss(long nummer, Spielseite schuetze, int feld, Ergebnis ergebnis,
                          Schiffsposition versenktesSchiff)
    {
    }

    /**
     * Speichert einen Treffer mit Zielfeld und Zeitpunkt seit Gefechtsbeginn für die Wiedergabe nach Spielende.
     */
    private record WiedergabeTreffer(Spielseite zielseite, int feld, long zeitMillis, boolean versenkt)
    {
        /**
         * @param betrachter Seite, aus deren Sicht der Treffer dargestellt wird
         */
        Wiedergabeansicht ansichtFuer(Spielseite betrachter)
        {
            return new Wiedergabeansicht(zielseite == betrachter, feld, zeitMillis, versenkt);
        }
    }

    /**
     * Hält den Zustand einer Spielseite, darunter Nation, Spielfeld, Bereitschaft und Schussstatistik.
     */
    private static final class Spieler
    {
        private final String name;
        private final WasserschussHistorie wasserschussHistorie;
        private Nation nation;
        private Spielfeld spielfeld;
        private boolean bereit;
        private int abgegebeneSchuesse;
        private int treffer;

        private Spieler(String name, Schwierigkeitsgrad stufe, Nation nation)
        {
            this.name = name;
            this.nation = nation;
            this.spielfeld = new Spielfeld(nation.flotte);
            this.wasserschussHistorie = new WasserschussHistorie(stufe.spielerVergesslichkeitsregel);
        }
    }
}
