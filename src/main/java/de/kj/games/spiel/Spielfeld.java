package de.kj.games.spiel;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

import de.kj.games.spiel.Nation.Schiff;

/**
 * Verwaltet die Schiffsaufstellung und Schussmarkierungen einer Spielseite.
 * Prüft Platzierungen, wertet Schüsse auf das Feld aus und stellt sichtbare Felder bereit.
 */
public final class Spielfeld
{
    public static final int GROESSE = 10;
    private static final int FELDER = GROESSE * GROESSE;

    private final PlatziertesSchiff[] schiffe = new PlatziertesSchiff[FELDER];
    private final boolean[] beschossen = new boolean[FELDER];
    private final List<PlatziertesSchiff> versenkteSchiffe = new ArrayList<>();
    private final List<Schiff> flotte;
    private final PlatziertesSchiff[] platzierteSchiffe;

    /**
     *
     * @param flotte Schiffe der Flotte
     */
    Spielfeld(List<Schiff> flotte)
    {
        this.flotte = flotte;
        this.platzierteSchiffe = new PlatziertesSchiff[flotte.size()];
    }

    /**
     * Probiert gültige Positionen für die noch fehlenden Schiffe in zufälliger Reihenfolge. Nimmt
     * Platzierungen zurück, wenn sich die Flotte damit nicht vervollständigen lässt.
     */
    private boolean versucheFlotteZufaelligZuVervollstaendigen(int schiffsindex)
    {
        while (schiffsindex < platzierteSchiffe.length && platzierteSchiffe[schiffsindex] != null) schiffsindex++;
        if (schiffsindex == platzierteSchiffe.length) return true;

        int laenge = flotte.get(schiffsindex).laenge();
        List<Schiffsplatzierung> moeglichePlatzierungen = new ArrayList<>();
        for (Ausrichtung ausrichtung : Ausrichtung.values())
        {
            IntStream.range(0, FELDER)
                    .mapToObj(feld -> new Schiffsplatzierung(feld, ausrichtung, laenge))
                    .filter(this::istPlatzierungZulaessig)
                    .forEach(moeglichePlatzierungen::add);
        }
        Collections.shuffle(moeglichePlatzierungen, ThreadLocalRandom.current());
        for (Schiffsplatzierung platzierung : moeglichePlatzierungen)
        {
            platziereSchiff(schiffsindex, new Platzierungswunsch(platzierung.startfeld(), platzierung.ausrichtung()));
            if (versucheFlotteZufaelligZuVervollstaendigen(schiffsindex + 1)) return true;
            entferneSchiff(schiffsindex);
        }
        return false;
    }

    /**
     * Prüft die Platzierung und trägt das Schiff sowohl in der Flottenliste als auch auf allen belegten
     * Feldern ein.
     *
     * @param schiffsindex Index des Schiffes in der Flotte
     * @param platzierungswunsch Startfeld und Ausrichtung der Platzierung
     */
    boolean platziereSchiff(int schiffsindex, Platzierungswunsch platzierungswunsch)
    {
        if (schiffsindex < 0 || schiffsindex >= platzierteSchiffe.length || platzierteSchiffe[schiffsindex] != null)
            return false;
        Schiff typ = flotte.get(schiffsindex);
        Schiffsplatzierung platzierung = new Schiffsplatzierung(platzierungswunsch.startfeld(), platzierungswunsch.ausrichtung(), typ.laenge());
        if (!istPlatzierungZulaessig(platzierung)) return false;
        PlatziertesSchiff schiff = new PlatziertesSchiff(typ, platzierung);
        for (int i = 0; i < typ.laenge(); i++) schiffe[platzierung.feld(i)] = schiff;
        platzierteSchiffe[schiffsindex] = schiff;
        return true;
    }

    /**
     *
     * @param schiffsindex Index des Schiffes in der Flotte
     */
    boolean entferneSchiff(int schiffsindex)
    {
        if (schiffsindex < 0 || schiffsindex >= platzierteSchiffe.length || platzierteSchiffe[schiffsindex] == null)
            return false;
        PlatziertesSchiff schiff = platzierteSchiffe[schiffsindex];
        for (int versatz = 0; versatz < schiff.platzierung.laenge(); versatz++)
        {
            schiffe[schiff.platzierung.feld(versatz)] = null;
        }
        platzierteSchiffe[schiffsindex] = null;
        return true;
    }

