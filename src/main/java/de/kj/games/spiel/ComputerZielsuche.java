package de.kj.games.spiel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;
import java.util.random.RandomGenerator;

import static de.kj.games.spiel.Spielfeld.GROESSE;

/**
 * Wählt das nächste Schussziel des Computers anhand der bisherigen Schussergebnisse und des Schwierigkeitsgrads.
 * Dabei übernimmt die Klasse folgende Aufgaben:
 * <ul>
 *   <li>Sie merkt sich Treffer und abhängig vom Schwierigkeitsgrad Wasserschüsse sowie versenkte Schiffe.</li>
 *   <li>Sie sucht bei Treffern auf nicht versenkten Schiffen nach passenden weiteren Zielfeldern.</li>
 *   <li>Auf Schwer bewertet sie mögliche Positionen der verbleibenden gegnerischen Schiffe.</li>
 *   <li>Je nach Schwierigkeitsgrad wählt sie gelegentlich absichtlich ein Wasserfeld.</li>
 * </ul>
 */
final class ComputerZielsuche
{
    private final List<Position> positionen = new ArrayList<>();
    private Schiffsbestand verbleibendeSchiffe;
    private final Feldmenge treffer = new Feldmenge();
    private final Feldmenge trefferNichtVersenkterSchiffe = new Feldmenge();
    private final Schwierigkeitsgrad schwierigkeitsgrad;
    private final WasserschussHistorie wasserschussHistorie;
    private final List<Schiffsplatzierung> versenkteSchiffe = new ArrayList<>();

    /**
     * Initialisiert das Wasserschussgedächtnis für die gewählte Stufe. Auf Schwer berechnet der Konstruktor
     * außerdem alle möglichen Positionen für die benötigten Schiffslängen vor.
     *
     * @param schiffslaengen Längen der Schiffe
     * @param schwierigkeitsgrad Schwierigkeitsgrad der Partie
     */
    ComputerZielsuche(List<Integer> schiffslaengen, Schwierigkeitsgrad schwierigkeitsgrad)
    {
        this.schwierigkeitsgrad = schwierigkeitsgrad;
        verbleibendeSchiffe = new Schiffsbestand(schiffslaengen);
        wasserschussHistorie = new WasserschussHistorie(schwierigkeitsgrad.computerGarantierteWasserschuesse, schwierigkeitsgrad.computerVergesslichkeitProzent);
        if (schwierigkeitsgrad != Schwierigkeitsgrad.SCHWER) return;
        for (int laenge : schiffslaengen.stream().distinct().toList())
        {
            for (Ausrichtung ausrichtung : Ausrichtung.values())
            {
                for (int startfeld = 0; startfeld < GROESSE * GROESSE; startfeld++)
                {
                    Schiffsplatzierung platzierung = new Schiffsplatzierung(startfeld, ausrichtung, laenge);
                    if (platzierung.passtAufSpielfeld())
                        positionen.add(new Position(platzierung, platzierung.belegteFelder()));
                }
            }
        }
    }

    /**
     * Speichert das Schussergebnis und aktualisiert die Treffer auf nicht versenkten Schiffen. Auf Schwer wird bei einer Versenkung
     * die tatsächliche Lage des Schiffs für die weitere Zielsuche gespeichert.
     *
     * @param feld betroffenes Feld
     * @param istTreffer ob der Schuss ein Treffer war
     * @param platzierungVersenktesSchiff Platzierung des versenkten Schiffes oder {@code null}
     * @param zufallsgenerator Zufallsquelle für die Auswahl
     */
    void schussergebnisMerken(int feld, boolean istTreffer, Schiffsplatzierung platzierungVersenktesSchiff, RandomGenerator zufallsgenerator)
    {
        if (!istTreffer)
        {
            wasserschussHistorie.fuegeHinzu(feld, zufallsgenerator);
            return;
        }
        treffer.fuegeHinzu(feld);
        if (platzierungVersenktesSchiff == null)
        {
            trefferNichtVersenkterSchiffe.fuegeHinzu(feld);
            return;
        }
        trefferNichtVersenkterSchiffe.entferneAlle(platzierungVersenktesSchiff.belegteFelder());
        if (schwierigkeitsgrad != Schwierigkeitsgrad.SCHWER) return;

        int laengeVersenktesSchiff = platzierungVersenktesSchiff.laenge();
        verbleibendeSchiffe = verbleibendeSchiffe.ohneSchiff(laengeVersenktesSchiff);
        versenkteSchiffe.add(platzierungVersenktesSchiff);
    }

