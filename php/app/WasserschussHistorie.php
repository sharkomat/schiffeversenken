<?php

declare(strict_types=1);

/** Verwaltet gemerkte Wasserschüsse mit der stufenabhängigen Vergesslichkeitsregel.
 * AI generated
 */
final class WasserschussHistorie
{
    public function __construct(private array $felder, private readonly array $regel)
    {
    }

    /** Prüft frühere Felder unabhängig mit höchstens 80 Prozent Wahrscheinlichkeit pro Feld. */
    public function merke(int $feld, Random\Randomizer $zufall): array
    {
        if (in_array($feld, $this->felder, true))
        {
            return $this->felder;
        }
        [$garantiert, $vergleich, $rate] = $this->regel;
        $rest = max(0, count($this->felder) - $garantiert) * $rate / ($vergleich - $garantiert);
        $kandidaten = $this->felder;
        while ($rest > 0 && $kandidaten)
        {
            $index = $zufall->getInt(0, count($kandidaten) - 1);
            $alt = array_splice($kandidaten, $index, 1)[0];
            $wahrscheinlichkeit = min(80, $rest);
            if ($zufall->getFloat(0, 100) < $wahrscheinlichkeit)
            {
                $this->felder = array_values(array_diff($this->felder, [$alt]));
            }
            $rest -= $wahrscheinlichkeit;
        }
        $this->felder[] = $feld;
        sort($this->felder);
        return $this->felder;
    }
}