    int anzahlPlatzierterSchiffe()
    {
        return (int) Arrays.stream(platzierteSchiffe).filter(Objects::nonNull).count();
    }

    List<Schiffsposition> platzierteFlotte()
    {
        return Arrays.stream(platzierteSchiffe)
                .filter(Objects::nonNull)
                .map(PlatziertesSchiff::alsPlatzierung)
                .toList();
    }

    /** Liefert Länge und Trefferzahl aller tatsächlich platzierten Schiffe für die Punktewertung. */
    List<Punktewertung.Schiffszustand> schiffszustaende()
    {
        return Arrays.stream(platzierteSchiffe)
                .filter(Objects::nonNull)
                .map(schiff -> new Punktewertung.Schiffszustand(schiff.schiff.laenge(), schiff.treffer))
                .toList();
    }

    List<Schiffsposition> verbleibendeFlotte()
    {
        return Arrays.stream(platzierteSchiffe).filter(schiff -> schiff != null && !versenkteSchiffe.contains(schiff))
                .map(PlatziertesSchiff::alsPlatzierung).toList();
    }

    /**
     * Ermittelt für die Aufstellungsansicht je Schiff den Platzierungsstatus und die zulässigen
     * Startfelder für beide Ausrichtungen.
     */
    List<Aufstellungsoption> schiffeFuerAufstellung()
    {
        return IntStream.range(0, flotte.size()).mapToObj(schiffsindex ->
        {
            Schiff typ = flotte.get(schiffsindex);
            boolean istPlatziert = platzierteSchiffe[schiffsindex] != null;
            return new Aufstellungsoption(typ, istPlatziert,
                    istPlatziert ? "" : gueltigeStartfelder(Ausrichtung.HORIZONTAL, typ.laenge()),
                    istPlatziert ? "" : gueltigeStartfelder(Ausrichtung.VERTICAL, typ.laenge()));
        }).toList();
    }

    /**
     * Kodiert für die gegebene Ausrichtung und Länge jedes Spielfeld als gültiges ({@code 1}) oder
     * ungültiges ({@code 0}) Startfeld.
     */
    private String gueltigeStartfelder(Ausrichtung ausrichtung, int laenge)
    {
        StringBuilder startfelder = new StringBuilder(FELDER);
        for (int feld = 0; feld < FELDER; feld++)
        {
            startfelder.append(istPlatzierungZulaessig(new Schiffsplatzierung(feld, ausrichtung, laenge)) ? '1' : '0');
        }
        return startfelder.toString();
    }

    private boolean istPlatzierungZulaessig(Schiffsplatzierung platzierung)
    {
        return platzierung.passtAufSpielfeld() && Arrays.stream(platzierteSchiffe)
                .allMatch(schiff -> schiff == null || platzierung.istVertraeglichMitAnderemSchiff(schiff.platzierung));
    }

    /**
     * Prüft, ob innerhalb eines Abstands von höchstens zwei Zeilen und zwei Spalten ein Schiffsfeld liegt.
     *
     * @param feld betroffenes Feld
     */
    boolean istSchiffInDerNaehe(int feld)
    {
        int zeile = feld / GROESSE;
        int spalte = feld % GROESSE;
        for (int nachbarzeile = Math.max(0, zeile - 2); nachbarzeile <= Math.min(GROESSE - 1, zeile + 2); nachbarzeile++)
        {
            for (int nachbarspalte = Math.max(0, spalte - 2); nachbarspalte <= Math.min(GROESSE - 1, spalte + 2); nachbarspalte++)
            {
                if (schiffe[nachbarzeile * GROESSE + nachbarspalte] != null) return true;
            }
        }
        return false;
    }