    /**
     * Wählt ein Ziel anhand lokaler Treffer oder einer Bewertung möglicher Schiffspositionen. Das übergebene
     * Prädikat dient ausschließlich dazu, bei der Suche einen gelegentlichen absichtlichen Wasserschuss zu
     * ermöglichen.
     *
     * @param zufallsgenerator Zufallsquelle für die Auswahl
     * @param istWasser Prädikat zur Erkennung von Wasserfeldern
     */
    int waehleZiel(RandomGenerator zufallsgenerator, IntPredicate istWasser)
    {
        if (trefferNichtVersenkterSchiffe.istLeer() && zufallsgenerator.nextInt(100) < schwierigkeitsgrad.absichtlicherWasserschussProzent)
        {
            Feldmenge verfuegbaresWasser = moeglicheZielfelder();
            for (int feld = verfuegbaresWasser.naechstesFeld(0); feld >= 0; feld = verfuegbaresWasser.naechstesFeld(feld + 1))
            {
                if (!istWasser.test(feld)) verfuegbaresWasser.entferne(feld);
            }
            if (!verfuegbaresWasser.istLeer()) return waehleZufaellig(zufallsgenerator, verfuegbaresWasser);
        }
        if (schwierigkeitsgrad != Schwierigkeitsgrad.SCHWER) return waehleLokalesZiel(zufallsgenerator);
        Map<Integer, Feldbewertung> feldbewertungen = bewerteVerbleibendeSchiffe(versenkteSchiffe, trefferNichtVersenkterSchiffe);

        List<Integer> besteFelder = new ArrayList<>();
        int meisteTreffer = 0;
        double besteBewertung = 0;
        for (int feld = 0; feld < GROESSE * GROESSE; feld++)
        {
            if (treffer.enthaelt(feld) || wasserschussHistorie.istWasserschussGemerkt(feld)) continue;
            Feldbewertung bewertung = feldbewertungen.get(feld);
            if (bewertung.hoechsteTrefferzahl() > meisteTreffer || (bewertung.hoechsteTrefferzahl() == meisteTreffer && bewertung.gewichtung() > besteBewertung))
            {
                besteFelder.clear();
                meisteTreffer = bewertung.hoechsteTrefferzahl();
                besteBewertung = bewertung.gewichtung();
            }
            if (bewertung.hoechsteTrefferzahl() == meisteTreffer && bewertung.gewichtung() == besteBewertung)
                besteFelder.add(feld);
        }
        return besteFelder.get(zufallsgenerator.nextInt(besteFelder.size()));
    }

    /**
     * Bevorzugt die Verlängerung einer Trefferreihe und danach Nachbarfelder von Treffern auf nicht versenkten Schiffen. Ohne solche
     * Kandidaten sucht die Methode bevorzugt im Schachbrettmuster.
     */
    private int waehleLokalesZiel(RandomGenerator zufallsgenerator)
    {
        Feldmenge moeglicheFelder = moeglicheZielfelder();
        Feldmenge nachbarfelder = new Feldmenge();
        Feldmenge reihenenden = new Feldmenge();
        for (int trefferFeld = trefferNichtVersenkterSchiffe.naechstesFeld(0); trefferFeld >= 0; trefferFeld = trefferNichtVersenkterSchiffe.naechstesFeld(trefferFeld + 1))
        {
            int zeile = trefferFeld / GROESSE;
            int spalte = trefferFeld % GROESSE;
            fuegeNachbarfelderHinzu(moeglicheFelder, nachbarfelder, reihenenden, spalte > 0 ? trefferFeld - 1 : -1,
                    spalte < GROESSE - 1 ? trefferFeld + 1 : -1);
            fuegeNachbarfelderHinzu(moeglicheFelder, nachbarfelder, reihenenden, zeile > 0 ? trefferFeld - GROESSE : -1,
                    zeile < GROESSE - 1 ? trefferFeld + GROESSE : -1);
        }
        if (!reihenenden.istLeer()) return waehleZufaellig(zufallsgenerator, reihenenden);
        if (!nachbarfelder.istLeer()) return waehleZufaellig(zufallsgenerator, nachbarfelder);

        Feldmenge schachbrett = new Feldmenge();
        for (int feld = moeglicheFelder.naechstesFeld(0); feld >= 0; feld = moeglicheFelder.naechstesFeld(feld + 1))
        {
            if ((feld / GROESSE + feld % GROESSE) % 2 == 0) schachbrett.fuegeHinzu(feld);
        }
        return waehleZufaellig(zufallsgenerator, schachbrett.istLeer() ? moeglicheFelder : schachbrett);
    }

