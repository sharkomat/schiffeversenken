<?php

declare(strict_types=1);

/** Flottenkatalog und Schwierigkeitsparameter der Spielregeln.
 * AI generated
 */
final class Spielregeln
{
    public const STUFEN = [
        'SEHR_LEICHT' => ['Sehr leicht', [30, 40, 60], [12, 17, 90], 20, 0.7],
        'LEICHT' => ['Leicht', [25, 35, 60], [15, 20, 73], 16, 0.8],
        'MITTEL' => ['Mittel', [21, 31, 60], [15, 20, 57], 8, 0.9],
        'SCHWER' => ['Schwer', [17, 27, 60], [15, 20, 55], 4, 1.0],
    ];

    public static function nationen(): array
    {
        static $nationen = null;
        return $nationen ??= require __DIR__ . '/nationen.php';
    }

    /** Liefert die API-Felder eines Schiffstyps einschließlich relativem Grafikpfad. */
    public static function flotte(string $nation): array
    {
        return array_map(
            static fn(array $schiff): array => [
                'name' => $schiff[0], 'shipClass' => $schiff[1], 'length' => $schiff[2],
                'image' => 'ships/' . $schiff[3] . '.svg',
            ],
            self::nationen()[$nation]['flotte']
        );
    }
}
