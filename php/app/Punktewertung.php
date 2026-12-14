<?php

declare(strict_types=1);

/** Bewertet Sieg, Flottenzustand und Zielgenauigkeit nach Schwierigkeitsgrad.
 * AI generated
 */
final class Punktewertung
{
    public static function berechne(array $daten, array $eigene, array $gegnerische): int
    {
        [$schuesse, $treffer, $sieg, $stufe] = $daten;
        if ($schuesse === 0)
        {
            return 0;
        }
        $punkte = ($sieg ? 180 : 0) + self::eigeneFlotte($eigene) + self::gegnerischeFlotte($gegnerische)
            + 220.0 * $treffer / $schuesse;
        return (int) round($punkte * Spielregeln::STUFEN[$stufe][4]);
    }

    private static function eigeneFlotte(array $flotte): float
    {
        if (!$flotte)
        {
            return 0;
        }
        $felder = array_sum(array_column($flotte, 0));
        $treffer = array_sum(array_column($flotte, 1));
        $schwimmend = count(array_filter($flotte, static fn(array $schiff): bool => $schiff[1] < $schiff[0]));
        return 187.5 * ($felder - $treffer) / $felder + 112.5 * $schwimmend / count($flotte);
    }

    private static function gegnerischeFlotte(array $flotte): float
    {
        if (!$flotte)
        {
            return 0;
        }
        $anteil = array_sum(array_map(
            static fn(array $schiff): float => $schiff[1] === $schiff[0] ? 1 : 0.75 * $schiff[1] / $schiff[0],
            $flotte
        ));
        return 300 * $anteil / count($flotte);
    }
}