    /**
     * Sammelt Kandidaten beidseits eines Treffers und markiert die Verlängerung einer Trefferreihe, wenn auf
     * der gegenüberliegenden Seite ein weiterer Treffer auf einem nicht versenkten Schiff liegt.
     */
    private void fuegeNachbarfelderHinzu(Feldmenge moeglicheFelder, Feldmenge nachbarfelder, Feldmenge reihenenden, int davor, int danach)
    {
        if (davor >= 0 && moeglicheFelder.enthaelt(davor))
        {
            nachbarfelder.fuegeHinzu(davor);
            if (danach >= 0 && trefferNichtVersenkterSchiffe.enthaelt(danach)) reihenenden.fuegeHinzu(davor);
        }
        if (danach >= 0 && moeglicheFelder.enthaelt(danach))
        {
            nachbarfelder.fuegeHinzu(danach);
            if (davor >= 0 && trefferNichtVersenkterSchiffe.enthaelt(davor)) reihenenden.fuegeHinzu(danach);
        }
    }

    /**
     * Liefert alle Felder außer bekannten Treffern und erinnerten Wasserschüssen. Ein vergessener Wasserschuss
     * kann wieder als Ziel gewählt werden.
     */
    private Feldmenge moeglicheZielfelder()
    {
        Feldmenge moeglicheFelder = wasserschussHistorie.gemerkteWasserschussFelder();
        moeglicheFelder.fuegeAlleHinzu(treffer);
        moeglicheFelder.kehreUm();
        return moeglicheFelder;
    }

    /**
     * Wählt gleichwahrscheinlich eine Feldnummer aus den im Feldmenge markierten Kandidaten. Die Menge muss
     * mindestens ein Feld enthalten.
     */
    private static int waehleZufaellig(RandomGenerator zufallsgenerator, Feldmenge kandidaten)
    {
        int versatz = zufallsgenerator.nextInt(kandidaten.anzahl());
        int feld = kandidaten.naechstesFeld(0);
        for (int i = 0; i < versatz; i++) feld = kandidaten.naechstesFeld(feld + 1);
        return feld;
    }

