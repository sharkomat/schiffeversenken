<?php

declare(strict_types=1);

ini_set('display_errors', '0');

define('LOKALES_SPIEL', ($_SERVER['REMOTE_ADDR'] ?? '') === '127.0.0.1');
$wurzel = $_SERVER['DOCUMENT_ROOT'];
require_once $wurzel . '/server/start.php';

$pfad = parse_url($_SERVER['REQUEST_URI'], PHP_URL_PATH);
$basis = rtrim(spielKonfiguration()['basispfad'] ?? '', '/');
if ($basis !== '' && $pfad === $basis)
{
    header('Location: ' . $basis . '/', true, 308);
    return;
}
$relativ = is_string($pfad) && str_starts_with($pfad, $basis . '/') ? substr($pfad, strlen($basis)) : '';
if (str_starts_with($relativ, '/api/'))
{
    require $wurzel . '/index.php';
    return;
}

if (in_array($relativ, ['/', '/index.html', '/spiel.php'], true))
{
    require $wurzel . '/spiel.php';
    return;
}
/** Erlaubt nur die Einstiegsdateien, SVG-Grafiken, WAV-Effekte und die MP3-Siegermusik im Paket. */
$dateimuster = '~\A/(?:style\.css|game\.js|abspann\.js|ships/[\w-]+\.svg'
    . '|sounds/(?:sos/)?[\w-]+\.wav|sounds/result-win\.mp3)\z~';
if (preg_match($dateimuster, $relativ))
{
    $datei = $wurzel . $relativ;
    if (!is_file($datei))
    {
        http_response_code(404);
        return;
    }
    $typen = [
        'html' => 'text/html; charset=utf-8', 'css' => 'text/css; charset=utf-8',
        'js' => 'text/javascript; charset=utf-8', 'svg' => 'image/svg+xml',
        'wav' => 'audio/wav', 'mp3' => 'audio/mpeg',
    ];
    header('Content-Type: ' . $typen[strtolower(pathinfo($datei, PATHINFO_EXTENSION))]);
    if ($relativ === '/sounds/result-win.mp3')
    {
        header('Cache-Control: no-store');
    }
    header('X-Content-Type-Options: nosniff');
    if ($_SERVER['REQUEST_METHOD'] === 'HEAD')
    {
        header('Content-Length: ' . filesize($datei));
        return;
    }
    $inhalt = file_get_contents($datei);
    if ($inhalt === false)
    {
        http_response_code(404);
        return;
    }
    header('Content-Length: ' . strlen($inhalt));
    echo $inhalt;
    return;
}
http_response_code(404);
