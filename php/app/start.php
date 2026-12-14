<?php

declare(strict_types=1);

spl_autoload_register(static function (string $klasse): void
{
    $datei = __DIR__ . '/' . $klasse . '.php';
    if (is_file($datei))
    {
        require $datei;
    }
});

/** Lädt die explizite Konfiguration bzw. die private Anwendungskonfiguration neben dem App-Verzeichnis. */
function spielKonfiguration(): array
{
    $pfad = getenv('SCHIFFE_KONFIG') ?: dirname(__DIR__, 2) . '/private/schiffeversenken.php';
    if (!is_file($pfad))
    {
        throw new RuntimeException('Anwendungskonfiguration fehlt.');
    }
    return require $pfad;
}

function spielUhr(array $konfiguration): Closure
{
    return $konfiguration['uhr'] ?? static fn(): int => (int) floor(microtime(true) * 1_000);
}