    /**
     * Bewertet die Felder der verbleibenden Flotte anhand der Lage versenkter Schiffe. Bei Treffern auf nicht
     * versenkten Schiffen zählen nur Positionen, die eine widerspruchsfreie Zuordnung aller Treffer ermöglichen.
     */
    private Map<Integer, Feldbewertung> bewerteVerbleibendeSchiffe(List<Schiffsplatzierung> versenkteSchiffe, Feldmenge zuzuordnendeTreffer)
    {
        Map<Integer, Feldbewertung> feldbewertungen = new HashMap<>();
        for (int feld = 0; feld < GROESSE * GROESSE; feld++) feldbewertungen.put(feld, new Feldbewertung(0, 0));
        List<Zielkandidat> zielkandidaten = new ArrayList<>();
        for (Position position : positionen)
        {
            Schiffsplatzierung platzierung = position.platzierung();
            if (verbleibendeSchiffe.anzahlZurLaenge(platzierung.laenge()) == 0 || wasserschussHistorie.enthaeltWasserschuss(position.felder())
                    || !platzierung.istVertraeglichMitAllen(versenkteSchiffe)) continue;

            if (zuzuordnendeTreffer.istLeer())
            {
                // Bevorzuge Felder mit möglichst vielen zulässigen Schiffspositionen.
                position.felder()
                        .stream()
                        .forEach(feld -> feldbewertungen.compute(feld, (nummer, bisher) ->
                                new Feldbewertung(bisher.hoechsteTrefferzahl(), bisher.gewichtung() + verbleibendeSchiffe.anzahlZurLaenge(platzierung.laenge()))));
            }
            else if (position.felder().ueberschneidetSichMit(zuzuordnendeTreffer))
            {
                Feldmenge abgedeckt = position.felder().kopie();
                abgedeckt.behalteNur(zuzuordnendeTreffer);
                // Ein vollständig getroffenes Schiff wäre bereits versenkt.
                if (abgedeckt.anzahl() < platzierung.laenge())
                    zielkandidaten.add(new Zielkandidat(platzierung, abgedeckt));
            }
        }

        Zuordnung zuordnung = new Zuordnung(zuzuordnendeTreffer, List.of(), verbleibendeSchiffe);
        for (Zielkandidat zielkandidat : zielkandidaten)
        {
            if (kannVerwendetWerden(zielkandidat, zielkandidaten, zuordnung))
            {
                for (int versatz = 0; versatz < zielkandidat.platzierung().laenge(); versatz++)
                {
                    int feld = zielkandidat.platzierung().feld(versatz);
                    feldbewertungen.put(feld, zielkandidat.bewerte(versatz, feldbewertungen.get(feld)));
                }
            }
        }
        return feldbewertungen;
    }

