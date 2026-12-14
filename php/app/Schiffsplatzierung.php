<?php

declare(strict_types=1);

/** Geometrie der Schiffspositionen für Flottenaufstellung und Computerzielsuche.
 * AI generated
 */
final readonly class Schiffsplatzierung
{
    public function __construct(public int $start, public string $richtung, public int $laenge)
    {
    }

    public function passt(): bool
    {
        $versatz = $this->richtung === 'HORIZONTAL' ? $this->start % 10 : intdiv($this->start, 10);
        return $this->start >= 0 && $this->start < 100 && $versatz + $this->laenge <= 10;
    }

    public function felder(): array
    {
        $schritt = $this->richtung === 'HORIZONTAL' ? 1 : 10;
        return range($this->start, $this->start + ($this->laenge - 1) * $schritt, $schritt);
    }

    /** Prüft die Abstandsregel einschließlich der Ausnahme für parallele Nachbarschiffe. */
    public function vertraeglich(self $andere): bool
    {
        [$zeilen, $spalten] = $this->achsen();
        [$andereZeilen, $andereSpalten] = $andere->achsen();
        $zeilenabstand = self::abstand($zeilen, $andereZeilen);
        $spaltenabstand = self::abstand($spalten, $andereSpalten);
        return $zeilenabstand > 1 || $spaltenabstand > 1
            || ($this->richtung === $andere->richtung
                && ($this->richtung === 'HORIZONTAL' ? $zeilenabstand : $spaltenabstand) === 1);
    }

    private function achsen(): array
    {
        $ende = $this->start + ($this->laenge - 1) * ($this->richtung === 'HORIZONTAL' ? 1 : 10);
        return [[intdiv($this->start, 10), intdiv($ende, 10)], [$this->start % 10, $ende % 10]];
    }

    private static function abstand(array $bereich, array $anderer): int
    {
        return max(0, $anderer[0] - $bereich[1], $bereich[0] - $anderer[1]);
    }

    public function vertraeglichMitAllen(array $andere): bool
    {
        return array_all($andere, fn(self $position): bool => $this->vertraeglich($position));
    }

    /** Liefert alle auf dem Spielfeld möglichen Positionen einer Länge. */
    public static function moegliche(int $laenge): array
    {
        static $positionen = [];
        if (!isset($positionen[$laenge]))
        {
            $positionen[$laenge] = [];
            foreach (['HORIZONTAL', 'VERTICAL'] as $richtung)
            {
                for ($feld = 0; $feld < 100; $feld++)
                {
                    $position = new self($feld, $richtung, $laenge);
                    if ($position->passt())
                    {
                        $positionen[$laenge][] = $position;
                    }
                }
            }
        }
        return $positionen[$laenge];
    }
}
