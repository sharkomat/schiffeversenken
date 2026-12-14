<?php

declare(strict_types=1);

/** Wählt Ziele anhand bekannter Treffer, gemerkter Wasserschüsse und der Schwierigkeitsstufe.
 * AI generated
 */
final class ComputerZielsuche
{
    private array $treffer = [];
    private array $offeneTreffer;
    private array $versenkt;
    private array $laengen;

    public function __construct(private readonly Spielfeld $ziel, private readonly array $wasser)
    {
        $this->versenkt = array_map($ziel->position(...), $ziel->versenkteIndizes());
        $sichtbar = $ziel->sichtbareFelder(false, static fn(): bool => false);
        $this->treffer = array_keys(str_split($sichtbar), 't', true);
        $versenkteFelder = array_merge([], ...array_map(
            static fn(Schiffsplatzierung $position): array => $position->felder(),
            $this->versenkt
        ));
        $this->offeneTreffer = array_values(array_diff($this->treffer, $versenkteFelder));
        $this->laengen = array_count_values(array_map(
            static fn(array $schiff): int => $schiff[0],
            $ziel->schiffszustaende()
        ));
        foreach ($this->versenkt as $position)
        {
            $this->laengen[$position->laenge]--;
        }
    }

    /** Wählt gelegentlich absichtlich Wasser und nutzt sonst die stufengerechte Zielsuche. */
    public function waehle(string $stufe, Random\Randomizer $zufall): int
    {
        $frei = array_diff(range(0, 99), $this->treffer, $this->wasser);
        if (!$this->offeneTreffer && $zufall->getInt(0, 99) < Spielregeln::STUFEN[$stufe][3])
        {
            $wasser = array_filter($frei, $this->ziel->istWasser(...));
            if ($wasser)
            {
                return $wasser[$zufall->pickArrayKeys($wasser, 1)[0]];
            }
        }
        $kandidaten = $stufe === 'SCHWER'
            ? $this->besteFelder($frei)
            : $this->lokaleFelder($frei);
        return $kandidaten[$zufall->pickArrayKeys($kandidaten, 1)[0]];
    }

    /** Bevorzugt Trefferreihen, danach Nachbarn und zuletzt Felder im Schachbrettmuster. */
    private function lokaleFelder(array $frei): array
    {
        $nachbarn = [];
        $reihenenden = [];
        foreach ($this->offeneTreffer as $feld)
        {
            foreach ([[1, $feld % 10], [10, intdiv($feld, 10)]] as [$schritt, $achse])
            {
                foreach ([-1, 1] as $richtung)
                {
                    $nachbar = $feld + $richtung * $schritt;
                    if ($achse + $richtung < 0 || $achse + $richtung > 9 || !in_array($nachbar, $frei, true))
                    {
                        continue;
                    }
                    $nachbarn[$nachbar] = $nachbar;
                    if ($achse - $richtung >= 0 && $achse - $richtung <= 9
                        && in_array($feld - $richtung * $schritt, $this->offeneTreffer, true))
                    {
                        $reihenenden[$nachbar] = $nachbar;
                    }
                }
            }
        }
        $schachbrett = array_filter($frei, static fn(int $feld): bool => (intdiv($feld, 10) + $feld % 10) % 2 === 0);
        return $reihenenden ?: ($nachbarn ?: ($schachbrett ?: $frei));
    }

    /** Ermittelt die am stärksten gewichteten freien Felder für die Stufe Schwer. */
    private function besteFelder(array $frei): array
    {
        $bewertungen = array_fill(0, 100, [0, 0.0]);
        $kandidaten = $this->sammleKandidaten($bewertungen);
        foreach ($kandidaten as $kandidat)
        {
            if ($this->zuordenbar($kandidat, $kandidaten, [$this->offeneTreffer, [], $this->laengen]))
            {
                $this->bewerte($kandidat, $bewertungen);
            }
        }
        $beste = max(array_map(static fn(int $feld): array => $bewertungen[$feld], $frei));
        return array_filter($frei, static fn(int $feld): bool => $bewertungen[$feld] === $beste);
    }

    /** Filtert Positionen anhand der versenkten Schiffe und des Wasserschussgedächtnisses. */
    private function sammleKandidaten(array &$bewertungen): array
    {
        $kandidaten = [];
        foreach ($this->laengen as $laenge => $anzahl)
        {
            foreach ($anzahl ? Schiffsplatzierung::moegliche($laenge) : [] as $position)
            {
                $felder = $position->felder();
                if (array_intersect($felder, $this->wasser) || !$position->vertraeglichMitAllen($this->versenkt))
                {
                    continue;
                }
                $treffer = array_intersect($felder, $this->offeneTreffer);
                if (!$this->offeneTreffer)
                {
                    foreach ($felder as $feld)
                    {
                        $bewertungen[$feld][1] += $anzahl;
                    }
                }
                elseif ($treffer && count($treffer) < $laenge)
                {
                    $kandidaten[] = [$position, $treffer];
                }
            }
        }
        return $kandidaten;
    }

    /** Prüft rekursiv, ob alle offenen Treffer zu verträglichen verbleibenden Schiffen passen. */
    private function zuordenbar(array $kandidat, array $kandidaten, array $zuordnung): bool
    {
        [$position, $treffer] = $kandidat;
        [$offen, $positionen, $laengen] = $zuordnung;
        if (!$laengen[$position->laenge] || !$position->vertraeglichMitAllen($positionen))
        {
            return false;
        }
        $offen = array_diff($offen, $treffer);
        if (!$offen)
        {
            return true;
        }
        $positionen[] = $position;
        $laengen[$position->laenge]--;
        $naechster = reset($offen);
        return array_any($kandidaten, fn(array $weiter): bool => in_array($naechster, $weiter[1], true)
            && $this->zuordenbar($weiter, $kandidaten, [$offen, $positionen, $laengen]));
    }

    /** Gewichtet Felder vorrangig nach erklärten Treffern und dann nach Nähe zum Treffer. */
    private function bewerte(array $kandidat, array &$bewertungen): void
    {
        [$position, $treffer] = $kandidat;
        $anzahl = count($treffer);
        foreach ($position->felder() as $versatz => $feld)
        {
            [$bisher, $gewicht] = $bewertungen[$feld];
            if (isset($treffer[$versatz]) || $bisher > $anzahl)
            {
                continue;
            }
            $abstand = min(array_map(static fn(int $index): int => abs($index - $versatz), array_keys($treffer)));
            $bewertungen[$feld] = [
                $anzahl, ($bisher === $anzahl ? $gewicht : 0) + 1 / (($position->laenge - $anzahl) * $abstand),
            ];
        }
    }
}