    /**
     * Prüft rekursiv, ob sich Treffer auf nicht versenkten Schiffen mit dem Kandidaten und weiteren passenden
     * Positionen vollständig erklären lassen. Jeder Prüfschritt verwendet eine eigene Zuordnung.
     *
     * @param zielkandidat   die als Nächstes zu prüfende mögliche Schiffsposition mit ihren Treffern
     * @param zielkandidaten mögliche Schiffspositionen für die Zuordnung weiterer Treffer
     * @param zuordnung      der bisherige Stand des Prüfversuchs
     */
    private static boolean kannVerwendetWerden(Zielkandidat zielkandidat, List<Zielkandidat> zielkandidaten,
                                               Zuordnung zuordnung)
    {
        Schiffsplatzierung platzierung = zielkandidat.platzierung();
        if (zuordnung.uebrigeSchiffe().anzahlZurLaenge(platzierung.laenge()) == 0
                || !platzierung.istVertraeglichMitAllen(zuordnung.schiffsplatzierungen())) return false;
        Feldmenge nochNichtZugeordneteTreffer = zuordnung.zuzuordnendeTreffer().ohne(zielkandidat.treffer());
        if (nochNichtZugeordneteTreffer.istLeer()) return true;

        Zuordnung naechsteZuordnung = zuordnung.mit(zielkandidat);
        int naechsterZuzuordnenderTreffer = nochNichtZugeordneteTreffer.naechstesFeld(0);
        // Jeder noch nicht zugeordnete Treffer muss zu einem passenden verbleibenden Schiff gehören.
        for (Zielkandidat naechsterKandidat : zielkandidaten)
        {
            if (naechsterKandidat.treffer().enthaelt(naechsterZuzuordnenderTreffer)
                    && kannVerwendetWerden(naechsterKandidat, zielkandidaten, naechsteZuordnung))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Beschreibt einen Prüfschritt bei der probeweisen Zuordnung von Treffern zu Schiffsplatzierungen.
     *
     * @param zuzuordnendeTreffer  bereits erzielte Treffer auf nicht versenkten Schiffen,
     *                             für die noch eine Schiffsplatzierung gefunden werden muss
     * @param schiffsplatzierungen bereits probeweise zugeordnete Schiffsplatzierungen,
     *                             mit denen weitere Platzierungen verträglich sein müssen
     * @param uebrigeSchiffe       Schiffe, die nach den bisherigen probeweisen Zuordnungen
     *                             für weitere Platzierungen noch übrig sind
     *
     * AI generated
     */
    private record Zuordnung(Feldmenge zuzuordnendeTreffer, List<Schiffsplatzierung> schiffsplatzierungen,
                             Schiffsbestand uebrigeSchiffe)
    {
        Zuordnung
        {
            zuzuordnendeTreffer = zuzuordnendeTreffer.kopie();
            schiffsplatzierungen = List.copyOf(schiffsplatzierungen);
        }

        @Override
        public Feldmenge zuzuordnendeTreffer()
        {
            return zuzuordnendeTreffer.kopie();
        }

        /**
         * Erstellt den nächsten Prüfstand mit der probeweise hinzugefügten Platzierung.
         */
        /**
         * @param kandidat hinzuzufügender Zielkandidat
         */
        Zuordnung mit(Zielkandidat kandidat)
        {
            List<Schiffsplatzierung> neuePlatzierungen = new ArrayList<>(schiffsplatzierungen);
            neuePlatzierungen.add(kandidat.platzierung());
            return new Zuordnung(zuzuordnendeTreffer.ohne(kandidat.treffer()), neuePlatzierungen,
                    uebrigeSchiffe.ohneSchiff(kandidat.platzierung().laenge()));
        }
    }

    /**
     * Enthält die höchste berücksichtigte Trefferzahl und die Gewichtung eines Zielfelds.
     * AI generated
     */
    private record Feldbewertung(int hoechsteTrefferzahl, double gewichtung)
    {
    }

    /**
     * Beschreibt eine mögliche Schiffsposition. Die Feldmenge enthält alle dort belegten Felder und wird mit
     * Wasserschüssen und Treffern auf nicht versenkten Schiffen verglichen sowie zur Bewertung von Zielfeldern
     * verwendet.
     *
     * @param platzierung mögliche Lage des Schiffs
     * @param felder      alle Felder, die das Schiff an dieser Position belegen würde
     */
    private record Position(Schiffsplatzierung platzierung, Feldmenge felder)
    {
    }

    /**
     * Beschreibt eine mögliche Schiffsposition, die mindestens einen Treffer auf einem nicht versenkten Schiff
     * abdeckt. Die Feldmenge enthält diese Treffer und dient ihrer Zuordnung sowie der Bewertung freier Zielfelder.
     *
     * @param platzierung mögliche Lage des Schiffs
     * @param treffer     Treffer auf nicht versenkten Schiffen auf den Feldern dieser Platzierung
     */
    private record Zielkandidat(Schiffsplatzierung platzierung, Feldmenge treffer)
    {
        /**
         * Bewertet freie Felder einer möglichen Schiffsposition vorrangig nach der Zahl der erklärten Treffer.
         * Bei gleicher Trefferzahl erhalten Felder nahe einem Treffer und fast vollständig getroffene Schiffe
         * mehr Gewicht.
         */
        /**
         * @param versatz Position innerhalb der Platzierung
         * @param bisher bisherige Bewertung des Feldes
         */
        Feldbewertung bewerte(int versatz, Feldbewertung bisher)
        {
            int feld = platzierung.feld(versatz);
            int trefferzahl = treffer.anzahl();
            if (treffer.enthaelt(feld) || bisher.hoechsteTrefferzahl() > trefferzahl) return bisher;
            double bisherigeGewichtung = bisher.hoechsteTrefferzahl() == trefferzahl ? bisher.gewichtung() : 0;
            double gewichtung = 1.0 / ((platzierung.laenge() - trefferzahl) * abstandZumTreffer(versatz));
            return new Feldbewertung(trefferzahl, bisherigeGewichtung + gewichtung);
        }

        /**
         * Ermittelt den Abstand des Felds zum nächstgelegenen Treffer dieser Platzierung.
         */
        private int abstandZumTreffer(int versatz)
        {
            int abstand = platzierung.laenge();
            for (int nachbar = 0; nachbar < platzierung.laenge(); nachbar++)
            {
                if (treffer.enthaelt(platzierung.feld(nachbar)))
                    abstand = Math.min(abstand, Math.abs(versatz - nachbar));
            }
            return abstand;
        }
    }
}
