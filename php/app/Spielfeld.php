<?php

declare(strict_types=1);

/** Verwaltet Flottenpositionen und Beschuss eines Spielfelds als speicherbaren Zustand.
 * AI generated
 */
final class Spielfeld
{
    public function __construct(
        private readonly array $typen,
        private array $zustand = ['positionen' => [], 'beschossen' => [], 'versenkt' => []]
    )
    {
    }

    public function zustand(): array
    {
        return $this->zustand;
    }

    public function anzahlSchiffe(): int
    {
        return count($this->zustand['positionen']);
    }

    public function position(int $index): Schiffsplatzierung
    {
        [$start, $richtung] = $this->zustand['positionen'][$index];
        return new Schiffsplatzierung($start, $richtung, $this->typen[$index]['length']);
    }

    public function platziere(int $index, Schiffsplatzierung $position): bool
    {
        if (isset($this->zustand['positionen'][$index]) || !$this->zulaessig($position))
        {
            return false;
        }
        $this->zustand['positionen'][$index] = [$position->start, $position->richtung];
        ksort($this->zustand['positionen']);
        return true;
    }

    public function entferne(int $index): bool
    {
        if (!isset($this->zustand['positionen'][$index]))
        {
            return false;
        }
        unset($this->zustand['positionen'][$index]);
        return true;
    }

    private function zulaessig(Schiffsplatzierung $position): bool
    {
        return $position->passt() && $position->vertraeglichMitAllen(
            array_map($this->position(...), array_keys($this->zustand['positionen']))
        );
    }

    /** Ergänzt fehlende Schiffe per Backtracking. Bei Misserfolg bleibt die alte Aufstellung erhalten. */
    public function vervollstaendige(Random\Randomizer $zufall): bool
    {
        $fehlend = array_diff_key($this->typen, $this->zustand['positionen']);
        if (!$fehlend)
        {
            return true;
        }
        $index = array_key_first($fehlend);
        $positionen = Schiffsplatzierung::moegliche($fehlend[$index]['length']);
        foreach ($zufall->shuffleArray($positionen) as $position)
        {
            if ($this->platziere($index, $position))
            {
                if ($this->vervollstaendige($zufall))
                {
                    return true;
                }
                $this->entferne($index);
            }
        }
        return false;
    }

    /** Formatiert die Platzierungsoptionen der Flotte mit einer Maske pro Richtung. */
    public function optionen(): array
    {
        $optionen = [];
        foreach ($this->typen as $index => $typ)
        {
            $platziert = isset($this->zustand['positionen'][$index]);
            $optionen[] = [
                'type' => $typ, 'placed' => $platziert,
                'horizontal' => $platziert ? '' : $this->startfelder($typ['length'], 'HORIZONTAL'),
                'vertical' => $platziert ? '' : $this->startfelder($typ['length'], 'VERTICAL'),
            ];
        }
        return $optionen;
    }

    private function startfelder(int $laenge, string $richtung): string
    {
        $maske = '';
        for ($feld = 0; $feld < 100; $feld++)
        {
            $maske .= $this->zulaessig(new Schiffsplatzierung($feld, $richtung, $laenge)) ? '1' : '0';
        }
        return $maske;
    }

    public function flotte(?array $indizes = null): array
    {
        return array_map($this->schiffsansicht(...), $indizes ?? array_keys($this->zustand['positionen']));
    }

    private function schiffsansicht(int $index): array
    {
        $position = $this->position($index);
        return ['type' => $this->typen[$index], 'start' => $position->start, 'direction' => $position->richtung];
    }

    public function versenkteIndizes(): array
    {
        return $this->zustand['versenkt'];
    }

    public function verbleibendeIndizes(): array
    {
        return array_values(array_diff(array_keys($this->zustand['positionen']), $this->versenkteIndizes()));
    }

    private function belegung(): array
    {
        $belegung = [];
        foreach (array_keys($this->zustand['positionen']) as $index)
        {
            foreach ($this->position($index)->felder() as $feld)
            {
                $belegung[$feld] = $index;
            }
        }
        return $belegung;
    }

    public function istWasser(int $feld): bool
    {
        return !isset($this->belegung()[$feld]);
    }

    /** Markiert ein Zielfeld und unterscheidet Wasser, Treffer, Wiederholung und Versenkung. */
    public function beschiesse(int $feld): array
    {
        $wiederholt = isset($this->zustand['beschossen'][$feld]);
        $this->zustand['beschossen'][$feld] = true;
        $index = $this->belegung()[$feld] ?? null;
        if ($index === null)
        {
            return ['WATER', null];
        }
        if ($wiederholt)
        {
            return ['REPEAT', null];
        }
        if ($this->treffer($index) === $this->typen[$index]['length'])
        {
            $this->zustand['versenkt'][] = $index;
            return ['SUNK', $index];
        }
        return ['HIT', null];
    }

    private function treffer(int $index): int
    {
        return count(array_intersect($this->position($index)->felder(), array_keys($this->zustand['beschossen'])));
    }

    public function schiffszustaende(): array
    {
        return array_map(
            fn(int $index): array => [$this->typen[$index]['length'], $this->treffer($index)],
            array_keys($this->zustand['positionen'])
        );
    }

    /** Prüft den Sichtbarkeitsradius für eingehende Wasserschüsse. */
    public function schiffInDerNaehe(int $feld): bool
    {
        foreach (array_keys($this->belegung()) as $schiffsfeld)
        {
            if (abs(intdiv($feld, 10) - intdiv($schiffsfeld, 10)) <= 2 && abs($feld % 10 - $schiffsfeld % 10) <= 2)
            {
                return true;
            }
        }
        return false;
    }

    /** Kodiert nur die vom jeweiligen Betrachter sichtbaren Felder. */
    public function sichtbareFelder(bool $aufdecken, callable $wasserSichtbar): string
    {
        $belegung = $this->belegung();
        $ansicht = '';
        for ($feld = 0; $feld < 100; $feld++)
        {
            $schiff = isset($belegung[$feld]);
            if (isset($this->zustand['beschossen'][$feld]))
            {
                $ansicht .= $schiff ? 't' : ($wasserSichtbar($feld) ? 'w' : '.');
            }
            else
            {
                $ansicht .= $aufdecken && $schiff ? 's' : '.';
            }
        }
        return $ansicht;
    }
}
