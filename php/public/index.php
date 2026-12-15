<?php

declare(strict_types=1);

ini_set('display_errors', '0');
require_once __DIR__ . '/server/portal.php';
require_once __DIR__ . '/server/start.php';
header('Cache-Control: no-store');
header('Content-Type: application/json; charset=utf-8');
header('X-Content-Type-Options: nosniff');

try
{
    $konfiguration = spielKonfiguration();
    date_default_timezone_set($konfiguration['zeitzone'] ?? 'Europe/Berlin');
    $pfad = parse_url($_SERVER['REQUEST_URI'], PHP_URL_PATH) ?? '';
    $basis = rtrim($konfiguration['basispfad'] ?? dirname($_SERVER['SCRIPT_NAME']), '/');
    $apiPfad = str_starts_with($pfad, $basis . '/api/') ? substr($pfad, strlen($basis)) : null;
    $aktion = $_SERVER['REQUEST_METHOD'] . ' ' . ($apiPfad ?? '');
    $token = $_SERVER['HTTP_X_GAME_ID'] ?? '';
    $spieler = portalZugang($aktion, $token);
    if ($apiPfad === null)
    {
        $antwort = SpielApi::fehler(404, 'Unbekannte Anfrage.');
    }
    else
    {
        $api = new SpielApi(new Datenbank($konfiguration), $konfiguration, $spieler);
        $antwort = $api->antworte($aktion, $token, file_get_contents('php://input', length: 512));
    }
    aktualisierePartiezugang($spieler, $antwort);
}
catch (Throwable $fehler)
{
    // Ausnahmen aus Verbindungsaufbau und Konfiguration können Zugangsdaten enthalten.
    error_log('Schiffeversenken: Anfrage fehlgeschlagen (' . get_class($fehler) . ', ' . $fehler->getCode() . ').');
    $antwort = SpielApi::fehler(500, 'Der Spielserver ist derzeit nicht verfügbar.');
}

http_response_code($antwort[0]);
foreach ($antwort[2] ?? [] as $name => $wert)
{
    header($name . ': ' . $wert);
}
echo json_encode($antwort[1], JSON_THROW_ON_ERROR | JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