    /**
     * Ermittelt die sichtbaren Zustände aller Felder. Nicht sichtbare Schiffe und Wasserschüsse erscheinen
     * als unbekannt.
     *
     * @param schiffeAufdecken ob Schiffe sichtbar sein sollen
     * @param wasserAnzeigen Prädikat für sichtbare Wasserfelder
     */
    List<Feldzustand> sichtbareFelder(boolean schiffeAufdecken, IntPredicate wasserAnzeigen)
    {
        List<Feldzustand> felder = new ArrayList<>(FELDER);
        for (int i = 0; i < FELDER; i++)
        {
            if (beschossen[i])
            {
                felder.add(schiffe[i] != null ? Feldzustand.TREFFER : wasserAnzeigen.test(i) ? Feldzustand.WASSER : Feldzustand.UNBEKANNT);
            }
            else
            {
                felder.add(schiffeAufdecken && schiffe[i] != null ? Feldzustand.SCHIFF : Feldzustand.UNBEKANNT);
            }
        }
        return felder;
    }

    /**
     * Beschreibt den sichtbaren Zustand eines Spielfelds aus Sicht eines Spielers.
     * AI generated
     */
    public enum Feldzustand
    {
        UNBEKANNT('.'),
        SCHIFF('s'),
        TREFFER('t'),
        WASSER('w');

        private final char zeichen;

        Feldzustand(char zeichen)
        {
            this.zeichen = zeichen;
        }

        public char getChar()
        {
            return zeichen;
        }
    }

    /**
     * Ergänzt fehlende Schiffe in zufälliger Reihenfolge. Gibt nur dann true zurück, wenn die Flotte
     * vollständig aufgestellt ist; andernfalls bleiben die zuvor vorhandenen Platzierungen erhalten.
     */
    boolean versucheFlotteZufaelligZuVervollstaendigen()
    {
        return versucheFlotteZufaelligZuVervollstaendigen(0);
    }

    /**
     *
     * @param feld betroffenes Feld
     */
    boolean istWasser(int feld)
    {
        return schiffe[feld] == null;
    }

    int anzahlVersenkterSchiffe()
    {
        return versenkteSchiffe.size();
    }

    List<Schiffsposition> versenkteFlotte()
    {
        return versenkteSchiffe.stream().map(PlatziertesSchiff::alsPlatzierung).toList();
    }

    /**
     * Markiert das Feld als beschossen und unterscheidet Wasser, Treffer, Wiederholung und Versenkung.
     * Bei einer Versenkung enthält das Ergebnis Typ und Lage des Schiffs.
     *
     * @param feld betroffenes Feld
     */
    Schusswirkung beschiessen(int feld)
    {
        PlatziertesSchiff schiff = schiffe[feld];
        boolean ersterSchuss = !beschossen[feld];
        beschossen[feld] = true;
        if (schiff == null) return new Schusswirkung(Ergebnis.WATER, null);
        if (!ersterSchuss) return new Schusswirkung(Ergebnis.REPEAT, null);
        if (++schiff.treffer == schiff.schiff.laenge())
        {
            versenkteSchiffe.add(schiff);
            return new Schusswirkung(Ergebnis.SUNK, schiff.alsPlatzierung());
        }
        return new Schusswirkung(Ergebnis.HIT, null);
    }

    /**
     * Kennzeichnet die Auswirkung eines Schusses auf das Zielfeld.
     */
    enum Ergebnis
    {
        WATER,
        HIT,
        REPEAT,
        SUNK
    }

    /**
     * Enthält das Ergebnis eines Schusses und bei einer Versenkung Typ und Lage des Schiffs.
     */
    record Schusswirkung(Ergebnis ergebnis, Schiffsposition versenktesSchiff)
    {
    }

    /**
     * Beschreibt den Typ und die Lage eines platzierten Schiffs.
     */
    public record Schiffsposition(Schiff typ, Schiffsplatzierung platzierung)
    {
    }

    /**
     * Enthält den Aufstellungsstatus eines Schiffs und die zulässigen Startfelder je Ausrichtung.
     */
    public record Aufstellungsoption(Schiff typ, boolean platziert, String horizontal, String vertikal)
    {
    }

    /**
     * Verbindet den Typ eines platzierten Schiffs mit seiner Position und der Zahl seiner Treffer.
     */
    private static final class PlatziertesSchiff
    {
        private final Schiff schiff;
        private final Schiffsplatzierung platzierung;
        private int treffer;

        private PlatziertesSchiff(Schiff typ, Schiffsplatzierung platzierung)
        {
            this.schiff = typ;
            this.platzierung = platzierung;
        }

        private Schiffsposition alsPlatzierung()
        {
            return new Schiffsposition(schiff, platzierung);
        }
    }
}
